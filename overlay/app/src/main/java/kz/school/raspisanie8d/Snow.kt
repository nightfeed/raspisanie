package kz.school.raspisanie8d

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Зима: снегопад поверх всего экрана и сугробы, которые постепенно нарастают на карточках, кнопках и заголовках. */
object Snow {
    /** Включено ли (настройка «Зима»). */
    val on = mutableStateOf(true)
    /** Насколько нарос снег на текущем экране: 0 — чисто, 1 — полные шапки. */
    val grow = mutableFloatStateOf(0f)
    /** Ошибка в отрисовке — выключаем эффект, но не роняем приложение. */
    @Volatile var dead = false
}

/** Снег копится заново на каждом экране: за ~22 секунды с момента открытия вкладки. */
@Composable
fun SnowGrow(key: Any) {
    val on by Snow.on
    LaunchedEffect(key, on) {
        Snow.grow.floatValue = 0f
        if (!on) return@LaunchedEffect
        var last = 0f
        animate(0f, 1f, animationSpec = tween(22000, easing = LinearOutSlowInEasing)) { v, _ ->
            // обновляем шагами по 1% — шапки перерисовываются ~100 раз, а не каждый кадр
            if (v - last >= .01f || v >= 1f) { last = v; Snow.grow.floatValue = v }
        }
    }
}

private class Flake(var x: Float, var y: Float, val r: Float, val v: Float, val ph: Float, val sw: Float, val a: Float)

/** Падающий снег. Обычный Canvas без обработки касаний — нажатия и скролл проходят насквозь. */
@Composable
fun SnowFall() {
    val on by Snow.on
    if (!on || Snow.dead) return
    var t by remember { mutableLongStateOf(0L) }
    val flakes = remember { ArrayList<Flake>() }
    val lo = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        lo.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            val step = if (Perf.lite) 33L else 15L
            while (true) {
                val now = withFrameMillis { it }
                if (now - last >= step) { last = now; t = now }
            }
        }
    }
    val st = remember { FloatArray(3) } // ширина, высота, прошлое время
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        if (Snow.dead) return@Canvas
        try { fall(this, flakes, st, t) } catch (e: Throwable) { Snow.dead = true }
    }
}

private fun fall(ds: DrawScope, fl: ArrayList<Flake>, st: FloatArray, t: Long) = with(ds) {
    val w = size.width; val h = size.height
    if (w <= 0f || h <= 0f) return
    val d = density
    if (w != st[0] || h != st[1] || fl.isEmpty()) {
        st[0] = w; st[1] = h; fl.clear()
        val R = Random(11)
        val n = if (Perf.lite) 32 else 64
        repeat(n) {
            val r = (1.2f + R.nextFloat() * R.nextFloat() * 3.3f) * d
            fl.add(Flake(R.nextFloat() * w, R.nextFloat() * h, r, (14f + r / d * 9f + R.nextFloat() * 10f) * d, R.nextFloat() * 6.28f, (.4f + R.nextFloat()) , .45f + R.nextFloat() * .5f))
        }
    }
    val now = t / 1000f
    val dt = if (st[2] == 0f) 0f else (now - st[2]).coerceIn(0f, .1f)
    st[2] = now
    for (f in fl) {
        f.y += f.v * dt
        f.x += sin(now * f.sw + f.ph) * 9f * d * dt + 4f * d * dt
        if (f.y > h + f.r * 2) { f.y = -f.r * 2; f.x = (f.x * 7.31f + f.ph * 97f) % w }
        if (f.x > w + f.r) f.x -= w + f.r * 2
        val c = Offset(f.x, f.y)
        // крупные снежинки чуть размыты по краю — объёмнее
        if (f.r > 2.6f * d) drawCircle(Color.White.copy(alpha = f.a * .25f), f.r * 1.7f, c)
        drawCircle(Color.White.copy(alpha = f.a), f.r, c)
    }
}

/* ---------------- сугробы ---------------- */

/** Готовая шапка: форма, полоса для внутренней тени и искорки. */
private class Cap(val body: Path, val top: Float, val bot: Float, val sparks: FloatArray)

private fun smooth(p: Path, xs: FloatArray, ys: FloatArray, rev: Boolean) {
    val n = xs.size
    fun X(i: Int) = if (rev) xs[n - 1 - i] else xs[i]
    fun Y(i: Int) = if (rev) ys[n - 1 - i] else ys[i]
    for (i in 1 until n - 1) p.quadraticTo(X(i), Y(i), (X(i) + X(i + 1)) / 2, (Y(i) + Y(i + 1)) / 2)
    p.lineTo(X(n - 1), Y(n - 1))
}

/** Шапка снега над отрезком [x0, x1] на высоте y: бугристый верх до [dep] над краем и свес с «сосульками» вниз. */
private fun capPath(p: Path, x0: Float, x1: Float, y: Float, dep: Float, tap: Float, dp: Float, R: Random, drips: Boolean) {
    val len = x1 - x0
    if (len < 4 * dp) return
    val n = max(5, (len / (12 * dp)).toInt() + 1)
    val f1 = (1.5f + R.nextFloat() * 2f) * 2 * PI.toFloat() / len; val p1 = R.nextFloat() * 6.28f
    val f2 = (4f + R.nextFloat() * 4f) * 2 * PI.toFloat() / len; val p2 = R.nextFloat() * 6.28f
    val xs = FloatArray(n + 1); val top = FloatArray(n + 1); val bot = FloatArray(n + 1)
    val dx = (R.nextFloat() * len); val dw = (5 + R.nextFloat() * 5) * dp
    val dx2 = (R.nextFloat() * len); val dw2 = (4 + R.nextFloat() * 4) * dp
    for (i in 0..n) {
        val x = x0 + len * i / n
        val e = min(x - x0, x1 - x).coerceAtLeast(0f) / max(tap, 1f)
        val k = if (e >= 1f) 1f else e * e * (3 - 2 * e) // плавно сходит на нет к краям
        val nz = .62f + .26f * sin(x * f1 + p1) + .12f * sin(x * f2 + p2) + (R.nextFloat() - .5f) * .1f
        xs[i] = x
        top[i] = y - dep * nz * k
        var hang = (1.2f + 1.8f * (.5f + .5f * sin(x * f2 * .7f + p1))) * dp
        if (drips) {
            val a = (x - x0 - dx) / dw; val b = (x - x0 - dx2) / dw2
            hang += 4.5f * dp * kotlin.math.exp(-a * a * 2) + 3f * dp * kotlin.math.exp(-b * b * 2)
        }
        bot[i] = y + hang * k
    }
    p.moveTo(xs[0], y)
    smooth(p, xs, top, false)
    smooth(p, xs, bot, true)
    p.close()
}

private fun sparks(R: Random, x0: Float, x1: Float, y: Float, dep: Float, n: Int): FloatArray {
    val s = FloatArray(n * 2)
    for (i in 0 until n) { s[i * 2] = x0 + (x1 - x0) * (.1f + .8f * R.nextFloat()); s[i * 2 + 1] = y - dep * (.15f + .35f * R.nextFloat()) }
    return s
}

private val SNOW_TOP = Color(0xFFFFFFFF)
private val SNOW_BOT = Color(0xFFE3ECF6)
private val SNOW_SHADE = Color(0xFF9DB4CF)
private val SNOW_DROP = Color(0x2E000000)
private val SNOW_SPARK = Color(0xFFB9D7FF)

/** Нарисовать шапку, выросшую на [g] (0..1): тень на элементе, объёмная заливка, внутренняя тень снизу, искорки. */
private fun DrawScope.drawCap(c: Cap, g: Float) {
    if (g <= 0f) return
    val dp = density
    val alpha = min(1f, g * 2.5f)
    scale(1f, .25f + .75f * g, pivot = Offset(0f, 0f)) {
        translate(0f, 1.3f * dp) { drawPath(c.body, SNOW_DROP, alpha = alpha) }
        clipPath(c.body) {
            drawPath(c.body, SNOW_SHADE, alpha = alpha)
            translate(0f, -2.2f * dp) {
                drawPath(c.body, Brush.verticalGradient(listOf(SNOW_TOP, SNOW_BOT), startY = c.top, endY = c.bot), alpha = alpha)
            }
        }
        if (g > .6f) {
            val sa = (g - .6f) / .4f
            var i = 0
            while (i < c.sparks.size) { drawCircle(SNOW_SPARK, .9f * dp, Offset(c.sparks[i], c.sparks[i + 1]), alpha = .85f * sa); i += 2 }
        }
    }
}

/** Сколько снега на конкретном элементе: у каждого своя небольшая задержка — не все шапки растут одновременно. */
private fun localGrow(seed: Int): Float {
    val off = ((seed ushr 3) and 255) / 255f * .18f
    return ((Snow.grow.floatValue - off) / (1f - off)).coerceIn(0f, 1f)
}

/**
 * Снежная шапка по верхнему краю элемента. Ставить ДО .clip(...) — тогда шапка выступает над краем.
 * Ничего не меряет и не ловит касания: вёрстка и нажатия не меняются.
 * [corner] — скругление углов элемента (снег сходит на нет к углам), [depth] — высота шапки.
 */
fun Modifier.snowCap(corner: Dp = 16.dp, depth: Dp = 8.dp, drips: Boolean = true): Modifier = composed {
    val seed = remember { Random.nextInt() }
    drawWithCache {
        val dp = density
        val w = size.width
        val R = Random(seed)
        val cr = corner.toPx(); val dep = depth.toPx() * (.85f + R.nextFloat() * .3f)
        val p = Path()
        val x0 = cr * .3f; val x1 = w - cr * .3f
        capPath(p, x0, x1, 0f, dep, cr * .9f + 8 * dp, dp, R, drips && w > 120 * dp)
        val cap = Cap(p, -dep, 8 * dp, sparks(R, x0, x1, 0f, dep, max(2, (w / (60 * dp)).toInt())))
        onDrawWithContent {
            drawContent()
            if (!Snow.on.value || Snow.dead || w <= 0f) return@onDrawWithContent
            val g = localGrow(seed)
            if (g > 0f) try { drawCap(cap, g) } catch (e: Throwable) { Snow.dead = true }
        }
    }
}

private const val TALL = "бdfhklt"

/**
 * Снег прямо на верхушках букв заголовка. [layout] — результат onTextLayout этого же Text.
 * Заглавные и цифры — шапка на высоте заглавных, строчные — на высоте строчных.
 */
fun Modifier.snowText(layout: State<TextLayoutResult?>): Modifier = composed {
    val seed = remember { Random.nextInt() }
    drawWithCache {
        val tl = layout.value
        val dp = density
        val p = Path()
        var sp = FloatArray(0)
        var top = 0f; var bot = 0f
        if (tl != null) {
            val R = Random(seed)
            val fs = tl.layoutInput.style.fontSize.let { if (it.isSp) it.toPx() else 30 * dp }
            val txt = tl.layoutInput.text.text
            val dep = fs * .14f
            val spl = ArrayList<Float>()
            top = Float.MAX_VALUE; bot = 0f
            for (i in txt.indices) {
                val ch = txt[i]
                if (!ch.isLetterOrDigit()) continue
                val line = tl.getLineForOffset(i)
                if (line >= tl.lineCount) continue
                val b = tl.getBoundingBox(i)
                val base = tl.getLineBaseline(line)
                val tall = ch.isUpperCase() || ch.isDigit() || TALL.indexOf(ch) >= 0
                val y = base - fs * (if (tall) .70f else .52f)
                val ins = b.width * .06f
                capPath(p, b.left + ins, b.right - ins, y, dep, b.width * .28f, dp, R, false)
                if (R.nextFloat() < .5f) { spl.add(b.left + b.width * (.3f + .4f * R.nextFloat())); spl.add(y - dep * .3f) }
                top = min(top, y - dep); bot = max(bot, y + 4 * dp)
            }
            sp = spl.toFloatArray()
            if (top == Float.MAX_VALUE) top = 0f
        }
        val cap = Cap(p, top, bot, sp)
        onDrawWithContent {
            drawContent()
            if (tl == null || !Snow.on.value || Snow.dead) return@onDrawWithContent
            val g = localGrow(seed)
            if (g > 0f) try { drawCapAt(cap, g) } catch (e: Throwable) { Snow.dead = true }
        }
    }
}

/** Для букв шапки на разной высоте — растим каждую от её собственного низа, без общего сжатия. */
private fun DrawScope.drawCapAt(c: Cap, g: Float) {
    val dp = density
    val alpha = min(1f, g * 2.5f)
    translate(0f, 1.1f * dp) { drawPath(c.body, SNOW_DROP, alpha = alpha) }
    clipPath(c.body) {
        drawPath(c.body, SNOW_SHADE, alpha = alpha)
        // пока снега мало, белая часть сидит ниже — шапка «наползает» сверху по мере роста
        translate(0f, -1.8f * dp + (1f - g) * 3f * dp) {
            drawPath(c.body, Brush.verticalGradient(listOf(SNOW_TOP, SNOW_BOT), startY = c.top, endY = c.bot), alpha = alpha)
        }
    }
    if (g > .6f) {
        var i = 0
        while (i < c.sparks.size) { drawCircle(SNOW_SPARK, .8f * dp, Offset(c.sparks[i], c.sparks[i + 1]), alpha = .8f * (g - .6f) / .4f); i += 2 }
    }
}
