package kz.school.raspisanie8d

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.abs

/** Палитра — та же формула, что у страницы (applyTheme), из акцента и стиля в настройках. */
class Pal(
    val bg: Color, val bg2: Color, val card: Color, val card2: Color, val tonal: Color, val line: Color,
    val ink: Color, val mut: Color, val pink: Color, val pink2: Color, val mint: Color, val on: Color, val style: String,
) {
    companion object {
        fun from(c: Context): Pal {
            val p = c.getSharedPreferences(ScheduleWidget.PREFS, Context.MODE_PRIVATE)
            val acc = p.getInt("accent", 0xFFE0388F.toInt())
            val style = p.getString("style", "grad") ?: "grad"
            val hsl = FloatArray(3)
            androidx.core.graphics.ColorUtils.colorToHSL(acc, hsl)
            val h = hsl[0]; val s0 = hsl[1] * 100; val l0 = hsl[2] * 100
            val gray = s0 < 12
            val k = if (gray) 0f else 1f
            val sat = if (gray) 0f else s0.coerceIn(30f, 85f)
            fun hsl(hh: Float, s: Float, l: Float, a: Float = 1f): Color {
                val i = androidx.core.graphics.ColorUtils.HSLToColor(floatArrayOf(((hh % 360) + 360) % 360, s / 100f, l / 100f))
                return Color(i).copy(alpha = a)
            }
            val bg = if (style == "minimal") (if (gray) Color(0xFF0A0A0A) else hsl(h, 20 * k, 5f)) else hsl(h, 45 * k, 6f)
            val mintNear = abs(((h - 165 + 540) % 360) - 180) < 40
            return Pal(
                bg = bg, bg2 = hsl(h, 60 * k, 18f), card = hsl(h, 40 * k, 12f, .8f), card2 = hsl(h, 38 * k, 15f),
                tonal = hsl(h, 45 * k, 22f), line = hsl(h, 35 * k, 27f), ink = Color(0xFFF4ECF8), mut = hsl(h, 22 * k, 68f),
                pink = Color(acc), pink2 = if (gray) Color(0xFF8A8A8A) else hsl(h + 40, sat, 45f),
                mint = if (mintNear) Color.White else Color(0xFF5FE0C0), on = if (l0 > 62) Color(0xFF14121A) else Color.White,
                style = style,
            )
        }

        /** Цвета кружков оценок — как в BilimClass. */
        fun markColor(v10: Double) = when {
            v10 >= 9 -> Color(0xFF557663); v10 >= 7 -> Color(0xFF879557); v10 >= 5 -> Color(0xFF96993B); else -> Color(0xFF824240)
        }
        fun gradeColor(g: Int) = when (g) { 5 -> Color(0xFF557663); 4 -> Color(0xFF879557); 3 -> Color(0xFF96993B); 2 -> Color(0xFF824240); else -> Color(0xFF555555) }
    }
}

/** Нативная (Compose) часть приложения: «Уроки», «Оценки за четверть», «Общие оценки».
 *  Остальное пока на странице — она лежит под этим слоем и показывается, когда открыт её раздел. */
object NativeHost {
    interface Callbacks {
        fun showWeb(tab: Int)
        fun openSettings(nativeTab: Int)
        fun openBilim()
        fun syncNow()
    }

    val tab = mutableIntStateOf(0)
    val version = mutableIntStateOf(0)
    private var view: ComposeView? = null
    private var cb: Callbacks? = null

    @JvmStatic
    fun attach(act: ComponentActivity, root: FrameLayout, callbacks: Callbacks): ComposeView {
        cb = callbacks
        val v = ComposeView(act)
        v.setContent { Shell(act) }
        root.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        view = v
        return v
    }

    @JvmStatic fun show(n: Int) { tab.intValue = n; view?.visibility = View.VISIBLE }
    @JvmStatic fun hide() { view?.visibility = View.GONE }
    @JvmStatic fun isShown(): Boolean = view?.visibility == View.VISIBLE
    @JvmStatic fun currentTab(): Int = tab.intValue
    /** Данные BilimClass или тема поменялись — перерисовать. */
    @JvmStatic fun refresh() { version.intValue++ }

    internal fun goWeb(t: Int) { cb?.showWeb(t) }
    internal fun settings() { cb?.openSettings(tab.intValue) }
    internal fun bilim() { cb?.openBilim() }
    internal fun sync() { cb?.syncNow() }

    @Composable
    private fun Shell(ctx: Context) {
        val ver by version
        val t by tab
        val pal = remember(ver) { Pal.from(ctx) }
        val data = remember(ver) { NData.load(ctx) }
        Box(Modifier.fillMaxSize().background(pal.bg)) {
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(pal.bg2.copy(alpha = .55f), Color.Transparent), radius = 1400f, center = androidx.compose.ui.geometry.Offset(540f, -200f))))
            AnimatedContent(targetState = t, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "tab") { cur ->
                when (cur) {
                    1 -> GradesScreen(pal, data)
                    2 -> QuarterScreen(pal, data)
                    else -> ScheduleScreen(pal, data)
                }
            }
            NavBar(pal, t, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Заголовок раздела: дата, большое название и шестерёнка настроек. */
@Composable
fun Header(pal: Pal, title: String) {
    val c = Calendar.getInstance()
    val wd = arrayOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")[c.get(Calendar.DAY_OF_WEEK) - 1]
    val mon = MON[c.get(Calendar.MONTH)]
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text("$wd, ${c.get(Calendar.DAY_OF_MONTH)} $mon", color = pal.mut, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                title, color = when (pal.style) { "material" -> pal.pink; "minimal" -> pal.ink; else -> pal.mint },
                fontSize = 30.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(pal.card2).clickable { NativeHost.settings() },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Settings, "Настройки", tint = pal.ink, modifier = Modifier.size(22.dp)) }
    }
    Spacer(Modifier.height(16.dp))
}

val MON = arrayOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")

private data class NavItem(val t: Int, val label: String, val icon: ImageVector)

private val NAV = listOf(
    NavItem(0, "Уроки", Icons.Filled.DateRange), NavItem(1, "Оценки", Icons.Filled.Star),
    NavItem(2, "Четверть", Icons.Filled.List), NavItem(4, "Класс", Icons.Filled.Face), NavItem(6, "Профиль", Icons.Filled.Person),
)

/** Нижняя панель как у страницы: капсула с подписью у выбранного раздела. */
@Composable
fun NavBar(pal: Pal, cur: Int, modifier: Modifier) {
    Row(
        modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(pal.card2).border(1.dp, pal.line, RoundedCornerShape(22.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in NAV) {
            val on = item.t == cur
            Row(
                Modifier.weight(if (on) 1.9f else 1f).height(52.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (on) pal.pink else Color.Transparent)
                    .clickable(remember { MutableInteractionSource() }, null) {
                        if (item.t == 4 || item.t == 6) NativeHost.goWeb(item.t) else NativeHost.show(item.t)
                    },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.icon, item.label, tint = if (on) pal.on else pal.mut, modifier = Modifier.size(22.dp))
                if (on) {
                    Spacer(Modifier.width(6.dp))
                    Text(item.label, color = pal.on, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
        }
    }
}

/** Карточка в стиле страницы. */
@Composable
fun CardBox(pal: Pal, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(if (pal.style == "minimal") 6.dp else 18.dp)
    Box(
        modifier.fillMaxWidth().clip(shape).background(if (pal.style == "material") pal.card2 else pal.card)
            .then(if (pal.style == "material") Modifier else Modifier.border(1.dp, pal.line, shape)).padding(horizontal = 14.dp, vertical = 12.dp)
    ) { content() }
}

/** Главная карточка («Сейчас», итог оценок): градиент акцента. */
@Composable
fun HeroBox(pal: Pal, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(if (pal.style == "minimal") 6.dp else 24.dp)
    val m = when (pal.style) {
        "material" -> Modifier.background(pal.tonal)
        "minimal" -> Modifier.border(1.dp, pal.line, shape)
        "glass" -> Modifier.background(Brush.linearGradient(listOf(pal.pink.copy(alpha = .45f), Color(0xE61C1E2A)))).border(1.dp, Color(0x47FFFFFF), shape)
        else -> Modifier.background(Brush.linearGradient(listOf(pal.pink, pal.pink2)))
    }
    Box(Modifier.fillMaxWidth().clip(shape).then(m).padding(20.dp)) { content() }
}

/** Текст на главной карточке: на светлом акценте — тёмный. */
fun heroInk(pal: Pal): Color = if (pal.style == "grad") pal.on else pal.ink

/** Кружок оценки. */
@Composable
fun MarkChip(text: String, color: Color, wide: Boolean = false) {
    Box(
        Modifier.height(32.dp).then(if (wide) Modifier else Modifier.width(32.dp)).clip(RoundedCornerShape(9.dp)).background(color)
            .padding(horizontal = if (wide) 9.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}
