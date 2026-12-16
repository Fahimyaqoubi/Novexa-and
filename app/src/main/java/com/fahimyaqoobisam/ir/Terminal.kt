package com.fahimyaqoobisam.ir

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Minimal ANSI parser: SGR colours/bold, backspace, drops other escape sequences. */
object Ansi {
    private val pal = longArrayOf(0xFF1E1E2E, 0xFFFF5370, 0xFF3DFFB0, 0xFFFFC857, 0xFF2DA8FF, 0xFFB44DFF, 0xFF4DE1FF, 0xFFE5E5E5,
        0xFF6B6B80, 0xFFFF7A90, 0xFF7DFFCB, 0xFFFFE08A, 0xFF6DC0FF, 0xFFCF85FF, 0xFF8BEBFF, 0xFFFFFFFF)
    private val default = Color(0xFFD0D0E0)

    fun parse(raw: String): AnnotatedString {
        val text = StringBuilder(); val st = ArrayList<Long>()
        var col = 0L; var bold = false; var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\u001B' && i + 1 < raw.length && raw[i + 1] == '[') {
                var j = i + 2
                while (j < raw.length && raw[j] !in '@'..'~') j++
                if (j < raw.length && raw[j] == 'm') {
                    val ps = raw.substring(i + 2, j).split(';').map { it.toIntOrNull() ?: 0 }
                    var k = 0
                    while (k < ps.size) {
                        val n = ps[k]
                        when {
                            n == 0 -> { col = 0L; bold = false }
                            n == 1 -> bold = true
                            n == 22 -> bold = false
                            n in 30..37 -> col = pal[n - 30]
                            n in 90..97 -> col = pal[n - 90 + 8]
                            n == 39 -> col = 0L
                            n == 38 -> k += if (ps.getOrNull(k + 1) == 5) 2 else 4
                        }
                        k++
                    }
                }
                i = j + 1; continue
            }
            if (ch == '\u001B' && i + 1 < raw.length && raw[i + 1] == ']') {
                var j = i + 2
                while (j < raw.length && raw[j] != '\u0007') j++
                i = j + 1; continue
            }
            if (ch == '\u001B') { i += 2; continue }
            when (ch) {
                '\b' -> if (text.isNotEmpty() && text.last() != '\n') { text.setLength(text.length - 1); st.removeAt(st.size - 1) }
                '\r' -> {}
                else -> { text.append(ch); st.add((col and 0xFFFFFFFFL) or (if (bold) 1L shl 40 else 0L)) }
            }
            i++
        }
        return buildAnnotatedString {
            append(text.toString())
            var s = 0
            for (k in 1..st.size) {
                if (k == st.size || st[k] != st[s]) {
                    val v = st[s]; val c = v and 0xFFFFFFFFL
                    addStyle(SpanStyle(color = if (c == 0L) default else Color(c.toInt()),
                        fontWeight = if (v shr 40 != 0L) FontWeight.Bold else null), s, k)
                    s = k
                }
            }
        }
    }
}

@Composable fun TerminalScreen(back: () -> Unit) {
    val s = App.settings; val log = QemuManager.log.value; val st = QemuManager.state.value
    val clip = LocalClipboardManager.current
    val scroll = rememberScrollState()
    val text = remember(log) { Ansi.parse(log) }
    var input by remember { mutableStateOf("") }
    val hist = remember { mutableStateListOf<String>() }
    var hi by remember { mutableStateOf(-1) }
    LaunchedEffect(Unit) { if (QemuManager.state.value == VmState.Running) QemuManager.send("\n") }
    LaunchedEffect(text.length) { scroll.scrollTo(scroll.maxValue) }
    fun send() {
        QemuManager.send(input + "\n"); if (input.isNotBlank()) hist.add(input); hi = -1; input = ""
    }
    fun font(d: Int) { s.termFont = (s.termFont + d).coerceIn(8, 24); s.commit() }
    Page(t("ترمینال", "Terminal"), back, scroll = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            Chip("Ctrl+C", false) { QemuManager.send("\u0003") }
            Chip("Tab", false) { QemuManager.send("\t") }
            Chip("Ctrl+D", false) { QemuManager.send("\u0004") }
            IconBtn(Ic.Up) { if (hist.isNotEmpty()) { hi = if (hi < 0) hist.lastIndex else maxOf(0, hi - 1); input = hist[hi] } }
            IconBtn(Ic.Down) { if (hi >= 0) { hi++; if (hi > hist.lastIndex) { hi = -1; input = "" } else input = hist[hi] } }
            IconBtn(Ic.Close) { QemuManager.clearLog() }
            IconBtn(Ic.Copy) { clip.setText(AnnotatedString(text.text)) }
            Chip("A-", false) { font(-1) }; Chip("A+", false) { font(1) }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF05050A))
                .border(1.dp, Line, RoundedCornerShape(12.dp)).padding(8.dp).verticalScroll(scroll)) {
                SelectionContainer {
                    Text(text, fontFamily = FontFamily.Monospace, fontSize = s.termFont.sp, lineHeight = (s.termFont + 4).sp, color = Color(0xFFD0D0E0))
                }
            }
        }
        if (st != VmState.Running && st != VmState.Starting)
            Text(t("ماشین روشن نیست. از صفحه اصلی آن را روشن کنید.", "The machine is not running. Start it from Home."), color = Amber, fontSize = 12.sp)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(input, { input = it }, modifier = Modifier.weight(1f), singleLine = true,
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }))
            NButton(t("ارسال", "Send")) { send() }
        }
        Spacer(Modifier.height(8.dp))
    }
}
