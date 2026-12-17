package com.fahimyaqoobisam.ir

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class VmState { Stopped, Starting, Running, ShuttingDown, Error }

/** Runs qemu-system-aarch64 as a child process. */
object QemuManager {

    class Stats(val rssMb: Long?, val cpuPct: Int?)

    val state = mutableStateOf(VmState.Stopped)
    val activeId = mutableStateOf<String?>(null)
    val error = mutableStateOf("")
    val log = mutableStateOf("")
    val linkUp = mutableStateOf(true)

    @Volatile var startedAt = 0L
    @Volatile private var proc: Process? = null
    @Volatile private var stdin: OutputStream? = null
    @Volatile private var stopRequested = false

    private var wl: PowerManager.WakeLock? = null
    private val sb = StringBuilder()
    private val io = Executors.newSingleThreadExecutor()

    private const val MON_PORT = 45555

    private var lastTicks = 0L
    private var lastT = 0L

    fun isActive(id: String) =
        activeId.value == id &&
        state.value != VmState.Stopped &&
        state.value != VmState.Error

    fun binary(name: String) =
        File(App.ctx.applicationInfo.nativeLibraryDir, name)

    fun env(pb: ProcessBuilder) {
        pb.environment()["LD_LIBRARY_PATH"] =
            App.ctx.applicationInfo.nativeLibraryDir
    }

    fun buildCommand(c: VmConfig): List<String> {

        val k = App.kali
        val low = App.settings.lowResource
        val live = !k.disk(c.id).exists()

        val ram = if (low && !live) minOf(c.ramMb, 1024) else c.ramMb

        val cmd = mutableListOf(
            binary("libqemu.so").path,
            "-machine", "virt",
            "-cpu", "cortex-a72",
            "-accel", "tcg,thread=multi,tb-size=${if (low) 64 else 128}",
            "-smp", "${c.cpus.coerceIn(1, minOf(8, PerformanceManager.cores()))}",
            "-m", "$ram",
            "-rtc", "base=utc",
            "-bios", k.firmware(c.id).path,
            "-device", "virtio-rng-pci",
            "-chardev", "stdio,id=ser0,signal=off",
            "-serial", "chardev:ser0",
            "-monitor", "tcp:127.0.0.1:$MON_PORT,server,nowait"
        )

        if (!live) {
            cmd += listOf(
                "-drive",
                "if=none,id=hd0,file=${k.disk(c.id).path},format=${c.diskFormat},cache=writeback",
                "-device", "virtio-blk-pci,drive=hd0"
            )
        }

        if (k.iso(c.id).exists()) {
            cmd += listOf(
                "-drive",
                "if=none,id=cd0,media=cdrom,readonly=on,file=${k.iso(c.id).path}",
                "-device", "virtio-scsi-pci,id=scsi0",
                "-device", "scsi-cd,bus=scsi0.0,drive=cd0,bootindex=0"
            )
        }

        cmd += if (c.network) {
            listOf(
                "-netdev",
                "user,id=n0,hostfwd=tcp:127.0.0.1:2222-:22",
                "-device", "virtio-net-pci,netdev=n0"
            )
        } else {
            listOf("-nic", "none")
        }

        if (c.share) {
            cmd += listOf(
                "-virtfs",
                "local,path=${k.share(c.id).path},mount_tag=share,security_model=none,id=share0"
            )
        }

        cmd += if (c.desktop && (!low || live)) {
            listOf(
                "-device", "virtio-gpu-pci",
                "-device", "qemu-xhci",
                "-device", "usb-kbd",
                "-device", "usb-tablet",
                "-vnc", "127.0.0.1:1"
            )
        } else {
            listOf("-display", "none")
        }

        return cmd
    }

    private fun fail(msg: String): String {
        error.value = msg
        state.value = VmState.Error
        return msg
    }

    @Synchronized
    fun start(c: VmConfig): String? {

        val s = state.value

        if (s == VmState.Starting ||
            s == VmState.Running ||
            s == VmState.ShuttingDown
        ) {
            return fail(t("یک ماشین دیگر در حال اجراست", "A machine is already running"))
        }

        activeId.value = c.id

        if (!binary("libqemu.so").exists())
            return fail("libqemu.so not found in the APK. See docs/BUILD_QEMU.md")

        if (!App.kali.disk(c.id).exists() && !App.kali.iso(c.id).exists())
            return fail("No disk image and no ISO")

        if (!App.kali.firmware(c.id).exists())
            return fail(t("فریم‌ور UEFI را از بخش Storage وارد کنید", "Import UEFI firmware from Storage"))

        PerformanceManager.blockReason(c)?.let {
            return fail(it)
        }

        state.value = VmState.Starting
        error.value = ""
        linkUp.value = true
        stopRequested = false

        synchronized(sb) {
            sb.setLength(0)
            log.value = ""
        }

        val p: Process

        try {
            val pb = ProcessBuilder(buildCommand(c))
                .redirectErrorStream(true)

            env(pb)
            pb.directory(App.ctx.filesDir)

            p = pb.start()

        } catch (e: Exception) {
            return fail(e.message ?: "start failed")
        }

        proc = p
        stdin = p.outputStream
        startedAt = SystemClock.elapsedRealtime()

        wl = runCatching {
            App.ctx.getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "novexa:vm")
                .apply {
                    setReferenceCounted(false)
                    acquire()
                }
        }.getOrNull()

        Thread {
            while (proc === p && p.isAlive) {

                try {
                    Thread.sleep(10000)
                } catch (_: InterruptedException) {}

                if (state.value == VmState.Running &&
                    PerformanceManager.thermal() >= 4
                ) {
                    Tasks.message.value =
                        t(
                            "گوشی بیش از حد داغ شد؛ ماشین برای محافظت خاموش شد.",
                            "Phone overheated; the machine was shut down to protect it."
                        )

                    stop()
                }
            }
        }.also {
            it.isDaemon = true
        }.start()

        runCatching {
            ContextCompat.startForegroundService(
                App.ctx,
                Intent(App.ctx, VmService::class.java)
            )
        }

        Thread {
            try {
                val r = InputStreamReader(p.inputStream, Charsets.UTF_8)
                val buf = CharArray(4096)

                while (true) {
                    val n = r.read(buf)
                    if (n < 0) break

                    synchronized(sb) {
                        sb.append(buf, 0, n)

                        if (sb.length > 24000)
                            sb.delete(0, sb.length - 20000)

                        log.value = sb.toString()
                    }
                }

            } catch (_: Exception) {}
        }.start()

        Thread {
            try {
                Thread.sleep(2500)
            } catch (_: InterruptedException) {}

            if (p.isAlive && state.value == VmState.Starting)
                state.value = VmState.Running

            val code = p.waitFor()

            if (proc !== p) return@Thread

            val tail = synchronized(sb) {
                sb.toString().takeLast(300)
            }

            if (stopRequested || code == 0) {
                state.value = VmState.Stopped
            } else {
                error.value = "QEMU exit $code: $tail"
                state.value = VmState.Error
            }

            proc = null
            stdin = null

            wl?.let {
                if (it.isHeld) it.release()
            }

            wl = null

            App.ctx.stopService(
                Intent(App.ctx, VmService::class.java)
            )

        }.start()

        return null
    }

    /** Graceful ACPI shutdown; falls back to killing QEMU after 60 s. */
    fun stop(): Thread? {

        val p = proc ?: return null

        if (state.value != VmState.Running &&
            state.value != VmState.Starting
        ) return null

        stopRequested = true
        state.value = VmState.ShuttingDown

        return Thread {
            monitor("system_powerdown")

            if (!p.waitFor(60, TimeUnit.SECONDS))
                kill(p)

        }.also {
            it.start()
        }
    }

    fun forceStop() {

        val p = proc ?: return

        stopRequested = true
        state.value = VmState.ShuttingDown

        Thread {
            kill(p)
        }.start()
    }

    fun restart(c: VmConfig) {

        Thread {

            stop()?.join()

            var n = 0

            while (
                state.value != VmState.Stopped &&
                state.value != VmState.Error &&
                n++ < 100
            ) {
                Thread.sleep(100)
            }

            start(c)

        }.start()
    }

    private fun kill(p: Process) {

        monitor("quit")

        if (!p.waitFor(5, TimeUnit.SECONDS))
            p.destroyForcibly()
    }

    private fun monitor(cmd: String) {

        runCatching {
            Socket().use { s ->

                s.connect(
                    InetSocketAddress("127.0.0.1", MON_PORT),
                    1500
                )

                s.getOutputStream().apply {
                    write("$cmd\n".toByteArray())
                    flush()
                }

                Thread.sleep(200)
            }
        }
    }

    fun setLink(up: Boolean) {

        linkUp.value = up

        Thread {
            monitor("set_link n0 ${if (up) "on" else "off"}")
        }.start()
    }

    fun send(text: String) {

        io.execute {
            runCatching {
                stdin?.write(text.toByteArray())
                stdin?.flush()
            }
        }
    }

    fun clearLog() {
        synchronized(sb) {
            sb.setLength(0)
            log.value = ""
        }
    }

    fun uptimeSec(): Long =
        if (state.value == VmState.Running)
            (SystemClock.elapsedRealtime() - startedAt) / 1000
        else 0

    // FIX: Removed direct p.pid() call to avoid unresolved reference.
    private fun pidOf(p: Process): Int? {
        return runCatching {
            val field = p.javaClass.getDeclaredField("pid")
            field.isAccessible = true
            field.getInt(p)
        }.getOrNull()
    }

    fun stats(): Stats {

        val p = proc

        if (p == null || state.value != VmState.Running)
            return Stats(null, null)

        val pid = pidOf(p) ?: return Stats(null, null)

        val rss = runCatching {
            File("/proc/$pid/status")
                .readLines()
                .first { it.startsWith("VmRSS") }
                .filter { it.isDigit() }
                .toLong() / 1024
        }.getOrNull()

        val ticks = runCatching {

            val f = File("/proc/$pid/stat")
                .readText()
                .substringAfterLast(')')
                .trim()
                .split(" ")

            f[11].toLong() + f[12].toLong()

        }.getOrNull()

        var cpu: Int? = null

        val now = SystemClock.elapsedRealtime()

        if (ticks != null && lastT != 0L && now > lastT) {

            val cores = App.selected()?.cpus ?: 1

            cpu = (
                ((ticks - lastTicks) / 100.0) /
                ((now - lastT) / 1000.0) *
                100 / cores
            ).toInt().coerceIn(0, 100)
        }

        if (ticks != null) {
            lastTicks = ticks
            lastT = now
        }

        return Stats(rss, cpu)
    }
}

class VmService : Service() {

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(
        i: Intent?,
        f: Int,
        id: Int
    ): Int {

        val nm = getSystemService(NotificationManager::class.java)

        nm.createNotificationChannel(
            NotificationChannel(
                "vm",
                "Virtual machine",
                NotificationManager.IMPORTANCE_LOW
            )
        )

        val n = Notification.Builder(this, "vm")
            .setContentTitle("NOVEXA KALI")
            .setContentText("Virtual machine is running")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                1,
                n,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(1, n)
        }

        return START_NOT_STICKY
    }
}
