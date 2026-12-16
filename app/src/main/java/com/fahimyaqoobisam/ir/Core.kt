package com.fahimyaqoobisam.ir

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class VmConfig(
    val id: String, val name: String, val ramMb: Int, val cpus: Int, val diskGb: Int,
    val diskFormat: String, val desktop: Boolean, val network: Boolean, val share: Boolean
)

/** Stores machines under filesDir/vms/<id>/{config.json, disk.img, firmware.fd, install.iso, share/}. */
class KaliManager(ctx: Context) {
    private val root = File(ctx.filesDir, "vms").apply { mkdirs() }
    fun dir(id: String) = File(root, id)
    fun disk(id: String) = File(dir(id), "disk.img")
    fun firmware(id: String) = File(dir(id), "firmware.fd")
    fun iso(id: String) = File(dir(id), "install.iso")
    fun share(id: String) = File(dir(id), "share").apply { mkdirs() }

    fun list(): List<VmConfig> = (root.listFiles() ?: emptyArray())
        .mapNotNull { runCatching { read(it.name) }.getOrNull() }
        .sortedBy { it.name.lowercase() }

    fun read(id: String): VmConfig {
        val j = JSONObject(File(dir(id), "config.json").readText())
        return VmConfig(id, j.getString("name"), j.getInt("ram"), j.getInt("cpus"), j.getInt("diskGb"),
            j.getString("fmt"), j.getBoolean("desktop"), j.getBoolean("net"), j.getBoolean("share"))
    }

    fun save(c: VmConfig) {
        dir(c.id).mkdirs()
        val j = JSONObject().put("name", c.name).put("ram", c.ramMb).put("cpus", c.cpus).put("diskGb", c.diskGb)
            .put("fmt", c.diskFormat).put("desktop", c.desktop).put("net", c.network).put("share", c.share)
        File(dir(c.id), "config.json").writeText(j.toString())
    }

    fun create(name: String, ramMb: Int, cpus: Int, diskGb: Int, fmt: String, desktop: Boolean): VmConfig {
        require(name.isNotBlank() && name.length <= 40) { "Invalid name" }
        require(ramMb in 256..65536 && cpus in 1..64 && diskGb in 1..2048) { "Invalid resources" }
        val c = VmConfig(UUID.randomUUID().toString(), name.trim(), ramMb, cpus, diskGb, fmt, desktop, true, false)
        dir(c.id).mkdirs()
        try {
            StorageManager.createDisk(disk(c.id), fmt, diskGb)
            save(c)
        } catch (e: Throwable) { dir(c.id).deleteRecursively(); throw e }
        return c
    }

    /** Registers a machine whose disk/firmware are provisioned later by Provisioner (one-tap flow). */
    fun register(name: String, ramMb: Int, cpus: Int): VmConfig {
        val c = VmConfig(UUID.randomUUID().toString(), name, ramMb, cpus, 0, "qcow2", false, true, false)
        save(c); return c
    }

    private fun guard(id: String) = require(!QemuManager.isActive(id)) { "Stop the machine first" }

    fun rename(id: String, name: String) {
        guard(id); require(name.isNotBlank() && name.length <= 40) { "Invalid name" }
        save(read(id).copy(name = name.trim()))
    }

    fun clone(id: String): VmConfig {
        guard(id)
        require(StorageManager.usedBytes(disk(id)) <= StorageManager.usableBytes()) { "Not enough free space" }
        val nid = UUID.randomUUID().toString()
        val c = read(id).copy(id = nid, name = read(id).name + " (copy)")
        try { dir(id).copyRecursively(dir(nid)); save(c) } catch (e: Throwable) { dir(nid).deleteRecursively(); throw e }
        return c
    }

    /** Deletes the machine folder. Backups under filesDir/backups/<id> are intentionally kept. */
    fun delete(id: String) { guard(id); check(dir(id).deleteRecursively()) { "Delete failed" } }
}
