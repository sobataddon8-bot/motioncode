package studio.fennxy.codetovideo

import android.graphics.*
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import kotlin.math.abs

/** Objek "ctx" yang dilihat script JS (mirip Canvas 2D). Ruang gambar logis 1280x720. */
class Ctx {
    lateinit var canvas: Canvas
    @JvmField var fillStyle = "#000000"
    @JvmField var strokeStyle = "#000000"
    @JvmField var lineWidth = 1.0
    @JvmField var globalAlpha = 1.0
    @JvmField var font = "20px sans-serif"
    @JvmField var textAlign = "left"
    private val p = Paint()
    private var path = Path()

    private fun col(s: String): Int = try {
        val t = s.trim()
        when {
            t.startsWith("rgb") -> {
                val n = t.substringAfter("(").substringBefore(")").split(",").map { it.trim().toFloat() }
                Color.argb((n.getOrElse(3) { 1f } * 255).toInt(), n[0].toInt(), n[1].toInt(), n[2].toInt())
            }
            t.matches(Regex("#[0-9a-fA-F]{3}")) -> Color.parseColor("#" + t.drop(1).map { "$it$it" }.joinToString(""))
            else -> Color.parseColor(t)
        }
    } catch (e: Exception) { Color.MAGENTA }

    private fun use(fill: Boolean) {
        p.reset(); p.isAntiAlias = true
        p.style = if (fill) Paint.Style.FILL else Paint.Style.STROKE
        val c = col(if (fill) fillStyle else strokeStyle)
        p.color = c
        p.alpha = (Color.alpha(c) * globalAlpha).toInt().coerceIn(0, 255)
        p.strokeWidth = lineWidth.toFloat(); p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
    }

    fun fillRect(x: Double, y: Double, w: Double, h: Double) { use(true); canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p) }
    fun strokeRect(x: Double, y: Double, w: Double, h: Double) { use(false); canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p) }
    fun clearRect(x: Double, y: Double, w: Double, h: Double) { p.reset(); p.color = Color.BLACK; canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p) }
    fun beginPath() { path = Path() }
    fun closePath() = path.close()
    fun moveTo(x: Double, y: Double) = path.moveTo(x.toFloat(), y.toFloat())
    fun lineTo(x: Double, y: Double) = path.lineTo(x.toFloat(), y.toFloat())
    fun rect(x: Double, y: Double, w: Double, h: Double) = path.addRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), Path.Direction.CW)
    fun arc(x: Double, y: Double, r: Double, a0: Double, a1: Double) {
        val sweep = Math.toDegrees(a1 - a0).toFloat()
        if (abs(sweep) >= 360f) path.addCircle(x.toFloat(), y.toFloat(), r.toFloat(), Path.Direction.CW)
        else path.arcTo(RectF((x - r).toFloat(), (y - r).toFloat(), (x + r).toFloat(), (y + r).toFloat()), Math.toDegrees(a0).toFloat(), sweep)
    }
    fun fill() { use(true); canvas.drawPath(path, p) }
    fun stroke() { use(false); canvas.drawPath(path, p) }
    fun fillText(s: String, x: Double, y: Double) {
        use(true)
        p.textSize = Regex("(\\d+(?:\\.\\d+)?)px").find(font)?.groupValues?.get(1)?.toFloat() ?: 20f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, if ("bold" in font) Typeface.BOLD else Typeface.NORMAL)
        p.textAlign = when (textAlign) { "center" -> Paint.Align.CENTER; "right" -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
        canvas.drawText(s, x.toFloat(), y.toFloat(), p)
    }
    fun save() { canvas.save() }
    fun restore() { canvas.restore() }
    fun translate(x: Double, y: Double) = canvas.translate(x.toFloat(), y.toFloat())
    fun rotate(rad: Double) = canvas.rotate(Math.toDegrees(rad).toFloat())
    fun scale(x: Double, y: Double) = canvas.scale(x.toFloat(), y.toFloat())
}

/** Menjalankan script user (Rhino, mode interpreter agar jalan di Android). */
class ScriptRunner(code: String) {
    private lateinit var scope: Scriptable
    private lateinit var draw: Function
    private lateinit var jsCtx: Any
    private val ctx = Ctx()
    @Volatile var error: String? = null

    init {
        val cx = Context.enter()
        try {
            cx.optimizationLevel = -1
            scope = cx.initStandardObjects()
            cx.evaluateString(scope, code, "script.js", 1, null)
            draw = scope.get("draw", scope) as? Function
                ?: throw IllegalStateException("Fungsi draw(ctx, t, w, h) tidak ditemukan")
            jsCtx = Context.javaToJS(ctx, scope)
        } finally { Context.exit() }
    }

    fun render(c: Canvas, t: Float, outW: Int, outH: Int) {
        val cx = Context.enter()
        cx.optimizationLevel = -1
        val saved = c.save()
        try {
            c.scale(outW / 1280f, outH / 720f)
            ctx.canvas = c
            draw.call(cx, scope, scope, arrayOf(jsCtx, t.toDouble(), 1280.0, 720.0))
            error = null
        } catch (e: Exception) { error = e.message } finally { c.restoreToCount(saved); Context.exit() }
    }
}
