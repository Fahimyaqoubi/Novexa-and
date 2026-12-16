package com.fahimyaqoobisam.ir

import android.app.ActivityManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager

object NetworkManager {
    /** QEMU user-mode (NAT) networking always gives the guest this address. */
    const val GUEST_IP = "10.0.2.15"
    fun isOnline(): Boolean {
        val cm = App.ctx.getSystemService(ConnectivityManager::class.java)
        val c = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

object PerformanceManager {
    private fun mem(): ActivityManager.MemoryInfo {
        val mi = ActivityManager.MemoryInfo()
        App.ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi); return mi
    }
    fun totalRamMb() = mem().totalMem / 1048576
    fun availRamMb() = mem().availMem / 1048576
    fun cores(): Int = Runtime.getRuntime().availableProcessors()
    fun isWeak() = totalRamMb() <= 3500 || cores() <= 4
    fun thermal(): Int =
        if (Build.VERSION.SDK_INT >= 29) App.ctx.getSystemService(PowerManager::class.java).currentThermalStatus else 0
    fun hot() = thermal() >= 3

    fun recommend(): Pair<Int, Int> {
        val total = totalRamMb()
        val ram = when { total < 3000 -> 1024; total < 6000 -> 2048; else -> 4096 }
        return ram to maxOf(1, minOf(cores() / 2, 4))
    }

    fun warnings(c: VmConfig): List<String> {
        val w = mutableListOf<String>()
        if (c.ramMb > totalRamMb() / 2) w += t("RAM انتخابی بیش از نصف RAM گوشی است", "Selected RAM is over half of the phone's RAM")
        if (c.cpus > cores()) w += t("تعداد هسته بیش از هسته‌های گوشی است", "More vCPUs than phone cores")
        if (c.desktop && isWeak()) w += t("دسکتاپ روی این گوشی بسیار کند خواهد بود", "Desktop will be very slow on this phone")
        if (c.ramMb < 1024) w += t("کمتر از 1GB RAM برای Kali ناپایدار است", "Under 1 GB RAM is unstable for Kali")
        return w
    }

    fun blockReason(c: VmConfig): String? {
        val ram = if (App.settings.lowResource) minOf(c.ramMb, 1024) else c.ramMb
        return if (ram > totalRamMb() * 3 / 4) t("RAM انتخابی برای این گوشی بیش از حد است", "Selected RAM is too large for this phone") else null
    }
}
