package studio.fennxy.codetovideo

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val SAMPLE = """function draw(ctx, t, w, h) {
  ctx.fillStyle = "#05060f"; ctx.fillRect(0, 0, w, h);
  for (var i = 0; i < 12; i++) {
    var a = t * 1.2 + i * Math.PI / 6;
    ctx.strokeStyle = "rgba(0,245,212," + (0.25 + 0.06 * i) + ")";
    ctx.lineWidth = 3; ctx.beginPath();
    ctx.arc(w / 2 + Math.cos(a) * 260, h / 2 + Math.sin(a) * 130, 40 + 20 * Math.sin(t * 2 + i), 0, Math.PI * 2);
    ctx.stroke();
  }
  ctx.fillStyle = "#ff2bd6"; ctx.font = "bold 72px sans-serif"; ctx.textAlign = "center";
  ctx.fillText("CODE TO VIDEO", w / 2, h / 2 + 24);
}"""

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    var code by rememberSaveable { mutableStateOf(SAMPLE) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar()
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) {
            when (tab) {
                0 -> Column {
                    Row(Modifier.padding(bottom = 8.dp)) { NeonButton("Reset contoh", filled = false, accent = C.Pink) { code = SAMPLE } }
                    CodeEditor(code, Modifier.weight(1f).fillMaxWidth()) { code = it }
                    Spacer(Modifier.height(8.dp))
                }
                1 -> PreviewTab(code)
                2 -> PromptTab()
                else -> ExportTab(code)
            }
        }
        BottomNav(tab) { tab = it }
    }
}

@Composable
fun PreviewTab(code: String) {
    val result = remember(code) { runCatching { ScriptRunner(code) } }
    var t by remember { mutableFloatStateOf(0f) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(result, playing) {
        val start = withFrameNanos { it } - (t * 1e9f).toLong()
        while (playing) withFrameNanos { t = ((it - start) / 1e9f) % 10f }
    }
    val runner = result.getOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(16 / 9f).clip(RoundedCornerShape(10.dp))
            .border(1.dp, C.Neon.copy(alpha = .6f), RoundedCornerShape(10.dp))) {
            drawIntoCanvas { c ->
                c.nativeCanvas.drawColor(android.graphics.Color.BLACK)
                runner?.render(c.nativeCanvas, t, size.width.toInt(), size.height.toInt())
            }
        }
        NeonBar(t / 10f)
        T("t = %.2f s  /  loop 10 s".format(t), C.Neon, 12, false, true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton(if (playing) "Pause" else "Play") { playing = !playing }
            NeonButton("Reset", filled = false, accent = C.Pink) { t = 0f }
        }
        (result.exceptionOrNull()?.message ?: runner?.error)?.let { T("ERROR: $it", C.Pink, 12, false, true) }
    }
}

@Composable
fun PromptTab() {
    var idea by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("neon cyberpunk minimalis") }
    var dur by remember { mutableStateOf("5") }
    var copied by remember { mutableStateOf(false) }
    val clip = LocalClipboardManager.current
    val prompt = "Buatkan kode JavaScript untuk animasi video. ATURAN: definisikan tepat satu fungsi draw(ctx, t, w, h). " +
        "t = waktu dalam detik, w=1280 dan h=720 (kanvas logis). ctx hanya mendukung: fillStyle, strokeStyle, lineWidth, " +
        "globalAlpha, font (contoh 'bold 48px sans-serif'), textAlign, fillRect, strokeRect, clearRect, beginPath, moveTo, " +
        "lineTo, arc, rect, closePath, fill, stroke, fillText, save, restore, translate, rotate, scale. " +
        "Warna boleh #hex atau rgba(). Dilarang pakai DOM, window, requestAnimationFrame, setTimeout. " +
        "Tema: $idea. Gaya visual: $style. Durasi: $dur detik. Balas HANYA kode, tanpa penjelasan."
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NeonField("Ide / tema animasi", idea) { idea = it; copied = false }
        NeonField("Gaya visual", style) { style = it; copied = false }
        NeonField("Durasi (detik)", dur) { dur = it.filter(Char::isDigit); copied = false }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.Panel).border(1.dp, C.Line, RoundedCornerShape(10.dp)).padding(12.dp)) {
            T(prompt, C.Dim, 12, false, true)
        }
        NeonButton(if (copied) "Tersalin" else "Salin prompt") { clip.setText(AnnotatedString(prompt)); copied = true }
    }
}

@Composable
fun ExportTab(code: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var secs by remember { mutableFloatStateOf(5f) }
    var fps by remember { mutableIntStateOf(30) }
    var sel by remember { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val ok = remember {
        Exporter.RES.map { resolution ->
            val dimensions = resolution.second
            Exporter.pickMime(dimensions.first, dimensions.second) != null
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T("RESOLUSI  (redup = tidak didukung encoder HP ini)", C.Dim, 11, true, true)
        Exporter.RES.withIndex().chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (i, r) ->
                NeonChip(r.first, sel == i, ok[i] && !busy) { sel = i }
            } }
        }
        T("FPS", C.Dim, 11, true, true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(24, 30, 60).forEach { NeonChip("$it", fps == it, !busy) { fps = it } } }
        T("DURASI  ${secs.toInt()} detik", C.Dim, 11, true, true)
        NeonSlider(secs, 1f..30f, !busy) { secs = it }
        NeonButton("Render ${Exporter.RES[sel].first}", enabled = !busy && ok[sel]) {
            busy = true; progress = 0f; status = "Merender..."
            val dimensions = Exporter.RES[sel].second
            val w = dimensions.first
            val h = dimensions.second
            scope.launch {
                val r = withContext(Dispatchers.Default) {
                    runCatching {
                        val f = File(ctx.cacheDir, "c2v_${System.currentTimeMillis()}.mp4")
                        Exporter.export(code, w, h, fps, secs.toInt(), f) { fraction ->
                            progress = fraction
                        }
                        saveVideo(ctx, f).also { outputFile -> f.delete() }
                    }
                }
                status = r.fold(
                    onSuccess = { savedPath -> "OK: tersimpan di $savedPath" },
                    onFailure = { error -> "ERROR: ${error.message}" }
                )
                busy = false
            }
        }
        if (busy) NeonBar(progress)
        T(status, if (status.startsWith("ERROR")) C.Pink else C.Neon, 12, false, true)
    }
}

fun saveVideo(ctx: Context, f: File): String {
    if (Build.VERSION.SDK_INT >= 29) {
        val v = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/CodeToVideo")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v)!!
        ctx.contentResolver.openOutputStream(uri)!!.use { o -> f.inputStream().use { it.copyTo(o) } }
        return "Movies/CodeToVideo/${f.name}"
    }
    val d = File(ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES), f.name)
    f.copyTo(d, true); return d.path
}
