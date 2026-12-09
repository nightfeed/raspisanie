package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Свой рисунок или картинка из галереи на фоне (притемнённая, чтобы текст читался). */
@Composable
fun BgLayer(pal: Pal, ctx: Context, ver: Int) {
    val img: ImageBitmap? = remember(ver) { BgCache.get(ctx) }
    if (img != null) {
        val dim = remember(ver) { ThemeStore.json(ctx).optInt("dim", 30).coerceIn(0, 90) / 100f }
        Box(Modifier.fillMaxSize()) {
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(pal.bg.copy(alpha = dim)))
        }
    }
}

/** Анимированный фон (звёзды, снег, матрица…). Рисует ~30 кадров в секунду и только пока приложение на экране. */
@Composable
fun FxLayer(pal: Pal, kind: String, on: Boolean) {
    if (kind == "off") return
    val eng = remember(kind) { FxEngine(kind) }
    var t by remember { mutableLongStateOf(0L) }
    val lo = LocalLifecycleOwner.current
    LaunchedEffect(kind, on) {
        if (!on) return@LaunchedEffect
        lo.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            while (true) {
                val now = withFrameMillis { it }
                if (now - last >= 33) { last = now; t = now }
            }
        }
    }
    val hue = remember(pal) { val hsl = FloatArray(3); androidx.core.graphics.ColorUtils.colorToHSL(pal.pink.toArgb(), hsl); hsl[0] }
    Canvas(Modifier.fillMaxSize()) {
        if (t == 0L && !on) return@Canvas
        eng.frame(this, t / 1000f, hue)
    }
}

private class P(var x: Float, var y: Float, var a: Float = 0f, var b: Float = 0f, var c: Float = 0f, var d: Float = 0f, var e: Float = 0f, var s: String = "")

private class FxEngine(val k: String) {
    private val R = Random(7)
    private fun r(a: Float, b: Float) = a + R.nextFloat() * (b - a)
    private var ps = ArrayList<P>()
    private var w = 0f
    private var h = 0f
    private var shoot: P? = null
    private val meteors = ArrayList<P>()
    private var lastT = 0f
    private val paint = android.graphics.Paint().apply { isAntiAlias = true; textSize = 34f; typeface = android.graphics.Typeface.MONOSPACE }
    private val GL = "アイウエオカキクケコサシスセソタチツテトナニヌネノ0123456789ABCDEFЖЩЮЯ"

    private fun seed() {
        val area = w * h / 10000f / 6f // плотность как у страницы (там считалось в CSS-пикселях)
        ps = ArrayList()
        fun n(x: Float, cap: Int = 400) = min(cap, max(4, x.toInt()))
        when (k) {
            "stars" -> repeat(n(area * 3.2f)) { ps.add(P(r(0f, w), r(0f, h), r(1f, 4f), r(0f, 6.3f), r(.6f, 2.2f), if (R.nextFloat() < .25f) 1f else 0f)) }
            "meteors" -> repeat(n(area * 1.2f)) { ps.add(P(r(0f, w), r(0f, h), r(1f, 3f), r(0f, 6.3f))) }
            "net" -> repeat(n(area * 1.4f, 70)) { ps.add(P(r(0f, w), r(0f, h), r(-.9f, .9f), r(-.9f, .9f))) }
            "snow" -> repeat(n(area * 2.2f)) { ps.add(P(r(0f, w), r(0f, h), r(2.5f, 8f), r(1f, 3.4f), r(0f, 6.3f))) }
            "fireflies" -> repeat(n(area * .9f, 60)) { ps.add(P(r(0f, w), r(0f, h), r(0f, 6.3f), r(.5f, 1.4f), r(0f, 6.3f), r(4f, 8f), if (R.nextFloat() < .35f) 1f else 0f)) }
            "bubbles" -> repeat(n(area * .6f, 40)) { ps.add(P(r(0f, w), r(0f, h), r(10f, 40f), r(.8f, 2.6f), r(0f, 6.3f))) }
            "rain" -> repeat(n(area * 1.6f)) { ps.add(P(r(0f, w), r(0f, h), r(25f, 60f), r(18f, 32f))) }
            "petals" -> repeat(n(area * .7f, 45)) { ps.add(P(r(0f, w), r(0f, h), r(10f, 20f), r(1.2f, 3.2f), r(0f, 6.3f), r(-.03f, .03f), r(0f, 6.3f))) }
            "matrix" -> { val fs = 40f; val cols = (w / fs).toInt() + 1
                for (i in 0 until cols) ps.add(P(i * fs + fs / 2, r(-h, h), r(5f, 12f), r(8f, 22f), 0f, 0f, 0f, String(CharArray(24) { GL[R.nextInt(GL.length)] }))) }
            "lava" -> repeat(6) { i -> ps.add(P(r(.15f, .85f), 0f, r(0f, 6.3f), r(.05f, .11f), r(.16f, .28f), (i % 3).toFloat())) }
        }
        meteors.clear()
    }

    fun frame(ds: DrawScope, t: Float, H: Float) = with(ds) {
        if (size.width != w || size.height != h) { w = size.width; h = size.height; seed() }
        val dt = if (lastT == 0f) 1f else ((t - lastT) * 30f).coerceIn(0f, 3f)
        lastT = t
        fun A(a: Float) = Pal.hslColor(H, .9f, .65f).copy(alpha = a.coerceIn(0f, 1f))
        fun B(a: Float) = Pal.hslColor(H + 40, .9f, .6f).copy(alpha = a.coerceIn(0f, 1f))
        when (k) {
            "stars" -> {
                for (s in ps) { val al = .25f + .75f * abs(sin(t * s.c + s.b)); drawCircle(if (s.d > 0) A(al) else Color.White.copy(alpha = al), s.a, Offset(s.x, s.y)) }
                if (shoot == null && R.nextFloat() < .006f * dt) shoot = P(r(w * .2f, w), r(0f, h * .4f))
                shoot?.let { sh -> sh.a += 40f * dt; val x = sh.x - sh.a; val y = sh.y + sh.a * .45f
                    drawLine(Brush.linearGradient(listOf(Color.White.copy(alpha = .9f), Color.Transparent), Offset(x, y), Offset(x + 250, y - 110)), Offset(x, y), Offset(x + 250, y - 110), 5f)
                    if (sh.a > w) shoot = null }
            }
            "meteors" -> {
                for (s in ps) drawCircle(Color.White.copy(alpha = .3f + .5f * abs(sin(t * .8f + s.b))), s.a, Offset(s.x, s.y))
                if (meteors.size < 4 && R.nextFloat() < .03f * dt) meteors.add(P(r(w * .1f, w * 1.2f), r(-h * .1f, h * .3f), 0f, r(22f, 38f), r(160f, 320f)))
                val it = meteors.iterator()
                while (it.hasNext()) { val m = it.next(); m.a += m.b * dt; val x = m.x - m.a; val y = m.y + m.a * .6f
                    drawLine(Brush.linearGradient(listOf(A(.95f), Color.Transparent), Offset(x, y), Offset(x + m.c, y - m.c * .6f)), Offset(x, y), Offset(x + m.c, y - m.c * .6f), 5f)
                    drawCircle(Color.White, 4f, Offset(x, y))
                    if (x < -300 || y > h + 300) it.remove() }
            }
            "aurora" -> {
                val cols = listOf<(Float) -> Color>({ a -> A(a) }, { a -> B(a) }, { a -> Pal.hslColor(H + 160, .8f, .55f).copy(alpha = a) })
                val al = floatArrayOf(.35f, .3f, .22f); val ox = floatArrayOf(.3f, .7f, .5f); val sp = floatArrayOf(.21f, .17f, .13f)
                for (i in 0..2) { val x = w * (ox[i] + .28f * sin(t * sp[i] + i * 2)); val y = h * (.3f + .25f * cos(t * sp[i] * 1.3f + i)); val rr = max(w, h) * .55f
                    drawCircle(Brush.radialGradient(listOf(cols[i](al[i]), cols[i](0f)), Offset(x, y), rr), rr, Offset(x, y), blendMode = BlendMode.Plus) }
            }
            "net" -> {
                for (p in ps) { p.x += p.a * dt; p.y += p.b * dt; if (p.x < 0 || p.x > w) p.a = -p.a; if (p.y < 0 || p.y > h) p.b = -p.b }
                val md = 330f
                for (i in ps.indices) for (j in i + 1 until ps.size) { val a = ps[i]; val b = ps[j]; val dx = a.x - b.x; val dy = a.y - b.y
                    if (abs(dx) < md && abs(dy) < md) { val d = sqrt(dx * dx + dy * dy); if (d < md) drawLine(A((1 - d / md) * .5f), Offset(a.x, a.y), Offset(b.x, b.y), 2f) } }
                for (p in ps) drawCircle(A(.9f), 4f, Offset(p.x, p.y))
            }
            "snow" -> for (s in ps) { s.y += s.b * dt; s.x += sin(t + s.c) * .8f * dt; if (s.y > h + 10) { s.y = -10f; s.x = r(0f, w) }
                drawCircle(Color.White.copy(alpha = .8f), s.a, Offset(s.x, s.y)) }
            "fireflies" -> for (f in ps) { f.a += r(-.15f, .15f) * dt; f.x += cos(f.a) * f.b * dt; f.y += sin(f.a) * f.b * dt
                if (f.x < -20) f.x = w + 20; if (f.x > w + 20) f.x = -20f; if (f.y < -20) f.y = h + 20; if (f.y > h + 20) f.y = -20f
                val al = .35f + .65f * abs(sin(t * 1.3f + f.c)); val col = if (f.e > 0) Color(0xFFFFE98A) else A(1f)
                drawCircle(Brush.radialGradient(listOf(col.copy(alpha = al * .6f), Color.Transparent), Offset(f.x, f.y), f.d * 4), f.d * 4, Offset(f.x, f.y))
                drawCircle(col.copy(alpha = al), f.d * .6f, Offset(f.x, f.y)) }
            "bubbles" -> for (b in ps) { b.y -= b.b * dt; b.x += sin(t + b.c) * .6f * dt; if (b.y < -b.a * 2) { b.y = h + b.a * 2; b.x = r(0f, w) }
                drawCircle(A(.35f), b.a, Offset(b.x, b.y), style = Stroke(3f)); drawCircle(Color.White.copy(alpha = .35f), b.a * .2f, Offset(b.x - b.a * .35f, b.y - b.a * .35f)) }
            "rain" -> for (d in ps) { d.y += d.b * dt; d.x -= d.b * .15f * dt; if (d.y > h) { d.y = -d.a; d.x = r(0f, w * 1.1f) }
                drawLine(B(.45f), Offset(d.x, d.y), Offset(d.x + d.a * .15f, d.y - d.a), 2.5f) }
            "petals" -> for (p in ps) { p.y += p.b * dt; p.x += sin(t * .8f + p.e) * 1.2f * dt; p.c += p.d * dt; if (p.y > h + 20) { p.y = -20f; p.x = r(0f, w) }
                rotate(Math.toDegrees(p.c.toDouble()).toFloat(), Offset(p.x, p.y)) { drawOval(Pal.hslColor(H - 20, .8f, .78f).copy(alpha = .8f), Offset(p.x - p.a, p.y - p.a * .55f), Size(p.a * 2, p.a * 1.1f)) } }
            "waves" -> for (i in 0..2) { val path = Path(); val amp = 40f + i * 18; val base = h * (.72f + i * .08f); val sp = .6f + i * .25f
                path.moveTo(0f, h); var x = 0f
                while (x <= w + 20) { path.lineTo(x, base + sin(x / w * 2 * PI.toFloat() * (1.2f + i * .4f) + t * sp) * amp); x += 20f }
                path.lineTo(w, h); path.close(); drawPath(path, if (i % 2 == 0) A(.16f) else B(.14f)) }
            "matrix" -> { val nc = drawContext.canvas.nativeCanvas
                for (c in ps) { c.y += c.a * dt; if (c.y - c.b * 40 > h) { c.y = r(-h * .5f, 0f); c.a = r(5f, 12f) }
                    for (j in 0 until c.b.toInt()) { val y = c.y - j * 40; if (y < -40 || y > h + 40) continue
                        paint.color = (if (j == 0) Color.White.copy(alpha = .95f) else A((1f - j / c.b) * .8f)).toArgb()
                        nc.drawText(c.s[(j + (t * 6).toInt()) % c.s.length].toString(), c.x - 12, y, paint) } } }
            "lava" -> for (b in ps) { val x = w * (b.x + .08f * sin(t * .3f + b.a)); val y = h * (.5f + .42f * sin(t * b.b + b.a)); val rr = min(w, h) * b.c * 1.6f
                val col = when (b.d.toInt()) { 0 -> A(.55f); 1 -> B(.5f); else -> Pal.hslColor(H - 40, .9f, .6f).copy(alpha = .45f) }
                drawCircle(Brush.radialGradient(listOf(col, col.copy(alpha = 0f)), Offset(x, y), rr), rr, Offset(x, y)) }
            "neon" -> for (i in 0..3) { val path = Path(); val ph = t * (.4f + i * .13f) + i; var x = -20f
                path.moveTo(x, h * .5f)
                while (x <= w + 20) { path.lineTo(x, h * (.25f + i * .16f) + sin(x / w * 5f + ph) * h * .07f + cos(x / w * 2.3f - ph * .7f) * h * .04f); x += 16f }
                val col = if (i % 2 == 0) A(1f) else B(1f)
                drawPath(path, col.copy(alpha = .12f), style = Stroke(26f)); drawPath(path, col.copy(alpha = .3f), style = Stroke(10f)); drawPath(path, col.copy(alpha = .9f), style = Stroke(3f)) }
        }
    }
}

/** Картинка фона декодируется один раз, пока файл не поменялся (а не при каждом возврате в приложение). */
private object BgCache {
    private var key = ""
    private var img: ImageBitmap? = null
    fun get(ctx: Context): ImageBitmap? {
        val f = java.io.File(ctx.filesDir, "drawing.txt")
        val k = if (f.exists()) "${f.length()}:${f.lastModified()}" else ""
        if (k != key) { key = k; img = if (k.isEmpty()) null else try { decodeDataUrl(f.readText()) } catch (_: Throwable) { null } }
        return img
    }
}
