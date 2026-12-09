package kz.school.raspisanie8d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val DCOLS = listOf("#ffffff", "#111111", "#ff3b30", "#ff9500", "#ffcc00", "#34c759", "#00c7be", "#32ade6", "#007aff", "#5856d6", "#af52de", "#ff2d55", "#a2845e", "#8e8e93")
private val DTOOLS = listOf("brush" to "🖌 Кисть", "neon" to "✨ Неон", "spray" to "💨 Спрей", "eraser" to "🧽 Ластик", "fill" to "🪣 Залить")
private val DSHAPES = listOf("circle" to "●", "oval" to "⬮", "square" to "■", "rect" to "▬", "tri" to "▲", "rhomb" to "◆", "star" to "★", "heart" to "♥", "hex" to "⬢", "line" to "╱", "arrow" to "➜")

/** Рисовалка фона: кисти, неон, спрей, ластик, заливка, фигуры, радуга, «шаг назад». */
@Composable
fun DrawScreen(pal: Pal, ctx: Context) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var tool by remember { mutableStateOf("brush") }
    var pick by remember { mutableStateOf("#ff2d55") }
    var rain by remember { mutableStateOf(false) }
    var sz by remember { mutableFloatStateOf(14f) }
    var fillSh by remember { mutableStateOf(false) }
    var shapeA by remember { mutableStateOf<Offset?>(null) }
    var shapeB by remember { mutableStateOf<Offset?>(null) }
    val undo = remember { ArrayList<Bitmap>() }
    var hue by remember { mutableFloatStateOf(0f) }
    val base = pal.bg.toArgb()
    val k = .75f // рисуем в 3/4 разрешения экрана — легче для памяти
    fun col(): Int { if (!rain) return android.graphics.Color.parseColor(pick); hue = (hue + 3) % 360; return Pal.hslColor(hue, .95f, .58f).toArgb() }
    fun snap() { bmp?.let { undo.add(it.copy(Bitmap.Config.ARGB_8888, true)); if (undo.size > 10) undo.removeAt(0).recycle() } }
    fun canvas() = android.graphics.Canvas(bmp!!)
    fun paint(w: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = w * k
        color = if (tool == "eraser") base else col()
        if (tool == "neon") maskFilter = BlurMaskFilter(w * k * .9f, BlurMaskFilter.Blur.NORMAL)
    }
    fun seg(a: Offset, b: Offset) {
        val c = canvas(); val ax = a.x * k; val ay = a.y * k; val bx = b.x * k; val by = b.y * k
        when (tool) {
            "spray" -> { val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col() }; val r = sz * k * 1.6f
                repeat((sz * 1.5f).toInt().coerceIn(8, 60)) { val ang = Random.nextFloat() * 6.283f; val d = Random.nextFloat() * r; c.drawCircle(bx + cos(ang) * d, by + sin(ang) * d, 1.4f * k + 1, p) } }
            "neon" -> { c.drawLine(ax, ay, bx, by, paint(sz * 1.6f)); c.drawLine(ax, ay, bx, by, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = sz * k * .35f; color = android.graphics.Color.WHITE }) }
            else -> c.drawLine(ax, ay, bx, by, paint(sz))
        }
        tick++
    }
    fun shapePath(a: Offset, b: Offset, kind: String): Path {
        val x0 = min(a.x, b.x) * k; val y0 = min(a.y, b.y) * k; val x1 = max(a.x, b.x) * k; val y1 = max(a.y, b.y) * k
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2; val w = x1 - x0; val h = y1 - y0; val r = max(w, h) / 2
        val p = Path()
        when (kind) {
            "circle" -> p.addCircle(a.x * k, a.y * k, hypot(b.x - a.x, b.y - a.y) * k, Path.Direction.CW)
            "oval" -> p.addOval(RectF(x0, y0, x1, y1), Path.Direction.CW)
            "square" -> { val s = max(w, h); p.addRect(x0, y0, x0 + s, y0 + s, Path.Direction.CW) }
            "rect" -> p.addRect(x0, y0, x1, y1, Path.Direction.CW)
            "tri" -> { p.moveTo(cx, y0); p.lineTo(x1, y1); p.lineTo(x0, y1); p.close() }
            "rhomb" -> { p.moveTo(cx, y0); p.lineTo(x1, cy); p.lineTo(cx, y1); p.lineTo(x0, cy); p.close() }
            "star" -> { for (i in 0 until 10) { val rr = if (i % 2 == 0) r else r * .45f; val an = -Math.PI / 2 + i * Math.PI / 5
                val x = cx + (rr * cos(an)).toFloat(); val y = cy + (rr * sin(an)).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close() }
            "heart" -> { p.moveTo(cx, y0 + h * .3f); p.cubicTo(cx, y0, x0, y0, x0, y0 + h * .3f); p.cubicTo(x0, y0 + h * .6f, cx, y0 + h * .8f, cx, y1)
                p.cubicTo(cx, y0 + h * .8f, x1, y0 + h * .6f, x1, y0 + h * .3f); p.cubicTo(x1, y0, cx, y0, cx, y0 + h * .3f); p.close() }
            "hex" -> { for (i in 0 until 6) { val an = Math.PI / 6 + i * Math.PI / 3; val x = cx + (r * cos(an)).toFloat(); val y = cy + (r * sin(an)).toFloat(); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }; p.close() }
            "line" -> { p.moveTo(a.x * k, a.y * k); p.lineTo(b.x * k, b.y * k) }
            "arrow" -> { val ax = a.x * k; val ay = a.y * k; val bx = b.x * k; val by = b.y * k; val an = atan2(by - ay, bx - ax); val hl = max(18f, sz * k * 2.2f)
                p.moveTo(ax, ay); p.lineTo(bx, by); p.moveTo(bx, by); p.lineTo(bx - hl * cos(an - .5f), by - hl * sin(an - .5f)); p.moveTo(bx, by); p.lineTo(bx - hl * cos(an + .5f), by - hl * sin(an + .5f)) }
        }
        return p
    }
    fun flood(x0: Int, y0: Int) {
        val b = bmp ?: return; val w = b.width; val h = b.height
        if (x0 !in 0 until w || y0 !in 0 until h) return
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val target = px[y0 * w + x0]; val rep = col() or (0xFF shl 24)
        if (target == rep) return
        fun near(c: Int): Boolean { val dr = ((c shr 16) and 255) - ((target shr 16) and 255); val dg = ((c shr 8) and 255) - ((target shr 8) and 255); val db = (c and 255) - (target and 255); return dr * dr + dg * dg + db * db < 2400 }
        val st = ArrayDeque<Int>(); st.add(y0 * w + x0)
        while (st.isNotEmpty()) {
            val i = st.removeLast(); var x = i % w; val y = i / w
            while (x > 0 && near(px[y * w + x - 1])) x--
            var up = false; var dn = false
            while (x < w && near(px[y * w + x])) {
                px[y * w + x] = rep
                if (y > 0) { val n = near(px[(y - 1) * w + x]); if (n && !up) { st.add((y - 1) * w + x); up = true } else if (!n) up = false }
                if (y < h - 1) { val n = near(px[(y + 1) * w + x]); if (n && !dn) { st.add((y + 1) * w + x); dn = true } else if (!n) dn = false }
                x++
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h); tick++
    }
    fun start() {
        if (bmp != null || size == IntSize.Zero) return
        val b = Bitmap.createBitmap((size.width * k).toInt().coerceAtLeast(1), (size.height * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b); c.drawColor(base)
        NativeHost.act?.getDrawing()?.takeIf { it.isNotEmpty() }?.let { d ->
            try { val bytes = android.util.Base64.decode(d.substringAfter(","), android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { im ->
                    val s = max(b.width / im.width.toFloat(), b.height / im.height.toFloat()); val w = im.width * s; val h = im.height * s
                    c.drawBitmap(im, null, RectF((b.width - w) / 2, (b.height - h) / 2, (b.width + w) / 2, (b.height + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG)) } } catch (_: Throwable) {}
        }
        bmp = b
    }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Box(Modifier.fillMaxSize().onSizeChanged { size = it; start() }
            .pointerInput(tool, pick, rain, sz, fillSh) {
                detectTapGestures { o -> if (bmp == null) return@detectTapGestures; snap()
                    if (tool == "fill") flood((o.x * k).toInt(), (o.y * k).toInt()) else if (!tool.startsWith("sh:")) seg(o, o) }
            }
            .pointerInput(tool, pick, rain, sz, fillSh) {
                var last = Offset.Zero
                detectDragGestures(
                    onDragStart = { o -> if (bmp == null) return@detectDragGestures; snap(); last = o; if (tool.startsWith("sh:")) { shapeA = o; shapeB = o } },
                    onDragEnd = {
                        val a = shapeA; val b = shapeB
                        if (tool.startsWith("sh:") && a != null && b != null && bmp != null) {
                            val kind = tool.removePrefix("sh:")
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col(); strokeWidth = sz * k; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                                style = if (fillSh && kind != "line" && kind != "arrow") Paint.Style.FILL else Paint.Style.STROKE }
                            canvas().drawPath(shapePath(a, b, kind), p); tick++
                        }
                        shapeA = null; shapeB = null
                    },
                ) { ch, _ -> if (bmp == null) return@detectDragGestures; val p = ch.position
                    if (tool.startsWith("sh:")) shapeB = p else if (tool != "fill") { seg(last, p); last = p } }
            }) {
            val b = bmp
            if (b != null) Canvas(Modifier.fillMaxSize()) {
                @Suppress("UNUSED_EXPRESSION") tick
                drawImage(b.asImageBitmap(), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
                val a = shapeA; val e = shapeB
                if (a != null && e != null) drawRect(Color.White.copy(alpha = .5f), Offset(min(a.x, e.x), min(a.y, e.y)), androidx.compose.ui.geometry.Size(kotlin.math.abs(e.x - a.x), kotlin.math.abs(e.y - a.y)), style = Stroke(3f))
            }
        }
        // верхняя панель
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Bar(pal, "Отмена") { NativeHost.close(Ov.Draw) }
            Bar(pal, "↶") { if (undo.isNotEmpty()) { val u = undo.removeAt(undo.size - 1); bmp = u; tick++ } }
            Bar(pal, "Очистить") { snap(); bmp?.let { android.graphics.Canvas(it).drawColor(base) }; tick++ }
            Spacer(Modifier.weight(1f))
            Bar(pal, "Готово", true) {
                val b = bmp ?: return@Bar
                val bo = java.io.ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 86, bo)
                NativeHost.act?.saveDrawing("data:image/jpeg;base64," + android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP))
                if (!ThemeStore.json(ctx).has("dim")) ThemeStore.set(ctx, "dim", "30", num = true)
                NativeHost.toast("🎨 Фон сохранён"); NativeHost.refresh(); NativeHost.close(Ov.Draw)
            }
        }
        // нижняя панель
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(pal.card2.copy(alpha = .94f)).navigationBarsPadding().padding(10.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((t, n) in DTOOLS) SmallBtn(pal, n, on = tool == t) { tool = t }
            }
            Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallBtn(pal, if (fillSh) "◼ Залитые" else "◻ Контур") { fillSh = !fillSh }
                for ((s, i) in DSHAPES) SmallBtn(pal, i, on = tool == "sh:$s") { tool = "sh:$s" }
            }
            Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(32.dp).bounceClick(scale = .85f) { rain = true }.clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                    .border(if (rain) 3.dp else 0.dp, pal.ink, CircleShape))
                for (c in DCOLS) Box(Modifier.size(32.dp).bounceClick(scale = .85f) { pick = c; rain = false }.clip(CircleShape).background(Color(android.graphics.Color.parseColor(c)))
                    .border(if (!rain && pick == c) 3.dp else 1.dp, if (!rain && pick == c) pal.pink else pal.line, CircleShape))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Размер ${sz.toInt()}", color = pal.ink, fontSize = 13.sp, modifier = Modifier.width(90.dp))
                Slider(sz, { sz = it }, valueRange = 2f..80f, modifier = Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = pal.pink, activeTrackColor = pal.pink, inactiveTrackColor = pal.line))
            }
        }
    }
}

@Composable
private fun Bar(pal: Pal, t: String, main: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.bounceClick { onClick() }.clip(RoundedCornerShape(14.dp)).background(if (main) pal.pink else pal.card2.copy(alpha = .92f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(t, color = if (main) pal.on else pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
