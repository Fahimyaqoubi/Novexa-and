package com.fahimyaqoobisam.ir

import android.Manifest
import android.graphics.Color as AColor
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

val Bg = Color(0xFF07070D); val CardC = Color(0xFF12121F); val Line = Color(0xFF2A2A3A)
val Purple = Color(0xFFB44DFF); val Blue = Color(0xFF2DA8FF); val Txt = Color.White
val Dim = Color(0xFF9A9AB0); val Red = Color(0xFFFF4D6D); val Green = Color(0xFF3DFFB0); val Amber = Color(0xFFFFC857)

enum class Screen { Home, Machine, Create, Storage, Backup, Network, Info, Guide, About, Terminal, Files, Settings, Images }

enum class Ic(val d: String) {
    Play("M7 4 L19 12 L7 20 Z"), Stop("M6 6 H18 V18 H6 Z"),
    Restart("M19 12 A7 7 0 1 1 15.5 5.9 M19 4 V8 H15"),
    Terminal("M4 5 H20 V19 H4 Z M7 9 L10 12 L7 15 M12 15 H17"),
    Sliders("M4 7 H20 M4 12 H20 M4 17 H20 M9 5 V9 M15 10 V14 M8 15 V19"),
    Disk("M4 6 C4 4 20 4 20 6 C20 8 4 8 4 6 M4 6 V18 C4 20 20 20 20 18 V6"),
    Backup("M12 4 V16 M7 11 L12 16 L17 11 M5 20 H19"),
    Net("M2 9 C8 3 16 3 22 9 M5 13 C9 9 15 9 19 13 M9 17 C11 15 13 15 15 17 M12 20 V20.01"),
    Info("M12 3 A9 9 0 1 1 11.99 3 M12 11 V17 M12 7 V7.01"),
    Help("M12 3 A9 9 0 1 1 11.99 3 M9.5 9.5 C9.5 7 14.5 7 14.5 9.5 C14.5 11.5 12 11.5 12 14 M12 17 V17.01"),
    User("M12 4 A4 4 0 1 1 11.99 4 M4 20 C4 14 20 14 20 20"),
    Folder("M3 6 H10 L12 8 H21 V19 H3 Z"),
    Trash("M5 7 H19 M9 7 V4 H15 V7 M7 7 V20 H17 V7 M10 11 V16 M14 11 V16"),
    Back("M15 5 L8 12 L15 19"), Add("M12 5 V19 M5 12 H19"),
    Copy("M8 8 H19 V20 H8 Z M5 16 V4 H16"),
    Chip("M7 7 H17 V17 H7 Z M10 3 V7 M14 3 V7 M10 17 V21 M14 17 V21 M3 10 H7 M3 14 H7 M17 10 H21 M17 14 H21"),
    Desktop("M3 4 H21 V16 H3 Z M8 20 H16 M12 16 V20"),
    Pen("M4 20 L5 15 L16 4 L20 8 L9 19 Z"),
    Search("M10 3 A7 7 0 1 1 9.99 3 M15 15 L21 21"),
    Close("M5 5 L19 19 M19 5 L5 19"),
    Upload("M12 16 V4 M7 9 L12 4 L17 9 M5 20 H19"),
    Up("M5 15 L12 8 L19 15"), Down("M5 9 L12 16 L19 9")
}

@Composable fun NIcon(ic: Ic, tint: Color = Txt, size: Dp = 22.dp, rot: Float = 0f) {
    val v = remember(ic) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(PathParser().parsePathString(ic.d).toNodes(), stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
    }
    Icon(v, null, Modifier.size(size).rotate(rot), tint)
}

@Composable fun KaliTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, secondary = Blue, background = Bg, surface = CardC,
        onBackground = Txt, onSurface = Txt, surfaceContainerHigh = CardC)) {
        Surface(color = Bg, content = content)
    }
}

@Composable fun Neon(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val glow = if (App.settings.lowResource) 0.dp else 6.dp
    Column(modifier.shadow(glow, shape, ambientColor = Purple, spotColor = Purple).clip(shape).background(CardC)
        .border(1.dp, Brush.linearGradient(listOf(Purple.copy(.7f), Blue.copy(.7f))), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable fun NButton(text: String, icon: Ic? = null, modifier: Modifier = Modifier, color: Color = Purple,
                        enabled: Boolean = true, onClick: () -> Unit) {
    val c = if (enabled) color else Dim
    val sh = RoundedCornerShape(12.dp)
    Row(modifier.clip(sh).border(1.dp, c, sh).background(c.copy(.12f)).clickable(enabled, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 11.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (icon != null) { NIcon(icon, c, 18.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, color = c, fontSize = 14.sp)
    }
}

@Composable fun IconBtn(ic: Ic, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).clickable(onClick = onClick).padding(8.dp)) { NIcon(ic, Blue) }
}

@Composable fun Chip(text: String, sel: Boolean, onClick: () -> Unit) {
    val sh = RoundedCornerShape(20.dp); val c = if (sel) Purple else Line
    Text(text, color = if (sel) Txt else Dim, fontSize = 13.sp,
        modifier = Modifier.clip(sh).border(1.dp, c, sh).background(c.copy(.2f)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp))
}

@Composable fun Label(text: String) = Text(text, color = Dim, fontSize = 12.sp)
@Composable fun KV(k: String, v: String, c: Color = Txt) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(k, color = Dim, fontSize = 13.sp); Text(v, color = c, fontSize = 13.sp) }
}
@Composable fun SwitchRow(text: String, v: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(text, color = Txt, fontSize = 14.sp, modifier = Modifier.weight(1f)); Switch(v, onChange, enabled = enabled)
    }
}

@Composable fun Confirm(title: String, text: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(onDismissRequest = onNo, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onClick = onYes) { Text(t("تأیید", "Confirm")) } },
        dismissButton = { TextButton(onClick = onNo) { Text(t("انصراف", "Cancel")) } })
}

@Composable fun Page(title: String, onBack: () -> Unit, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(CircleShape).clickable(onClick = onBack).padding(8.dp)) {
                NIcon(Ic.Back, Txt, 22.dp, if (App.settings.lang == "fa") 180f else 0f)
            }
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt)
        }
        Column(Modifier.weight(1f).fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun NumberChoice(label: String, presets: List<Int>, value: Int, unit: String,
                             fmt: (Int) -> String = { "$it $unit" }, onChange: (Int) -> Unit) {
    var custom by remember { mutableStateOf(value !in presets) }
    var text by remember { mutableStateOf(value.toString()) }
    Label(label)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { p -> Chip(fmt(p), !custom && value == p) { custom = false; onChange(p) } }
        Chip("Custom", custom) { custom = true }
    }
    if (custom) OutlinedTextField(text, { s -> text = s.filter { it.isDigit() }.take(5); text.toIntOrNull()?.let(onChange) },
        singleLine = true, label = { Text(unit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable fun Dot(color: Color, pulse: Boolean) {
    val a = if (pulse && !App.settings.lowResource)
        rememberInfiniteTransition(label = "p").animateFloat(0.4f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a").value
    else 1f
    Box(Modifier.size(12.dp).clip(CircleShape).background(color.copy(alpha = a)))
}

/** Bottom ad slot (Yektanet snippet from assets/ad.html or Settings). Hidden offline, on error and while the keyboard is open. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AdBanner() {
    val ctx = LocalContext.current
    val html = App.settings.adHtml
    var online by remember { mutableStateOf(true) }
    var failed by remember(html) { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { online = withContext(Dispatchers.IO) { NetworkManager.isOnline() }; delay(10000) } }
    if (html.isBlank() || !online || failed || WindowInsets.isImeVisible) return
    fun openExt(u: Uri?) {
        if (u != null && (u.scheme == "http" || u.scheme == "https"))
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    AndroidView(factory = { c ->
        WebView(c).apply {
            setBackgroundColor(0)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.setSupportMultipleWindows(true)
            webViewClient = object : WebViewClient() {
                override fun onReceivedError(v: WebView?, r: WebResourceRequest?, e: WebResourceError?) {
                    if (r?.isForMainFrame == true) failed = true
                }
                override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?): Boolean {
                    if (r != null && r.isForMainFrame && r.hasGesture()) { openExt(r.url); return true }
                    return false
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                    val tmp = WebView(view.context)
                    tmp.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?): Boolean {
                            openExt(r?.url); v?.destroy(); return true
                        }
                    }
                    (resultMsg.obj as WebView.WebViewTransport).webView = tmp
                    resultMsg.sendToTarget(); return true
                }
            }
            // Base URL must be the domain registered in the Yektanet panel.
            loadDataWithBaseURL("https://fahim-yaqoobi.ir/", html, "text/html", "utf-8", null)
        }
    }, modifier = Modifier.fillMaxWidth().height(72.dp), onRelease = { it.destroy() })
}

@Composable fun Root() {
    var screen by remember { mutableStateOf(Screen.Home) }
    val s = App.settings
    BackHandler(screen != Screen.Home) { screen = Screen.Home }
    val home = { screen = Screen.Home }
    CompositionLocalProvider(LocalLayoutDirection provides if (s.lang == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Column(Modifier.fillMaxSize().background(Bg).systemBarsPadding().imePadding()) {
            Box(Modifier.weight(1f)) {
                when (screen) {
                    Screen.Home -> HomeScreen { screen = it }
                    Screen.Machine -> MachineScreen(home) { screen = it }
                    Screen.Create -> CreateScreen({ screen = Screen.Machine }) { screen = Screen.Machine }
                    Screen.Storage -> StorageScreen(home)
                    Screen.Backup -> BackupScreen(home)
                    Screen.Network -> NetworkScreen(home)
                    Screen.Info -> InfoScreen(home)
                    Screen.Guide -> GuideScreen(home)
                    Screen.Images -> ImagesScreen(home)
                    Screen.About -> AboutScreen(home)
                    Screen.Terminal -> TerminalScreen(home)
                    Screen.Files -> FilesScreen(home)
                    Screen.Settings -> SettingsScreen(home) { screen = it }
                }
            }
            if (screen != Screen.Terminal) AdBanner()
        }
        var ok by remember { mutableStateOf(App.settings.accepted) }
        if (!ok) AlertDialog(onDismissRequest = {}, title = { Text(t("شرایط استفاده", "Terms of use")) },
            text = { Text(t("این برنامه یک ماشین مجازی لینوکس جدا از اندروید اجرا می‌کند و به Root گوشی دسترسی ندارد. ابزارهای امنیتی را فقط روی سامانه‌هایی به کار ببرید که مجوز تست آن‌ها را دارید؛ مسئولیت استفاده با کاربر است. برای دریافت ایمیج و نمایش تبلیغات از اینترنت کاربر استفاده می‌شود.",
                "This app runs a Linux virtual machine isolated from Android and has no access to phone root. Use security tools only on systems you are authorised to test; you are responsible for your use. Internet data is used to download the image and to load ads.")) },
            confirmButton = { TextButton(onClick = { App.settings.accepted = true; App.settings.commit(); ok = true }) { Text(t("می‌پذیرم", "I agree")) } })
        Tasks.busy.value?.let {
            AlertDialog(onDismissRequest = {}, confirmButton = {}, title = { Text(it) }, text = { LinearProgressIndicator(Modifier.fillMaxWidth()) })
        }
        Tasks.message.value?.let {
            AlertDialog(onDismissRequest = { Tasks.message.value = null }, text = { Text(it) },
                confirmButton = { TextButton(onClick = { Tasks.message.value = null }) { Text("OK") } })
        }
    }
}

class MainActivity : ComponentActivity() {
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge(SystemBarStyle.dark(AColor.TRANSPARENT), SystemBarStyle.dark(AColor.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { KaliTheme { Root() } }
    }
}
