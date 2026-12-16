package com.fahimyaqoobisam.ir

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Step-by-step install guide (no root, no Termux). Shared by the Images screen and the Help Center. */
val INSTALL_STEPS = listOf(
    "۱) حداقل 6GB فضای خالی (برای Installer کامل 12GB) داشته باشید و به اینترنت وصل باشید.",
    "۲) یکی از دو راه: «دانلود از مخزن رسمی» یا «انتخاب ایمیج از حافظه». فقط ISO نسخه ARM64 (kali-linux-...-installer-arm64.iso) کار می‌کند.",
    "۳) صبر کنید دانلود یا کپی تمام شود. برنامه ماشین «NOVEXA Install» را با دیسک 20GB می‌سازد و نصب‌کننده را روشن می‌کند.",
    "۴) یک برنامه VNC (مثل bVNC) باز کنید و به 127.0.0.1:5901 وصل شوید تا صفحه نصب را ببینید.",
    "۵) زبان و کیبورد را انتخاب کنید، کاربر و رمز بسازید و در پارتیشن‌بندی «Guided - use entire disk» را بزنید. نصب روی شبیه‌سازی نرم‌افزاری کند است و ممکن است چند ساعت طول بکشد؛ گوشی روی شارژر باشد و برنامه بسته نشود.",
    "۶) بعد از پایان نصب، ماشین را خاموش کنید، از Storage گزینه «حذف ISO» را بزنید و ماشین را دوباره روشن کنید.",
    "۷) با کاربری که ساختید وارد شوید. برای ترمینال برنامه: sudo systemctl enable --now serial-getty@ttyAMA0"
)

fun openUrl(ctx: Context, url: String) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    catch (_: ActivityNotFoundException) { Tasks.message.value = url }
}

@Composable fun ImagesScreen(back: () -> Unit) {
    val ctx = LocalContext.current
    val st = QemuManager.state.value
    val prov = Provisioner.status.value
    val busy = prov != null || st == VmState.Starting || st == VmState.Running || st == VmState.ShuttingDown
    val pickInstall = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let { Provisioner.installFromUri(it) { openVnc(ctx) } }
    }
    val pickLive = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let { Provisioner.runIso(it) { openVnc(ctx) } }
    }
    Page(t("ایمیج‌ها (ISO)", "Images (ISO)"), back) {
        if (prov != null) Neon(Modifier.fillMaxWidth()) {
            Text(prov, color = Txt)
            val fr = Provisioner.fraction.value
            if (fr in 0f..1f) LinearProgressIndicator(progress = { fr }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        Neon(Modifier.fillMaxWidth()) {
            Text(t("۱. انتخاب ایمیج از حافظه گوشی", "1. Pick an image from this phone"), color = Purple, fontWeight = FontWeight.Bold)
            Text(t("ISO ای که قبلاً دانلود کرده‌اید را از هر پوشه‌ای انتخاب کنید. فقط نسخه ARM64. SHA256 هنگام انتخاب فایل بررسی نمی‌شود.", "Choose an ARM64 ISO you already downloaded, from any folder. SHA-256 is not verified for picked files."), color = Dim, fontSize = 12.sp)
            NButton(t("نصب روی دیسک مجازی (ISO نصب)", "Install to a virtual disk (installer ISO)"), Ic.Upload, Modifier.fillMaxWidth(), Blue, !busy) { pickInstall.launch(arrayOf("*/*")) }
            NButton(t("اجرای مستقیم (ISO زنده، بدون نصب)", "Run directly (live ISO, no install)"), Ic.Disk, Modifier.fillMaxWidth(), Blue, !busy) { pickLive.launch(arrayOf("*/*")) }
        }

        Neon(Modifier.fillMaxWidth()) {
            Text(t("۲. دانلود از مخزن رسمی Kali", "2. Download from the official Kali repository"), color = Purple, fontWeight = FontWeight.Bold)
            Text(t("دانلود با HTTPS، قابل ادامه و همراه با بررسی SHA256 (نسخه 2026.3 ARM64).", "HTTPS, resumable, SHA-256 verified (2026.3 ARM64)."), color = Dim, fontSize = 12.sp)
            listOf(ISO_NETINST, ISO_FULL).forEach { s ->
                Text(t(s.faName, s.enName), color = Txt, fontSize = 13.sp)
                Text(s.url.substringAfterLast('/'), color = Green, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text("SHA256: " + s.sha256, color = Dim, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                NButton(t("دانلود و نصب", "Download & install"), Ic.Disk, Modifier.fillMaxWidth(), Purple, !busy) { Provisioner.downloadAndInstall(s) { openVnc(ctx) } }
            }
            NButton(t("باز کردن صفحه رسمی دانلود (مرورگر)", "Open the official download page (browser)"), Ic.Net, Modifier.fillMaxWidth(), Blue) { openUrl(ctx, "https://www.kali.org/get-kali/") }
            NButton(t("باز کردن مخزن cdimage.kali.org", "Open cdimage.kali.org"), Ic.Net, Modifier.fillMaxWidth(), Blue) { openUrl(ctx, "https://cdimage.kali.org/") }
        }

        Neon(Modifier.fillMaxWidth()) {
            Text(t("۳. راهنمای نصب (بدون روت، بدون Termux)", "3. Install guide (no root, no Termux)"), color = Purple, fontWeight = FontWeight.Bold)
            INSTALL_STEPS.forEach { Text(it, color = Txt, fontSize = 13.sp) }
        }
    }
}
