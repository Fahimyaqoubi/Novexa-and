package com.fahimyaqoobisam.ir

import android.app.Application
import android.content.Context
import androidx.compose.runtime.*

class KaliApp : Application() {
    override fun onCreate() {
        super.onCreate()
        App.ctx = applicationContext
        App.settings = AppSettings(applicationContext)
        App.kali = KaliManager(applicationContext)
        App.reload()
    }
}

object App {
    lateinit var ctx: Context
    lateinit var settings: AppSettings
    lateinit var kali: KaliManager
    val selectedId = mutableStateOf<String?>(null)
    val vms = mutableStateOf<List<VmConfig>>(emptyList())
    fun reload() {
        vms.value = kali.list()
        if (vms.value.none { it.id == selectedId.value }) selectedId.value = vms.value.firstOrNull()?.id
    }
    fun selected(): VmConfig? = vms.value.firstOrNull { it.id == selectedId.value }
}

fun t(fa: String, en: String) = if (App.settings.lang == "fa") fa else en

class AppSettings(ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var lang by mutableStateOf(p.getString("lang", "fa")!!)
    var lowResource by mutableStateOf(p.getBoolean("low", PerformanceManager.isWeak()))
    var accepted by mutableStateOf(p.getBoolean("ok", false))
    var termFont by mutableStateOf(p.getInt("font", 13))
    var adHtml by mutableStateOf(p.getString("ad", null) ?: runCatching { ctx.assets.open("ad.html").bufferedReader().readText() }.getOrDefault(""))
    fun commit() {
        p.edit().putString("lang", lang).putBoolean("low", lowResource).putBoolean("ok", accepted).putInt("font", termFont).putString("ad", adHtml).apply()
    }
}

/** Runs a blocking job off the UI thread; shows a progress dialog and a result message. */
object Tasks {
    val busy = mutableStateOf<String?>(null)
    val message = mutableStateOf<String?>(null)
    fun run(label: String, okMsg: String? = null, block: () -> Unit) {
        if (busy.value != null) return
        busy.value = label
        Thread {
            var m: String? = okMsg
            try { block() } catch (e: Throwable) { m = e.message ?: e.javaClass.simpleName }
            busy.value = null
            message.value = m
            App.reload()
        }.start()
    }
}
