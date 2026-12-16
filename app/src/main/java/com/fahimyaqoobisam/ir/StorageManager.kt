package com.fahimyaqoobisam.ir

import android.net.Uri
import android.os.StatFs
import android.system.Os
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StorageManager {
    const val GB = 1024L * 1024 * 1024
    class DiskInfo(val format: String, val virtualBytes: Long)

    fun freeBytes() = StatFs(App.ctx.filesDir.path).availableBytes
    /** Free space minus a 1 GB reserve so Android itself never runs out of room. */
    fun usableBytes() = (freeBytes() - GB).coerceAtLeast(0)
    /** Blocks really allocated on the phone (correct for sparse images). */
    fun usedBytes(f: File): Long = if (f.exists()) runCatching { Os.stat(f.path).st_blocks * 512 }.getOrDefault(f.length()) else 0L

    fun img(vararg args: String): String {
        val bin = QemuManager.binary("libqemu_img.so")
        if (!bin.exists()) throw IOException("libqemu_img.so not found in the APK. See docs/BUILD_QEMU.md")
        val pb = ProcessBuilder(listOf(bin.path) + args).redirectErrorStream(true)
        QemuManager.env(pb)
        val p = pb.start()
        val out = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) throw IOException(out.trim().takeLast(300))
        return out
    }

    fun info(f: File): DiskInfo {
        val j = JSONObject(img("info", "-U", "--output=json", f.path))
        return DiskInfo(j.getString("format"), j.getLong("virtual-size"))
    }

    fun createDisk(f: File, fmt: String, gb: Int) {
        require(gb * GB <= usableBytes()) { t("فضای آزاد گوشی کافی نیست", "Not enough free space on the phone") }
        img("create", "-f", fmt, f.path, "${gb}G")
    }

    fun copyFromUri(uri: Uri, dest: File) {
        val tmp = File(dest.path + ".tmp")
        try {
            App.ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 20) } }
            if (!tmp.renameTo(dest)) throw IOException("rename failed")
        } catch (e: Throwable) { tmp.delete(); throw e }
    }

    /** Replaces the machine's disk with a user-provided image and grows it to the configured size if smaller. */
    fun importDisk(id: String, uri: Uri) {
        require(!QemuManager.isActive(id)) { "Stop the machine first" }
        val d = App.kali.disk(id)
        copyFromUri(uri, d)
        val cfg = App.kali.read(id)
        val i = info(d)
        var gb = ((i.virtualBytes + GB - 1) / GB).toInt()
        if (cfg.diskGb > gb) {
            if (i.format == "raw") require((cfg.diskGb - gb) * GB <= usableBytes()) { "Not enough free space" }
            img("resize", "-f", i.format, d.path, "${cfg.diskGb}G"); gb = cfg.diskGb
        }
        App.kali.save(cfg.copy(diskFormat = i.format, diskGb = gb))
    }

    /** Grow only. Afterwards enlarge the partition inside the guest (growpart / resize2fs). */
    fun grow(id: String, gb: Int) {
        require(!QemuManager.isActive(id)) { "Stop the machine first" }
        val cfg = App.kali.read(id)
        require(gb > cfg.diskGb) { t("فقط افزایش حجم ممکن است", "Only growing is supported") }
        require((gb - cfg.diskGb) * GB <= usableBytes()) { t("فضای آزاد کافی نیست", "Not enough free space") }
        img("resize", "-f", cfg.diskFormat, App.kali.disk(id).path, "${gb}G")
        App.kali.save(cfg.copy(diskGb = gb))
    }
}

object BackupManager {
    private fun dir(id: String) = File(App.ctx.filesDir, "backups/$id").apply { mkdirs() }
    fun list(id: String): List<File> =
        (dir(id).listFiles { f -> f.name.endsWith(".img") } ?: emptyArray()).sortedByDescending { it.lastModified() }

    fun backup(id: String) {
        require(!QemuManager.isActive(id)) { "Stop the machine first" }
        val src = App.kali.disk(id); require(src.exists()) { "No disk" }
        require(StorageManager.usedBytes(src) <= StorageManager.usableBytes()) { t("فضای آزاد کافی نیست", "Not enough free space") }
        val n = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val tmp = File(dir(id), "$n.part")
        try { src.copyTo(tmp, true); check(tmp.renameTo(File(dir(id), "$n.img"))) } catch (e: Throwable) { tmp.delete(); throw e }
    }

    /** The replaced disk is kept as disk.img.prev until the next restore. */
    fun restore(id: String, f: File) {
        require(!QemuManager.isActive(id)) { "Stop the machine first" }
        require(f.length() <= StorageManager.usableBytes()) { t("فضای آزاد کافی نیست", "Not enough free space") }
        val disk = App.kali.disk(id); val tmp = File(disk.path + ".new"); val prev = File(disk.path + ".prev")
        try {
            f.copyTo(tmp, true)
            prev.delete(); if (disk.exists()) check(disk.renameTo(prev))
            check(tmp.renameTo(disk))
        } catch (e: Throwable) { tmp.delete(); throw e }
        val i = StorageManager.info(disk)
        App.kali.save(App.kali.read(id).copy(diskFormat = i.format, diskGb = ((i.virtualBytes + StorageManager.GB - 1) / StorageManager.GB).toInt()))
    }
}
