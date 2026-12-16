package com.fahimyaqoobisam.ir

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/** File operations restricted to one sandbox folder (the VM's shared folder). */
class FileManager(root: File) {
    private val base = root.canonicalFile.also { it.mkdirs() }
    fun file(rel: String): File {
        val f = File(base, rel).canonicalFile
        require(f == base || f.path.startsWith(base.path + File.separator)) { "Path outside sandbox" }
        return f
    }
    fun join(dir: String, name: String) = if (dir.isEmpty()) name else "$dir/$name"
    fun rel(f: File) = f.relativeTo(base).path
    fun valid(n: String) = n.isNotBlank() && !n.contains('/') && n != "." && n != ".."
    fun list(rel: String): List<File> = file(rel).listFiles().orEmpty().sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    fun mkdir(dir: String, name: String) { require(valid(name)) { "Invalid name" }; check(file(join(dir, name)).mkdirs()) { "Cannot create folder" } }
    fun rename(rel: String, name: String) {
        require(valid(name)) { "Invalid name" }; val f = file(rel); require(f != base)
        check(f.renameTo(File(f.parentFile, name))) { "Rename failed" }
    }
    fun delete(rel: String) { val f = file(rel); require(f != base); check(f.deleteRecursively()) { "Delete failed" } }
    fun paste(srcRel: String, dstDir: String, cut: Boolean) {
        val s = file(srcRel); val d = File(file(dstDir), s.name)
        require(!d.exists()) { "Already exists" }
        require(!(s.isDirectory && (d.path + "/").startsWith(s.path + "/"))) { "Cannot copy into itself" }
        if (cut) { if (!s.renameTo(d)) { s.copyRecursively(d); s.deleteRecursively() } } else s.copyRecursively(d)
    }
    fun importUri(dir: String, name: String, uri: Uri) {
        require(valid(name)) { "Invalid name" }
        val d = File(file(dir), name); require(!d.exists()) { "Already exists" }
        App.ctx.contentResolver.openInputStream(uri)!!.use { i -> d.outputStream().use { i.copyTo(it, 1 shl 20) } }
    }
    fun exportTo(rel: String, uri: Uri) {
        val f = file(rel); require(f.isFile) { "Not a file" }
        App.ctx.contentResolver.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o, 1 shl 20) } }
    }
    fun extract(rel: String) {
        val zip = file(rel); val dest = File(zip.parentFile, zip.nameWithoutExtension).also { it.mkdirs() }
        val b = dest.canonicalPath
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            var e = z.nextEntry
            while (e != null) {
                val out = File(dest, e.name).canonicalFile
                if (out.path != b && !out.path.startsWith(b + File.separator)) throw IOException("Unsafe zip entry")
                if (e.isDirectory) out.mkdirs() else { out.parentFile?.mkdirs(); out.outputStream().use { z.copyTo(it) } }
                z.closeEntry(); e = z.nextEntry
            }
        }
    }
}

@Composable fun FilesScreen(back: () -> Unit) {
    Page(t("مدیریت فایل", "Files"), back, scroll = false) {
        val vm = App.selected()
        if (vm == null) { Text(t("ماشینی وجود ندارد", "No machine"), color = Dim); return@Page }
        val fm = remember(vm.id) { FileManager(App.kali.share(vm.id)) }
        var path by remember(vm.id) { mutableStateOf("") }
        var tick by remember { mutableStateOf(0) }
        var prompt by remember { mutableStateOf("") }; var target by remember { mutableStateOf("") }; var pText by remember { mutableStateOf("") }
        var del by remember { mutableStateOf<String?>(null) }
        var clipboard by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
        var exportRel by remember { mutableStateOf("") }
        fun safe(b: () -> Unit) { try { b() } catch (e: Exception) { Tasks.message.value = e.message ?: e.javaClass.simpleName }; tick++ }
        val imp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
            u?.let {
                val n = App.ctx.contentResolver.query(it, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null } ?: "file"
                safe { fm.importUri(path, n, it) }
            }
        }
        val exp = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { u -> u?.let { safe { fm.exportTo(exportRel, it) } } }
        val entries = remember(path, tick) { runCatching { fm.list(path) }.getOrDefault(emptyList()) }

        Text(t("پوشه اشتراکی ماشین. داخل Kali: ", "VM shared folder. Inside Kali: ") + "sudo mount -t 9p -o trans=virtio share /mnt", color = Dim, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            NButton(t("پوشه جدید", "New folder"), Ic.Add) { prompt = "mkdir"; pText = "" }
            NButton(t("وارد کردن", "Import"), Ic.Upload) { imp.launch(arrayOf("*/*")) }
            clipboard?.let { c -> NButton(t("چسباندن", "Paste"), Ic.Copy, color = Blue) { safe { fm.paste(c.first, path, c.second) }; if (c.second) clipboard = null } }
        }
        Text("/" + path, color = Blue, fontSize = 13.sp)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (path.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().clickable { path = path.substringBeforeLast('/', "") }.padding(10.dp)) { Text("..", color = Txt) }
            }
            items(entries.size) { idx ->
                val f = entries[idx]; val rel = fm.rel(f); var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().clickable(enabled = f.isDirectory) { path = rel }.padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NIcon(if (f.isDirectory) Ic.Folder else Ic.Copy, if (f.isDirectory) Purple else Dim, 20.dp)
                    Column(Modifier.weight(1f)) { Text(f.name, color = Txt, fontSize = 14.sp); if (f.isFile) Text(fmtBytes(f.length()), color = Dim, fontSize = 11.sp) }
                    Box {
                        IconBtn(Ic.Down) { menu = true }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text(t("تغییر نام", "Rename")) }, { menu = false; prompt = "rename"; target = rel; pText = f.name })
                            DropdownMenuItem({ Text(t("کپی", "Copy")) }, { menu = false; clipboard = rel to false })
                            DropdownMenuItem({ Text(t("انتقال", "Move")) }, { menu = false; clipboard = rel to true })
                            if (f.isFile) DropdownMenuItem({ Text(t("صادر کردن", "Export")) }, { menu = false; exportRel = rel; exp.launch(f.name) })
                            if (f.extension.lowercase() == "zip") DropdownMenuItem({ Text(t("استخراج ZIP", "Extract ZIP")) }, { menu = false; Tasks.run("...") { fm.extract(rel) }; tick++ })
                            DropdownMenuItem({ Text(t("حذف", "Delete")) }, { menu = false; del = rel })
                        }
                    }
                }
            }
        }
        if (prompt.isNotEmpty()) AlertDialog(onDismissRequest = { prompt = "" },
            title = { Text(if (prompt == "mkdir") t("پوشه جدید", "New folder") else t("تغییر نام", "Rename")) },
            text = { OutlinedTextField(pText, { pText = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { val k = prompt; prompt = ""
                safe { if (k == "mkdir") fm.mkdir(path, pText) else fm.rename(target, pText) } }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { prompt = "" }) { Text(t("انصراف", "Cancel")) } })
        del?.let { r -> Confirm(t("حذف", "Delete"), r, { del = null; safe { fm.delete(r) } }, { del = null }) }
    }
}
