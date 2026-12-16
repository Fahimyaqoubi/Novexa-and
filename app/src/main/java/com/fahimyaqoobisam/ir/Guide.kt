package com.fahimyaqoobisam.ir

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private class Cmd(val name: String, val use: String, val syntax: String, val fa: String, val ex: String)
private class Topic(val title: String, val body: String)

private val topics = listOf(
    Topic("نصب Kali مرحله‌به‌مرحله (بدون روت، بدون Termux)", INSTALL_STEPS.joinToString("\n")),
    Topic("معرفی Kali Linux", "Kali توزیعی مبتنی بر Debian برای آموزش امنیت و تست نفوذ مجاز است. فقط روی سامانه‌هایی استفاده کنید که اجازه کتبی تست آن‌ها را دارید."),
    Topic("معرفی ماشین مجازی", "QEMU یک کامپیوتر ARM64 را نرم‌افزاری شبیه‌سازی می‌کند. اندروید به KVM دسترسی نمی‌دهد، پس شبیه‌سازی (TCG) کند است؛ این محدودیت فنی است."),
    Topic("ساخت ماشین جدید", "Home > تنظیمات ماشین > ساخت ماشین جدید. نام، RAM، CPU، حجم و فرمت دیسک را بدهید. مقادیر پیشنهادی بر اساس گوشی شما پر می‌شوند."),
    Topic("انتخاب فایل سیستم‌عامل", "از kali.org/get-kali در بخش Virtual Machines ایمیج QEMU نسخه ARM64 را بگیرید (اگر نبود، ISO نصب arm64). فایل 7z را در گوشی استخراج کنید. در Storage ایمیج qcow2 و فریم‌ور UEFI (مثلاً QEMU_EFI.fd یا edk2-aarch64-code.fd) را وارد کنید."),
    Topic("تنظیم RAM و CPU", "بدون دسکتاپ حداقل 2GB RAM و با دسکتاپ 4GB پیشنهاد می‌شود. تعداد هسته را بیش از نیمی از هسته‌های گوشی نگذارید."),
    Topic("حجم دیسک", "فرمت QCOW2 فقط فضای مصرفی را اشغال می‌کند. حجم را فقط می‌توان افزایش داد؛ بعد از آن داخل Kali پارتیشن را با growpart و resize2fs گسترش دهید."),
    Topic("روشن کردن و اولین ورود", "ترمینال برنامه به کنسول سریال وصل می‌شود. بار اول ماشین را با دسکتاپ روشن کنید، با VNC به 127.0.0.1:5901 وصل شوید، با کاربر kali (رمز پیش‌فرض kali) وارد شوید و بزنید: sudo systemctl enable --now serial-getty@ttyAMA0. بعد از آن ترمینال برنامه کار می‌کند. برای Root: sudo -i"),
    Topic("خاموش کردن صحیح", "دکمه Stop یک درخواست خاموشی ACPI می‌فرستد و تا 60 ثانیه صبر می‌کند. فقط در صورت قفل شدن از Force استفاده کنید؛ ممکن است فایل‌سیستم آسیب ببیند."),
    Topic("فایل‌ها", "ماشین باید گزینه پوشه اشتراکی 9p را فعال داشته باشد. داخل Kali: sudo mount -t 9p -o trans=virtio share /mnt . برنامه فقط به همین پوشه و فایل‌هایی که خودتان وارد می‌کنید دسترسی دارد."),
    Topic("نصب ابزارها", "با APT: sudo apt update سپس sudo apt install نام-بسته . حذف: sudo apt remove نام-بسته . فهرست نصب‌شده‌ها: apt list --installed"),
    Topic("شبکه", "شبکه NAT است؛ IP مهمان 10.0.2.15 است. پورت 2222 گوشی (127.0.0.1) به پورت 22 مهمان هدایت می‌شود. از صفحه شبکه می‌توان ارتباط مهمان را قطع و وصل کرد."),
    Topic("Bash", "متغیر: x=5 و echo \$x . خروجی به فایل: cmd > out.txt . خط لوله: ls | grep txt . اسکریپت: فایلی با خط اول #!/bin/bash بسازید، chmod +x کنید و با ./file اجرا کنید."),
    Topic("پشتیبان‌گیری و بازیابی", "قبل از هر تغییر بزرگ ماشین را خاموش و Backup بگیرید. بازیابی، دیسک قبلی را به‌صورت disk.img.prev نگه می‌دارد."),
    Topic("DNS در اندروید", "حل‌کننده DNS داخلی QEMU روی اندروید کار نمی‌کند. داخل Kali یک DNS صریح بگذارید: echo 'nameserver 1.1.1.1' | sudo tee /etc/resolv.conf . (ایمیج آماده NOVEXA این را از قبل دارد.)"),
    Topic("ماندن ماشین در پس‌زمینه", "اندروید 12 به بعد ممکن است پردازش‌های فرزند را ببندد. برنامه Foreground Service و WakeLock دارد، اما اگر ماشین ناگهان خاموش شد: بهینه‌سازی باتری را برای NOVEXA KALI خاموش کنید و در گزینه‌های توسعه‌دهنده (اندروید 14+) «Disable child process restrictions» را روشن کنید."),
    Topic("رفع مشکلات رایج", "libqemu.so پیدا نشد: docs/BUILD_QEMU.md را اجرا کنید. بوت نمی‌شود: فریم‌ور UEFI و ایمیج ARM64 را بررسی کنید. خیلی کند است: دسکتاپ را خاموش و RAM/CPU را کم کنید. ترمینال خالی است: سرویس serial-getty را فعال کنید.")
)

private val cmds = listOf(
    Cmd("ls", "نمایش فایل‌ها", "ls [گزینه] [مسیر]", "فهرست فایل‌ها را نشان می‌دهد. -l جزئیات و -a فایل‌های مخفی.", "ls -la /etc"),
    Cmd("cd", "تغییر پوشه", "cd [مسیر]", "پوشه جاری را عوض می‌کند. cd به خانه و cd .. به پوشه بالاتر.", "cd /var/log"),
    Cmd("pwd", "مسیر فعلی", "pwd", "مسیر کامل پوشه جاری را چاپ می‌کند.", "pwd"),
    Cmd("cat", "نمایش فایل", "cat فایل", "محتوای فایل متنی را چاپ می‌کند.", "cat /etc/os-release"),
    Cmd("cp", "کپی", "cp [-r] مبدا مقصد", "فایل یا پوشه (با -r) را کپی می‌کند.", "cp -r docs backup"),
    Cmd("mv", "انتقال/تغییر نام", "mv مبدا مقصد", "فایل را جابه‌جا یا تغییر نام می‌دهد.", "mv a.txt b.txt"),
    Cmd("rm", "حذف", "rm [-r] مسیر", "حذف دائمی است و سطل زباله ندارد. -r برای پوشه.", "rm -r old"),
    Cmd("mkdir", "ساخت پوشه", "mkdir [-p] نام", "پوشه می‌سازد. -p مسیرهای تو در تو را هم می‌سازد.", "mkdir -p a/b/c"),
    Cmd("grep", "جست‌وجوی متن", "grep [-i] الگو فایل", "خط‌هایی را که الگو دارند چاپ می‌کند. -i بدون حساسیت به حروف.", "grep -i root /etc/passwd"),
    Cmd("find", "یافتن فایل", "find مسیر -name الگو", "فایل‌ها را بر اساس نام و ویژگی پیدا می‌کند.", "find / -name '*.conf' 2>/dev/null"),
    Cmd("chmod", "مجوز فایل", "chmod حالت فایل", "مجوز خواندن/نوشتن/اجرا را تغییر می‌دهد.", "chmod +x script.sh"),
    Cmd("sudo", "اجرا با Root", "sudo دستور", "دستور را با دسترسی Root داخل Kali اجرا می‌کند. sudo -i شل Root می‌دهد.", "sudo -i"),
    Cmd("apt", "مدیریت بسته", "apt update | install | remove | upgrade", "بسته‌ها را از مخازن Kali نصب، حذف و به‌روز می‌کند.", "sudo apt update && sudo apt install nmap"),
    Cmd("ps", "فهرست پردازش‌ها", "ps aux", "پردازش‌های در حال اجرا را نشان می‌دهد.", "ps aux | grep ssh"),
    Cmd("top", "مانیتور پردازش‌ها", "top", "مصرف CPU و RAM را زنده نشان می‌دهد. با q خارج شوید.", "top"),
    Cmd("kill", "پایان پردازش", "kill [-9] PID", "به پردازش سیگنال می‌فرستد. -9 اجباری است.", "kill -9 1234"),
    Cmd("df", "فضای دیسک", "df -h", "فضای مصرفی و آزاد فایل‌سیستم‌ها را نشان می‌دهد.", "df -h"),
    Cmd("ip", "تنظیمات شبکه", "ip a", "آدرس‌ها و وضعیت کارت‌های شبکه را نشان می‌دهد.", "ip a"),
    Cmd("ping", "آزمون اتصال", "ping -c N میزبان", "N بسته می‌فرستد و دسترسی به میزبان را می‌سنجد.", "ping -c 4 kali.org"),
    Cmd("nano", "ویرایشگر متن", "nano فایل", "ویرایشگر ساده ترمینال. ذخیره Ctrl+O و خروج Ctrl+X.", "nano notes.txt"),
    Cmd("tar", "فشرده‌سازی", "tar -xzf فایل.tar.gz", "آرشیو را استخراج (x) یا می‌سازد (c).", "tar -xzf data.tar.gz"),
    Cmd("systemctl", "مدیریت سرویس", "systemctl status|start|stop سرویس", "سرویس‌های سیستم را کنترل می‌کند.", "sudo systemctl status ssh"),
    Cmd("echo", "چاپ متن", "echo متن", "متن یا مقدار متغیر را چاپ می‌کند.", "echo \$HOME")
)

@Composable fun GuideScreen(back: () -> Unit) {
    var q by remember { mutableStateOf("") }
    Page(t("راهنما", "Help Center"), back) {
        OutlinedTextField(q, { q = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), label = { Text(t("جست‌وجو", "Search")) })
        val k = q.trim().lowercase()
        topics.filter { k.isEmpty() || (it.title + it.body).lowercase().contains(k) }.forEach {
            Neon(Modifier.fillMaxWidth()) { Text(it.title, color = Purple, fontWeight = FontWeight.Bold); Text(it.body, color = Txt, fontSize = 13.sp) }
        }
        cmds.filter { k.isEmpty() || (it.name + it.use + it.fa).lowercase().contains(k) }.forEach {
            Neon(Modifier.fillMaxWidth()) {
                Text(it.name, color = Blue, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                KV("کاربرد", it.use); KV("ساختار", it.syntax)
                Text(it.fa, color = Txt, fontSize = 13.sp)
                Text("مثال: " + it.ex, color = Green, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}
