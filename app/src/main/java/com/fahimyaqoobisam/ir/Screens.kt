package com.fahimyaqoobisam.ir

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

fun stateText(s: VmState) = when (s) {
    VmState.Stopped -> t("متوقف", "Stopped"); VmState.Starting -> t("در حال روشن شدن", "Starting")
    VmState.Running -> t("در حال اجرا", "Running"); VmState.ShuttingDown -> t("در حال خاموش شدن", "Shutting Down")
    VmState.Error -> t("خطا", "Error")
}
fun stateColor(s: VmState) = when (s) {
    VmState.Running -> Green; VmState.Starting, VmState.ShuttingDown -> Amber; VmState.Error -> Red; else -> Dim
}
fun fmtBytes(b: Long): String = when {
    b >= StorageManager.GB -> "%.1f GB".format(b / StorageManager.GB.toDouble())
    b >= 1048576 -> "%.1f MB".format(b / 1048576.0); else -> "$b B"
}
fun openVnc(ctx: Context) {
    val vm = App.selected()
    val ok = vm != null && QemuManager.isActive(vm.id) && QemuManager.state.value == VmState.Running && vm.desktop &&
        (!App.settings.lowResource || !App.kali.disk(vm.id).exists())
    if (!ok) { Tasks.message.value = t("دسکتاپ را در تنظیمات ماشین فعال کنید (Low Resource خاموش) و ماشین را روشن کنید.", "Enable Desktop in machine settings (Low Resource off) and start the machine."); return }
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("vnc://127.0.0.1:5901"))) }
    catch (e: ActivityNotFoundException) { Tasks.message.value = t("یک برنامه VNC مثل bVNC نصب کنید و به 127.0.0.1:5901 وصل شوید.", "Install a VNC client (e.g. bVNC) and connect to 127.0.0.1:5901.") }
}

private class Tile(val ic: Ic, val label: String, val go: () -> Unit)

@Composable fun HomeScreen(nav: (Screen) -> Unit) {
    val ctx = LocalContext.current; val s = App.settings
    val pickIso = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let { Provisioner.runIso(it) { openVnc(ctx) } }
    }
    val vm = App.selected(); val st0 = QemuManager.state.value
    val active = vm != null && QemuManager.activeId.value == vm.id
    val st = if (active) st0 else VmState.Stopped
    var stats by remember { mutableStateOf(QemuManager.Stats(null, null)) }
    var hot by remember { mutableStateOf(false) }
    var used by remember { mutableStateOf(0L) }
    LaunchedEffect(vm?.id) {
        while (true) {
            withContext(Dispatchers.IO) {
                stats = QemuManager.stats(); hot = PerformanceManager.hot()
                used = vm?.let { StorageManager.usedBytes(App.kali.disk(it.id)) } ?: 0L
            }
            delay(if (s.lowResource) 3000 else 1500)
        }
    }
    val tiles = listOf(
        Tile(Ic.Terminal, t("ترمینال", "Terminal")) { nav(Screen.Terminal) },
        Tile(Ic.Folder, t("فایل‌ها", "Files")) { nav(Screen.Files) },
        Tile(Ic.Desktop, t("دسکتاپ", "Desktop")) { openVnc(ctx) },
        Tile(Ic.Sliders, t("تنظیمات ماشین", "Machine")) { nav(Screen.Machine) },
        Tile(Ic.Disk, t("ایمیج‌ها (ISO)", "Images (ISO)")) { nav(Screen.Images) },
        Tile(Ic.Disk, t("مدیریت حافظه", "Storage")) { nav(Screen.Storage) },
        Tile(Ic.Backup, t("پشتیبان‌گیری", "Backup")) { nav(Screen.Backup) },
        Tile(Ic.Net, t("شبکه", "Network")) { nav(Screen.Network) },
        Tile(Ic.Chip, t("اطلاعات سیستم", "System")) { nav(Screen.Info) },
        Tile(Ic.Help, t("راهنما", "Help")) { nav(Screen.Guide) },
        Tile(Ic.Sliders, t("تنظیمات", "Settings")) { nav(Screen.Settings) },
        Tile(Ic.User, t("درباره", "About")) { nav(Screen.About) }
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("NOVEXA KALI", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Purple)
        val prov = Provisioner.status.value
        val busyNow = st0 == VmState.Starting || st0 == VmState.Running || st0 == VmState.ShuttingDown
        Neon(Modifier.fillMaxWidth()) {
            if (prov != null) {
                Text(prov, color = Txt)
                val fr = Provisioner.fraction.value
                if (fr in 0f..1f) LinearProgressIndicator(progress = { fr }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (st0 == VmState.Running && active) {
                NButton(t("ورود به Kali", "Open Kali"), Ic.Terminal, Modifier.fillMaxWidth(), Green) { nav(Screen.Terminal) }
            } else {
                NButton(t("روشن کردن Kali", "Start Kali"), Ic.Play, Modifier.fillMaxWidth(), Green, !busyNow) { Provisioner.oneTap { nav(Screen.Terminal) } }
                Text(t("فقط همین دکمه را بزنید؛ بقیه کارها خودکار انجام می‌شود.", "Just tap this; everything else is automatic."), color = Dim, fontSize = 12.sp)
                NButton(t("اجرای مستقیم فایل ISO", "Run an ISO file"), Ic.Disk, Modifier.fillMaxWidth(), Blue, !busyNow) { pickIso.launch(arrayOf("*/*")) }
                NButton(t("ایمیج‌ها: انتخاب از گوشی / دانلود رسمی / راهنما", "Images: pick / official download / guide"), Ic.Disk, Modifier.fillMaxWidth(), Purple, !busyNow) { nav(Screen.Images) }
            }
        }
        if (vm != null) {
            Neon(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Dot(stateColor(st), st == VmState.Starting || st == VmState.ShuttingDown)
                    Text(vm.name, color = Txt, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(stateText(st), color = stateColor(st))
                }
                if (st0 == VmState.Error && active) Text(QemuManager.error.value, color = Red, fontSize = 12.sp)
                if (hot) Text(t("دمای گوشی بالاست؛ ماشین را خاموش کنید یا منابع را کم کنید.", "Phone is hot; stop the VM or lower resources."), color = Amber, fontSize = 12.sp)
                PerformanceManager.warnings(vm).forEach { Text(it, color = Amber, fontSize = 12.sp) }
                val up = if (active) QemuManager.uptimeSec() else 0
                KV("RAM", stats.rssMb?.let { "$it MB" } ?: "—")
                KV("CPU", stats.cpuPct?.let { "$it%" } ?: "—")
                KV(t("دیسک روی گوشی", "Disk on phone"), "${fmtBytes(used)} / ${vm.diskGb} GB")
                KV("Uptime", "%d:%02d:%02d".format(up / 3600, up / 60 % 60, up % 60))
                KV("VM Status", stateText(st))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val busyVm = st0 == VmState.Starting || st0 == VmState.Running || st0 == VmState.ShuttingDown
                NButton(t("روشن", "Start"), Ic.Play, Modifier.weight(1f), Green, !busyVm) {
                    Provisioner.oneTap { nav(Screen.Terminal) }
                }
                if (st == VmState.ShuttingDown) NButton(t("اجبار", "Force"), Ic.Stop, Modifier.weight(1f), Red) { QemuManager.forceStop() }
                else NButton(t("خاموش", "Stop"), Ic.Stop, Modifier.weight(1f), Red, active && (st == VmState.Running || st == VmState.Starting)) { QemuManager.stop() }
                NButton(t("ریستارت", "Restart"), Ic.Restart, Modifier.weight(1f), Blue, active && st == VmState.Running) { QemuManager.restart(vm) }
            }
            if (App.vms.value.size > 1) {
                Label(t("ماشین انتخابی", "Selected machine"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    App.vms.value.forEach { v -> Chip(v.name, v.id == vm.id) { App.selectedId.value = v.id } }
                }
            }
        }
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { tl ->
                    Neon(Modifier.weight(1f).clickable { tl.go() }) { NIcon(tl.ic, Purple, 26.dp); Text(tl.label, color = Txt, fontSize = 14.sp) }
                }
                if (row.size < 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable fun MachineScreen(back: () -> Unit, nav: (Screen) -> Unit) {
    Page(t("ماشین‌ها", "Machines"), back) {
        NButton(t("ساخت ماشین جدید", "Create machine"), Ic.Add) { nav(Screen.Create) }
        val vm = App.selected()
        if (vm == null) return@Page
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            App.vms.value.forEach { v -> Chip(v.name, v.id == vm.id) { App.selectedId.value = v.id } }
        }
        val locked = QemuManager.isActive(vm.id)
        if (locked) Text(t("برای ویرایش، ماشین را خاموش کنید.", "Stop the machine to edit."), color = Amber)
        key(vm.id) {
            var ram by remember { mutableStateOf(vm.ramMb) }; var cpu by remember { mutableStateOf(vm.cpus) }
            var desktop by remember { mutableStateOf(vm.desktop) }; var net by remember { mutableStateOf(vm.network) }
            var share by remember { mutableStateOf(vm.share) }; var name by remember { mutableStateOf(vm.name) }
            var del1 by remember { mutableStateOf(false) }; var del2 by remember { mutableStateOf(false) }; var confirmName by remember { mutableStateOf("") }
            Neon(Modifier.fillMaxWidth()) {
                NumberChoice("RAM", listOf(512, 1024, 2048, 3072, 4096), ram, "MB", { if (it < 1024) "$it MB" else "${it / 1024} GB" }) { ram = it }
                NumberChoice("CPU", listOf(1, 2, 4), cpu, "Core", { "$it Core" }) { cpu = it }
                SwitchRow(t("دسکتاپ گرافیکی (VNC)", "Graphical desktop (VNC)"), desktop) { desktop = it }
                SwitchRow(t("شبکه (NAT)", "Network (NAT)"), net) { net = it }
                SwitchRow(t("پوشه اشتراکی 9p با Android", "9p shared folder with Android"), share) { share = it }
                NButton(t("ذخیره", "Save"), Ic.Backup, enabled = !locked) {
                    App.kali.save(vm.copy(ramMb = ram, cpus = cpu, desktop = desktop, network = net, share = share)); App.reload()
                    Tasks.message.value = t("ذخیره شد (اعمال در بوت بعدی)", "Saved (applies on next boot)")
                }
            }
            Neon(Modifier.fillMaxWidth()) {
                OutlinedTextField(name, { name = it.take(40) }, singleLine = true, label = { Text(t("نام", "Name")) }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NButton(t("تغییر نام", "Rename"), Ic.Pen, enabled = !locked) { Tasks.run("...") { App.kali.rename(vm.id, name) } }
                    NButton(t("کپی ماشین", "Clone"), Ic.Copy, enabled = !locked) { Tasks.run(t("در حال کپی...", "Cloning..."), t("انجام شد", "Done")) { App.kali.clone(vm.id) } }
                }
                NButton(t("حذف ماشین", "Delete machine"), Ic.Trash, color = Red, enabled = !locked) { del1 = true }
            }
            if (del1) Confirm(t("حذف ماشین", "Delete machine"), t("دیسک و فایل‌های این ماشین حذف می‌شود. پشتیبان‌ها حفظ می‌شوند. ادامه می‌دهید؟", "The machine's disk and files will be deleted. Backups are kept. Continue?"),
                { del1 = false; del2 = true; confirmName = "" }, { del1 = false })
            if (del2) AlertDialog(onDismissRequest = { del2 = false },
                title = { Text(t("تأیید نهایی", "Final confirmation")) },
                text = { Column { Text(t("برای تأیید، نام ماشین را بنویسید:", "Type the machine name to confirm:") + " " + vm.name)
                    OutlinedTextField(confirmName, { confirmName = it }, singleLine = true) } },
                confirmButton = { TextButton(enabled = confirmName == vm.name, onClick = { del2 = false; Tasks.run("...") { App.kali.delete(vm.id) } }) { Text(t("حذف", "Delete")) } },
                dismissButton = { TextButton(onClick = { del2 = false }) { Text(t("انصراف", "Cancel")) } })
        }
    }
}

@Composable fun CreateScreen(back: () -> Unit, done: () -> Unit) {
    val rec = remember { PerformanceManager.recommend() }
    var name by remember { mutableStateOf("Kali") }
    var ram by remember { mutableStateOf(rec.first) }; var cpu by remember { mutableStateOf(rec.second) }
    var gb by remember { mutableStateOf(16) }; var fmt by remember { mutableStateOf("qcow2") }
    var desktop by remember { mutableStateOf(false) }
    val usable = StorageManager.usableBytes()
    Page(t("ساخت ماشین", "Create machine"), back) {
        Text(t("مقادیر پیشنهادی برای این گوشی انتخاب شده است.", "Defaults are recommended for this phone."), color = Dim, fontSize = 12.sp)
        OutlinedTextField(name, { name = it.take(40) }, singleLine = true, label = { Text(t("نام", "Name")) }, modifier = Modifier.fillMaxWidth())
        NumberChoice("RAM", listOf(512, 1024, 2048, 3072, 4096), ram, "MB", { if (it < 1024) "$it MB" else "${it / 1024} GB" }) { ram = it }
        NumberChoice("CPU", listOf(1, 2, 4), cpu, "Core", { "$it Core" }) { cpu = it }
        NumberChoice(t("حجم دیسک", "Disk size"), listOf(4, 8, 16, 32, 64), gb, "GB", { "$it GB" }) { gb = it }
        Label(t("فرمت دیسک", "Disk format"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("qcow2", "raw").forEach { Chip(it.uppercase(), fmt == it) { fmt = it } } }
        SwitchRow(t("دسکتاپ گرافیکی", "Graphical desktop"), desktop && !App.settings.lowResource, !App.settings.lowResource) { desktop = it }
        KV(t("فضای قابل استفاده", "Usable space"), fmtBytes(usable))
        if (gb * StorageManager.GB > usable) Text(t("حجم دیسک از فضای قابل استفاده بیشتر است.", "Disk is larger than usable space."), color = Red)
        NButton(t("ساخت", "Create"), Ic.Add, enabled = gb * StorageManager.GB <= usable && name.isNotBlank()) {
            Tasks.run(t("در حال ساخت دیسک...", "Creating disk...")) {
                val c = App.kali.create(name, ram, cpu, gb, fmt, desktop); App.reload(); App.selectedId.value = c.id
            }
            done()
        }
    }
}

@Composable fun StorageScreen(back: () -> Unit) {
    Page(t("مدیریت حافظه", "Storage Manager"), back) {
        val vm = App.selected()
        if (vm == null) { Text(t("ماشینی وجود ندارد", "No machine"), color = Dim); return@Page }
        val disk = App.kali.disk(vm.id); val locked = QemuManager.isActive(vm.id)
        var pendingDisk by remember { mutableStateOf<Uri?>(null) }
        var newGb by remember { mutableStateOf(maxOf(16, vm.diskGb * 2)) }
        val pickDisk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingDisk = it }
        val pickFw = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
            u?.let { Tasks.run(t("در حال وارد کردن...", "Importing..."), t("انجام شد", "Done")) { StorageManager.copyFromUri(it, App.kali.firmware(vm.id)) } } }
        val pickIso = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
            u?.let { Tasks.run(t("در حال وارد کردن...", "Importing..."), t("انجام شد", "Done")) { StorageManager.copyFromUri(it, App.kali.iso(vm.id)) } } }
        Neon(Modifier.fillMaxWidth()) {
            val used = StorageManager.usedBytes(disk)
            KV(t("فرمت", "Format"), vm.diskFormat.uppercase())
            KV(t("ظرفیت کل", "Total"), "${vm.diskGb} GB")
            KV(t("مصرف‌شده روی گوشی", "Used on phone"), fmtBytes(used))
            KV(t("باقی‌مانده تا ظرفیت", "Remaining to cap"), fmtBytes((vm.diskGb * StorageManager.GB - used).coerceAtLeast(0)))
            KV(t("فضای آزاد گوشی", "Phone free space"), fmtBytes(StorageManager.freeBytes()))
            KV(t("دیسک", "Disk"), if (disk.exists()) "OK" else "—", if (disk.exists()) Green else Red)
            KV("UEFI firmware", if (App.kali.firmware(vm.id).exists()) "OK" else "—", if (App.kali.firmware(vm.id).exists()) Green else Red)
            KV("ISO", if (App.kali.iso(vm.id).exists()) "OK" else "—")
        }
        Neon(Modifier.fillMaxWidth()) {
            NButton(t("وارد کردن ایمیج دیسک (qcow2/raw)", "Import disk image (qcow2/raw)"), Ic.Upload, enabled = !locked) { pickDisk.launch(arrayOf("*/*")) }
            NButton(t("وارد کردن فریم‌ور UEFI", "Import UEFI firmware"), Ic.Upload, enabled = !locked) { pickFw.launch(arrayOf("*/*")) }
            NButton(t("وارد کردن ISO نصب", "Import installer ISO"), Ic.Upload, enabled = !locked) { pickIso.launch(arrayOf("*/*")) }
            if (App.kali.iso(vm.id).exists()) NButton(t("حذف ISO", "Remove ISO"), Ic.Trash, color = Red, enabled = !locked) { App.kali.iso(vm.id).delete(); App.reload() }
        }
        Neon(Modifier.fillMaxWidth()) {
            NumberChoice(t("افزایش حجم دیسک", "Grow disk"), listOf(8, 16, 32, 64, 128), newGb, "GB", { "$it GB" }) { newGb = it }
            Text(t("پس از افزایش، پارتیشن را داخل Kali گسترش دهید (growpart / resize2fs).", "After growing, expand the partition inside Kali (growpart / resize2fs)."), color = Dim, fontSize = 12.sp)
            NButton(t("اعمال", "Apply"), Ic.Disk, enabled = !locked && newGb > vm.diskGb) {
                Tasks.run(t("در حال تغییر اندازه...", "Resizing..."), t("انجام شد", "Done")) { StorageManager.grow(vm.id, newGb) }
            }
        }
        pendingDisk?.let { u ->
            Confirm(t("جایگزینی دیسک", "Replace disk"), t("دیسک فعلی این ماشین با ایمیج انتخابی جایگزین می‌شود. قبلش پشتیبان بگیرید. ادامه؟", "The current disk will be replaced by the selected image. Make a backup first. Continue?"),
                { pendingDisk = null; Tasks.run(t("در حال وارد کردن دیسک...", "Importing disk..."), t("انجام شد", "Done")) { StorageManager.importDisk(vm.id, u) } },
                { pendingDisk = null })
        }
    }
}

@Composable fun BackupScreen(back: () -> Unit) {
    Page(t("پشتیبان‌گیری", "Backup Manager"), back) {
        val vm = App.selected()
        if (vm == null) { Text(t("ماشینی وجود ندارد", "No machine"), color = Dim); return@Page }
        var tick by remember { mutableStateOf(0) }
        var restore by remember { mutableStateOf<File?>(null) }
        val items = remember(vm.id, tick, Tasks.busy.value) { BackupManager.list(vm.id) }
        NButton(t("پشتیبان‌گیری اکنون", "Backup now"), Ic.Backup, enabled = !QemuManager.isActive(vm.id)) {
            Tasks.run(t("در حال پشتیبان‌گیری...", "Backing up..."), t("انجام شد", "Done")) { BackupManager.backup(vm.id) }
        }
        Text(t("بازیابی، دیسک قبلی را به‌صورت disk.img.prev نگه می‌دارد.", "Restore keeps the previous disk as disk.img.prev."), color = Dim, fontSize = 12.sp)
        items.forEach { f ->
            Neon(Modifier.fillMaxWidth()) {
                Text(DateFormat.getDateTimeInstance().format(Date(f.lastModified())), color = Txt)
                KV(t("حجم", "Size"), fmtBytes(f.length()))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NButton(t("بازیابی", "Restore"), Ic.Restart, color = Blue, enabled = !QemuManager.isActive(vm.id)) { restore = f }
                    NButton(t("حذف", "Delete"), Ic.Trash, color = Red) { f.delete(); tick++ }
                }
            }
        }
        restore?.let { f -> Confirm(t("بازیابی", "Restore"), t("دیسک فعلی با این پشتیبان جایگزین می‌شود.", "The current disk will be replaced by this backup."),
            { restore = null; Tasks.run(t("در حال بازیابی...", "Restoring..."), t("انجام شد", "Done")) { BackupManager.restore(vm.id, f) } }, { restore = null }) }
    }
}

@Composable fun NetworkScreen(back: () -> Unit) {
    Page(t("شبکه", "Network"), back) {
        val vm = App.selected(); val running = QemuManager.state.value == VmState.Running
        var online by remember { mutableStateOf(NetworkManager.isOnline()) }
        LaunchedEffect(Unit) { while (true) { online = withContext(Dispatchers.IO) { NetworkManager.isOnline() }; delay(3000) } }
        Neon(Modifier.fillMaxWidth()) {
            KV(t("اینترنت گوشی", "Phone internet"), if (online) "OK" else "—", if (online) Green else Red)
            KV(t("حالت", "Mode"), "NAT (QEMU user)")
            KV(t("IP مهمان", "Guest IP"), NetworkManager.GUEST_IP)
            KV("SSH", "127.0.0.1:2222 -> guest:22")
            if (vm != null) KV(t("لینک مهمان", "Guest link"), if (QemuManager.linkUp.value) "UP" else "DOWN")
        }
        if (vm != null) {
            var net by remember(vm.id) { mutableStateOf(vm.network) }
            SwitchRow(t("شبکه فعال (بوت بعدی)", "Network enabled (next boot)"), net, !QemuManager.isActive(vm.id)) { net = it; App.kali.save(vm.copy(network = it)); App.reload() }
            NButton(if (QemuManager.linkUp.value) t("قطع ارتباط شبکه مهمان", "Disconnect guest network") else t("وصل کردن شبکه مهمان", "Reconnect guest network"),
                Ic.Net, enabled = running && vm.network) { QemuManager.setLink(!QemuManager.linkUp.value) }
        }
    }
}

@Composable fun InfoScreen(back: () -> Unit) {
    Page(t("اطلاعات سیستم", "System Information"), back) {
        val vm = App.selected()
        fun ok(b: Boolean) = if (b) "OK" else "—"
        Neon(Modifier.fillMaxWidth()) {
            KV("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            KV("ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "?")
            KV("RAM", "${PerformanceManager.totalRamMb()} MB (${PerformanceManager.availRamMb()} ${t("آزاد", "free")})")
            KV("CPU cores", "${PerformanceManager.cores()}")
            KV(t("دمای گوشی", "Thermal"), PerformanceManager.thermal().toString(), if (PerformanceManager.hot()) Red else Txt)
            KV(t("گوشی ضعیف", "Weak device"), PerformanceManager.isWeak().toString())
            KV("libqemu.so", ok(QemuManager.binary("libqemu.so").exists()), if (QemuManager.binary("libqemu.so").exists()) Green else Red)
            KV("libqemu_img.so", ok(QemuManager.binary("libqemu_img.so").exists()), if (QemuManager.binary("libqemu_img.so").exists()) Green else Red)
            KV(t("شتاب‌دهنده", "Accelerator"), "TCG (no KVM)")
            if (vm != null) {
                KV(t("دیسک", "Disk"), ok(App.kali.disk(vm.id).exists()))
                KV("UEFI", ok(App.kali.firmware(vm.id).exists()))
            }
        }
        if (vm != null) { Label("QEMU command"); Text(QemuManager.buildCommand(vm).joinToString(" ").replace(App.ctx.filesDir.path, "~"), color = Dim, fontSize = 11.sp) }
    }
}

@Composable fun SettingsScreen(back: () -> Unit, nav: (Screen) -> Unit) {
    val s = App.settings
    Page(t("تنظیمات", "Settings"), back) {
        Neon(Modifier.fillMaxWidth()) {
            Label(t("زبان", "Language"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("فارسی", s.lang == "fa") { s.lang = "fa"; s.commit() }
                Chip("English", s.lang == "en") { s.lang = "en"; s.commit() }
            }
            Text(t("تم: تاریک نئونی (ثابت)", "Theme: Neon Dark (fixed)"), color = Dim, fontSize = 12.sp)
            SwitchRow(t("حالت Low Resource (دسکتاپ خاموش، RAM حداکثر 1GB، انیمیشن کم)", "Low Resource Mode (no desktop, RAM max 1 GB, fewer animations)"), s.lowResource) { s.lowResource = it; s.commit() }
            KV(t("اندازه فونت ترمینال", "Terminal font"), "${s.termFont} sp")
            Slider(s.termFont.toFloat(), { s.termFont = it.toInt() }, valueRange = 8f..24f, onValueChangeFinished = { s.commit() })
        }
        Neon(Modifier.fillMaxWidth()) {
            Label(t("کد تبلیغ یکتانت (HTML/اسکریپت از پنل شما)", "Yektanet ad snippet (HTML/script from your panel)"))
            OutlinedTextField(s.adHtml, { s.adHtml = it; s.commit() }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            NButton("VM", Ic.Sliders) { nav(Screen.Machine) }; NButton("Storage", Ic.Disk) { nav(Screen.Storage) }
            NButton("Network", Ic.Net) { nav(Screen.Network) }; NButton("Backup", Ic.Backup) { nav(Screen.Backup) }
        }
    }
}

@Composable fun AboutScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    Page(t("درباره", "About"), back) {
        Neon(Modifier.fillMaxWidth()) {
            Text("NOVEXA KALI", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Purple)
            KV("Application", "NOVEXA KALI"); KV("Developer", "Fahim Yaqoobi")
            KV("Website", "fahim-yaqoobi.ir"); KV("Version", "1.0.0"); KV("Package", "com.fahimyaqoobisam.ir")
        }
        NButton("fahim-yaqoobi.ir", Ic.Net, color = Blue) {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://fahim-yaqoobi.ir"))) }
        }
        Text(t("Root داخل ماشین مجازی فقط روی سیستم مهمان است و به Root اندروید دسترسی ندارد. ابزارها را فقط روی سامانه‌های مجاز به کار ببرید.",
            "Root inside the VM applies to the guest only, not Android. Use the tools only on systems you are authorised to test."), color = Dim, fontSize = 12.sp)
    }
}
