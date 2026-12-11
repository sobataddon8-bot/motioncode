package studio.fennxy.codetovideo

import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Design system sendiri: tidak ada komponen Material/bawaan Android. */
object C {
    val Bg = Color(0xFF05060D); val Panel = Color(0xFF0B0D1A); val Line = Color(0xFF1B2040)
    val Neon = Color(0xFF00F5D4); val Pink = Color(0xFFFF2BD6)
    val Txt = Color(0xFFE6E9FF); val Dim = Color(0xFF6B7194)
}
private val shape = RoundedCornerShape(10.dp)

@Composable
fun T(s: String, color: Color = C.Txt, size: Int = 14, bold: Boolean = false, mono: Boolean = false, modifier: Modifier = Modifier) =
    BasicText(s, modifier, TextStyle(color = color, fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default))

fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit) = composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun NeonButton(text: String, modifier: Modifier = Modifier, accent: Color = C.Neon, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val a = if (enabled) accent else C.Dim
    Box(modifier.clip(shape).background(if (filled) a.copy(alpha = .16f) else Color.Transparent)
        .border(1.dp, Brush.horizontalGradient(listOf(a, a.copy(alpha = .35f))), shape)
        .tap(enabled, onClick).padding(horizontal = 18.dp, vertical = 11.dp), contentAlignment = Alignment.Center) {
        T(text.uppercase(), a, 13, true, true)
    }
}

@Composable
fun NeonChip(text: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.clip(shape).background(if (selected) C.Neon else C.Panel)
        .border(1.dp, if (selected) C.Neon else C.Line, shape)
        .tap(enabled, onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
        T(text, if (selected) Color.Black else if (enabled) C.Txt else C.Line, 13, true, true)
    }
}

@Composable
fun NeonField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    Column(modifier) {
        T(label.uppercase(), C.Dim, 11, true, true); Spacer(Modifier.height(4.dp))
        BasicTextField(value, onChange, Modifier.fillMaxWidth().clip(shape).background(C.Panel).border(1.dp, C.Line, shape).padding(12.dp),
            textStyle = TextStyle(color = C.Txt, fontSize = 14.sp), cursorBrush = SolidColor(C.Neon))
    }
}

@Composable
fun NeonBar(p: Float, modifier: Modifier = Modifier) =
    Canvas(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))) {
        drawRect(C.Line)
        drawRect(Brush.horizontalGradient(listOf(C.Neon, C.Pink)), size = Size(size.width * p.coerceIn(0f, 1f), size.height))
    }

@Composable
fun NeonSlider(v: Float, range: ClosedFloatingPointRange<Float>, enabled: Boolean = true, onChange: (Float) -> Unit) {
    val frac = ((v - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Canvas(Modifier.fillMaxWidth().height(32.dp).pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val d = awaitFirstDown()
            fun up(x: Float) = onChange(range.start + (x / size.width).coerceIn(0f, 1f) * (range.endInclusive - range.start))
            up(d.position.x)
            drag(d.id) { up(it.position.x); it.consume() }
        }
    }) {
        val y = size.height / 2; val x = size.width * frac
        drawLine(C.Line, Offset(0f, y), Offset(size.width, y), 6f, StrokeCap.Round)
        drawLine(Brush.horizontalGradient(listOf(C.Neon, C.Pink), 0f, size.width), Offset(0f, y), Offset(x, y), 6f, StrokeCap.Round)
        drawCircle(C.Bg, 11.dp.toPx(), Offset(x, y)); drawCircle(C.Neon, 11.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.poly(c: Color, close: Boolean, vararg p: Float) {
    val path = Path()
    for (i in p.indices step 2) { val x = p[i] * size.width; val y = p[i + 1] * size.height; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
    if (close) path.close()
    drawPath(path, c, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
fun NavIcon(kind: Int, c: Color) = Canvas(Modifier.size(22.dp)) {
    when (kind) {
        0 -> { poly(c, false, .35f, .25f, .1f, .5f, .35f, .75f); poly(c, false, .65f, .25f, .9f, .5f, .65f, .75f); poly(c, false, .58f, .2f, .42f, .8f) }
        1 -> poly(c, true, .3f, .2f, .82f, .5f, .3f, .8f)
        2 -> poly(c, true, .5f, .08f, .6f, .4f, .92f, .5f, .6f, .6f, .5f, .92f, .4f, .6f, .08f, .5f, .4f, .4f)
        else -> { poly(c, false, .5f, .12f, .5f, .66f); poly(c, false, .28f, .46f, .5f, .68f, .72f, .46f); poly(c, false, .18f, .88f, .82f, .88f) }
    }
}

@Composable
fun TopBar() = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        T("CODE", C.Neon, 20, true, true); T(" > ", C.Dim, 20, true, true); T("VIDEO", C.Pink, 20, true, true)
        Spacer(Modifier.weight(1f)); T("FennXy Studios", C.Dim, 11, false, true)
    }
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(C.Neon, C.Pink, Color.Transparent))))
}

@Composable
fun BottomNav(sel: Int, onSel: (Int) -> Unit) {
    val names = listOf("Editor", "Preview", "Prompt", "Export")
    Column(Modifier.fillMaxWidth().background(C.Panel)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        Row(Modifier.fillMaxWidth()) {
            names.forEachIndexed { i, n ->
                val col = if (sel == i) C.Neon else C.Dim
                Column(Modifier.weight(1f).tap { onSel(i) }.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NavIcon(i, col); Spacer(Modifier.height(3.dp)); T(n.uppercase(), col, 10, true, true)
                }
            }
        }
    }
}

// ---------- Code editor custom: nomor baris + syntax highlight JS ----------
private val KW = Regex("\\b(function|var|let|const|return|for|if|else|while|new|true|false|null|break|continue)\\b")
fun highlight(s: String) = buildAnnotatedString {
    append(s)
    fun mark(r: Regex, c: Color) = r.findAll(s).forEach { addStyle(SpanStyle(color = c), it.range.first, it.range.last + 1) }
    mark(Regex("\\b\\d+(\\.\\d+)?\\b"), Color(0xFFFFB86C)); mark(KW, C.Pink)
    mark(Regex("(?<=ctx\\.)\\w+"), C.Neon); mark(Regex("\\bMath\\b"), Color(0xFF8BE9FD))
    mark(Regex("\"[^\"\\n]*\"|'[^'\\n]*'"), Color(0xFFF1FA8C)); mark(Regex("//.*"), C.Dim)
}
private val JsHighlight = VisualTransformation { TransformedText(highlight(it.text), OffsetMapping.Identity) }

@Composable
fun CodeEditor(code: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    var tf by remember { mutableStateOf(TextFieldValue(code)) }
    if (tf.text != code) tf = TextFieldValue(code)
    val st = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp, color = C.Txt)
    val lines = tf.text.count { it == '\n' } + 1
    Row(modifier.clip(shape).background(C.Panel).border(1.dp, C.Line, shape).verticalScroll(rememberScrollState())) {
        BasicText((1..lines).joinToString("\n"), Modifier.background(Color(0xFF080A14)).padding(horizontal = 8.dp, vertical = 10.dp),
            st.copy(color = C.Dim, textAlign = TextAlign.End))
        Box(Modifier.horizontalScroll(rememberScrollState()).padding(10.dp)) {
            BasicTextField(tf, { tf = it; onChange(it.text) }, Modifier.defaultMinSize(minWidth = 300.dp),
                textStyle = st, softWrap = false, cursorBrush = SolidColor(C.Neon), visualTransformation = JsHighlight)
        }
    }
}
