package com.fahimyaqoobisam.ir

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * One-tap flow: creates the machine, fetches the prepared Kali disk + UEFI firmware (assets/setup.json),
 * verifies SHA-256, starts QEMU and opens the console. Downloads resume if interrupted.
 */

/** Official Kali ARM64 installer ISOs (kali.org/get-kali, release 2026.3). SHA-256 values are the ones published on that page. */
class IsoSource(val faName: String, val enName: String, val url: String, val sha256: String, val minFreeGb: Int)

val ISO_NETINST = IsoSource(
    "NetInstaller (کم‌حجم، حدود 714MB؛ هنگام نصب اینترنت لازم است)", "NetInstaller (small, ~714 MB; needs internet while installing)",
    "https://cdimage.kali.org/kali-2026.3/kali-linux-2026.3-installer-netinst-arm64.iso",
    "a986c7fe0f8e887a77e7ea9f868da88eae04e7ac780ae75e6b702f243b63bf8d", 6)
val ISO_FULL = IsoSource(
    "Installer کامل (آفلاین، چند گیگابایت)", "Full Installer (offline, several GB)",
    "https://cdimage.kali.org/kali-2026.3/kali-linux-2026.3-installer-arm64.iso",
    "c4a7f9bf3a0ff07c8263fe9e9b0edba0cc3d9b408f1d8f06c066df0afce23072", 12)

object Provisioner {
    val status = mutableStateOf<String?>(null)
    val fraction = mutableStateOf(-1f)
    private val main = Handler(Looper.getMainLooper())

    fun oneTap(onRunning: () -> Unit) {
        if (status.value != null) return
        status.value = t("در حال آماده‌سازی...", "Preparing...")
        Thread {
            try {
                preflight()
                val vm = ensureMachine()
                status.value = t("در حال بالا آمدن Kali...", "Booting Kali..."); fraction.value = -1f
                QemuManager.start(vm)?.let { throw IllegalStateException(it) }
                var n = 0
                while (QemuManager.state.value == VmState.Starting && n++ < 100) Thread.sleep(100)
                if (QemuManager.state.value == VmState.Running) main.post(onRunning)
            } catch (e: Throwable) {
                Tasks.message.value = e.message ?: e.javaClass.simpleName
            } finally { status.value = null; fraction.value = -1f; App.reload() }
        }.start()
    }

    private fun preflight() {
        listOf("libqemu.so", "libqemu_img.so").forEach {
            require(QemuManager.binary(it).exists()) { t("$it در برنامه نیست (docs/BUILD_QEMU.md)", "$it is missing from the app (docs/BUILD_QEMU.md)") }
        }
        require(StorageManager.usableBytes() > 2 * StorageManager.GB) { t("فضای خالی گوشی کمتر از 2GB است", "Less than 2 GB of free space") }
    }

    private fun ensureMachine(): VmConfig {
        val k = App.kali
        val vm = App.selected() ?: run {
            val (ram, cpu) = PerformanceManager.recommend()
            k.register("NOVEXA KALI", ram, cpu).also { App.reload(); App.selectedId.value = it.id }
        }
        val needDisk = !k.disk(vm.id).exists(); val needFw = !k.firmware(vm.id).exists()
        if (needDisk || needFw) {
            val s = JSONObject(App.ctx.assets.open("setup.json").bufferedReader().readText())
            if (needFw) ensureFirmware(vm.id)
            if (needDisk) {
                val url = s.optString("imageUrl"); need(url, "imageUrl")
                val gz = url.endsWith(".gz")
                val dl = File(k.dir(vm.id), "disk.dl"); val tmp = File(k.dir(vm.id), "disk.img.tmp")
                download(url, dl, s.optString("imageSha256"), t("دانلود Kali", "Downloading Kali"), if (gz) 3 else 1)
                if (gz) {
                    status.value = t("در حال استخراج...", "Extracting..."); fraction.value = -1f
                    try { GZIPInputStream(dl.inputStream().buffered()).use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 20) } } }
                    catch (e: Throwable) { tmp.delete(); throw e }
                    dl.delete()
                } else check(dl.renameTo(tmp))
                check(tmp.renameTo(k.disk(vm.id)))
                val i = StorageManager.info(k.disk(vm.id))
                k.save(k.read(vm.id).copy(diskFormat = i.format, diskGb = ((i.virtualBytes + StorageManager.GB - 1) / StorageManager.GB).toInt()))
            }
        }
        return k.read(vm.id)
    }

    private fun ensureFirmware(id: String) {
        val k = App.kali
        if (k.firmware(id).exists()) return
        val bundled = runCatching { App.ctx.assets.open("firmware.fd") }.getOrNull()
        if (bundled != null) { bundled.use { i -> k.firmware(id).outputStream().use { i.copyTo(it) } }; return }
        val s = JSONObject(App.ctx.assets.open("setup.json").bufferedReader().readText())
        val url = s.optString("firmwareUrl"); need(url, "firmwareUrl")
        val dl = File(k.dir(id), "firmware.dl")
        download(url, dl, s.optString("firmwareSha256"), t("دانلود فریم‌ور", "Downloading firmware"), 1)
        check(dl.renameTo(k.firmware(id)))
    }

    /** Boots a user-supplied ARM64 ISO (live or installer) directly, diskless, with the VNC desktop enabled. */
    fun runIso(uri: android.net.Uri, onRunning: () -> Unit) {
        if (status.value != null) return
        status.value = t("در حال آماده‌سازی ISO...", "Preparing ISO..."); fraction.value = -1f
        Thread {
            try {
                require(QemuManager.binary("libqemu.so").exists()) { t("libqemu.so در برنامه نیست (docs/BUILD_QEMU.md)", "libqemu.so is missing (docs/BUILD_QEMU.md)") }
                val st = QemuManager.state.value
                require(st == VmState.Stopped || st == VmState.Error) { t("اول ماشین در حال اجرا را خاموش کنید", "Stop the running machine first") }
                val k = App.kali
                val (rec, cpu) = PerformanceManager.recommend()
                val vm = App.vms.value.firstOrNull { it.name == "NOVEXA Live" }
                    ?: k.register("NOVEXA Live", maxOf(rec, 2048), cpu).copy(desktop = true).also { k.save(it) }
                App.reload(); App.selectedId.value = vm.id
                StorageManager.copyFromUri(uri, k.iso(vm.id))
                ensureFirmware(vm.id)
                status.value = t("در حال بالا آمدن...", "Booting...")
                QemuManager.start(k.read(vm.id))?.let { throw IllegalStateException(it) }
                var n = 0
                while (QemuManager.state.value == VmState.Starting && n++ < 100) Thread.sleep(100)
                if (QemuManager.state.value == VmState.Running) main.post(onRunning)
            } catch (e: Throwable) {
                Tasks.message.value = e.message ?: e.javaClass.simpleName
            } finally { status.value = null; App.reload() }
        }.start()
    }


    private const val INSTALL_DISK_GB = 20

    /** Option A: download an official ARM64 installer ISO (HTTPS + SHA-256), create a blank disk, boot the installer. */
    fun downloadAndInstall(src: IsoSource, onRunning: () -> Unit) = installFlow(src.minFreeGb, t("در حال آماده‌سازی دانلود...", "Preparing download..."), onRunning) { vm ->
        val k = App.kali
        if (!k.iso(vm.id).exists()) {
            val dl = File(k.dir(vm.id), "install.dl")
            download(src.url, dl, src.sha256, t("دانلود ISO کالی", "Downloading Kali ISO"), 1)
            check(dl.renameTo(k.iso(vm.id)))
        }
    }

    /** Option B: the user picks an ARM64 installer ISO already on the phone (any folder, via the system file picker). */
    fun installFromUri(uri: android.net.Uri, onRunning: () -> Unit) = installFlow(6, t("در حال کپی ISO...", "Copying ISO..."), onRunning) { vm ->
        StorageManager.copyFromUri(uri, App.kali.iso(vm.id))
    }

    private fun installFlow(minFreeGb: Int, first: String, onRunning: () -> Unit, getIso: (VmConfig) -> Unit) {
        if (status.value != null) return
        status.value = first; fraction.value = -1f
        Thread {
            try {
                listOf("libqemu.so", "libqemu_img.so").forEach {
                    require(QemuManager.binary(it).exists()) { t("$it در برنامه نیست (docs/BUILD_QEMU.md)", "$it is missing from the app (docs/BUILD_QEMU.md)") }
                }
                val st = QemuManager.state.value
                require(st == VmState.Stopped || st == VmState.Error) { t("اول ماشین در حال اجرا را خاموش کنید", "Stop the running machine first") }
                require(StorageManager.usableBytes() > minFreeGb.toLong() * StorageManager.GB) {
                    t("حداقل ${minFreeGb}GB فضای خالی لازم است", "At least $minFreeGb GB of free space is required")
                }
                val k = App.kali
                val (rec, cpu) = PerformanceManager.recommend()
                val vm = App.vms.value.firstOrNull { it.name == "NOVEXA Install" }
                    ?: k.create("NOVEXA Install", maxOf(rec, 2048), cpu, INSTALL_DISK_GB, "qcow2", true)
                App.reload(); App.selectedId.value = vm.id
                getIso(vm)
                ensureFirmware(vm.id)
                status.value = t("در حال بالا آمدن نصب‌کننده...", "Booting the installer..."); fraction.value = -1f
                QemuManager.start(k.read(vm.id))?.let { throw IllegalStateException(it) }
                var n = 0
                while (QemuManager.state.value == VmState.Starting && n++ < 100) Thread.sleep(100)
                if (QemuManager.state.value == VmState.Running) main.post(onRunning)
            } catch (e: Throwable) {
                Tasks.message.value = e.message ?: e.javaClass.simpleName
            } finally { status.value = null; fraction.value = -1f; App.reload() }
        }.start()
    }

    private fun need(url: String, key: String) = require(url.isNotBlank()) {
        t("$key در assets/setup.json تنظیم نشده است (docs/ONE_TAP.md)", "$key is not set in assets/setup.json (see docs/ONE_TAP.md)")
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { i -> val b = ByteArray(1 shl 20); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun download(url: String, dest: File, sha: String, label: String, factor: Int) {
        require(url.startsWith("https://")) { "HTTPS only" }
        require(sha.length == 64) { t("SHA256 در setup.json لازم است", "sha256 is required in setup.json") }
        if (!NetworkManager.isOnline()) throw IOException(t("اینترنت وصل نیست", "No internet connection"))
        val part = File(dest.path + ".part")
        var have = part.length()
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
        val code = c.responseCode
        if (code != 416) { // 416 = the .part file is already complete
            require(code == 200 || code == 206) { "HTTP $code" }
            val append = code == 206; if (!append) have = 0
            val len = c.contentLengthLong; val total = if (len > 0) have + len else -1L
            if (len > 0) require(len * factor <= StorageManager.usableBytes()) { t("فضای خالی کافی نیست", "Not enough free space") }
            var done = have; var last = 0L; val buf = ByteArray(1 shl 16)
            c.inputStream.use { i ->
                FileOutputStream(part, append).use { o ->
                    while (true) {
                        val n = i.read(buf); if (n < 0) break
                        o.write(buf, 0, n); done += n
                        val now = SystemClock.elapsedRealtime()
                        if (now - last > 500) {
                            last = now; fraction.value = if (total > 0) done.toFloat() / total else -1f
                            status.value = "$label  ${done / 1048576} MB" + if (total > 0) " / ${total / 1048576} MB" else ""
                        }
                    }
                }
            }
        }
        status.value = t("در حال بررسی صحت فایل...", "Verifying..."); fraction.value = -1f
        if (sha256(part) != sha.lowercase()) { part.delete(); throw IOException(t("فایل دانلودشده معتبر نیست (SHA256)", "Checksum mismatch")) }
        check(part.renameTo(dest))
    }
}
