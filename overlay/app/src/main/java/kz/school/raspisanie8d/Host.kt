package kz.school.raspisanie8d

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import java.util.Calendar
import kotlin.coroutines.resume
import kotlin.math.abs

/** Палитра — та же формула, что была у страницы (applyTheme), из акцента и стиля в настройках. */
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
        /** Hue из ника — тот же, что был у страницы. */
        fun hueOf(n: String?): Int { var h = 0; for (ch in n ?: "") h = (h * 31 + ch.code) % 360; return h }
        fun nickCol(n: String?): Color = hslColor(hueOf(n).toFloat(), .75f, .66f)
        fun hslColor(h: Float, s: Float, l: Float): Color =
            Color(androidx.core.graphics.ColorUtils.HSLToColor(floatArrayOf(((h % 360) + 360) % 360, s, l)))
    }
}

/** Что открыто поверх разделов. */
sealed class Ov(val sheet: Boolean) {
    object Settings : Ov(true)
    object Chat : Ov(false)
    object Ai : Ov(false)
    object Admin : Ov(false)
    object Solver : Ov(false)
    object Draw : Ov(false)
    object Update : Ov(true)
    data class Hw(val subj: String, val date: String, val given: String) : Ov(true)
    /** Карточка человека: q = "" (я), "?pid=…", "?u=…", "?msg=…"; go — сразу открыть раздел (bio/role/cfg). */
    data class Card(val q: String, val go: String = "") : Ov(true)
    data class Media(val url: String, val video: Boolean) : Ov(false)
}

/** Всё приложение — Compose. Здесь навигация, слои поверх, уведомления и связь с MainActivity. */
object NativeHost {
    var act: MainActivity? = null
    val tab = mutableIntStateOf(0)
    val version = mutableIntStateOf(0)
    val shown = mutableIntStateOf(0)
    val stack = mutableStateListOf<Ov>()
    private val closing = mutableStateListOf<Ov>()
    val toastMsg = mutableStateOf<Pair<String, Long>?>(null)
    /** Вложения из галереи и голосовые (ChatMedia) — по тегу видно, чьё: m/v/g — беседа, h — ДЗ, a/b — аватарка/баннер. */
    val media = MutableSharedFlow<JSONObject>(extraBufferCapacity = 64)
    /** События локальной модели (LocalAi). */
    val ai = MutableSharedFlow<JSONObject>(extraBufferCapacity = 512)
    val micPerm = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val bgPicked = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** Ответ регистрации (Gate.check / register). */
    val gate = mutableStateOf<JSONObject?>(null)
    /** Последнее сообщение модуля обновлений. */
    val update = mutableStateOf<JSONObject?>(null)
    val syncState = mutableStateOf("")
    /** Открыть беседу, когда приложение запустили тапом по уведомлению. */
    var launchChat = false

    fun open(o: Ov) {
        closing.remove(o)
        if (o in stack) stack.remove(o)
        stack.add(o)
    }
    fun close(o: Ov) { if (o in stack && o !in closing) closing.add(o) }
    fun isOpen(o: Ov) = o in stack && o !in closing
    fun closeTop(): Boolean { val o = stack.lastOrNull { it !in closing } ?: return false; close(o); return true }
    internal fun isClosing(o: Ov) = o in closing
    internal fun drop(o: Ov) { stack.remove(o); closing.remove(o) }

    @JvmStatic fun show(n: Int) { tab.intValue = n; shown.intValue++ }
    @JvmStatic fun currentTab(): Int = tab.intValue
    /** Данные BilimClass или тема поменялись — перерисовать. */
    @JvmStatic fun refresh() { version.intValue++ }

    fun toast(t: String) { toastMsg.value = t to System.nanoTime() }
    fun haptic() { act?.haptic() }

    internal fun settings() = open(Ov.Settings)
    internal fun closeSettings() = close(Ov.Settings)
    internal fun themeChanged() { act?.themeChanged() }
    internal fun disconnect() { act?.disconnectBilim() }
    internal fun checkUpdates() { act?.checkUpdate(true) }
    internal fun version(): String = act?.let { Updater.currentVersion(it) } ?: ""
    internal fun bilim() { act?.openBilim() }
    internal fun sync() { act?.sync(true) }
    internal fun chatNotify(on: Boolean) { act?.chatNotify(on) }
    internal fun notifSettings() { act?.openNotifSettings() }
    internal fun browser(url: String = "") { act?.openBrowser(url) }
    internal fun pickMedia(tag: String) { act?.pickMedia(tag) }
}

private val TAB_ORDER = listOf(0, 1, 2, 4, 6)

@Composable
fun AppShell(ctx: Context) {
    val ver by NativeHost.version
    val t by NativeHost.tab
    val pal = remember(ver) { Pal.from(ctx) }
    val data = remember(ver) { NData.load(ctx) }
    val fx = remember(ver) { ThemeStore.get(ctx, "fx", "stars") }
    val chatTop = NativeHost.stack.lastOrNull()
    Box(Modifier.fillMaxSize().background(pal.bg)) {
        BgLayer(pal, ctx, ver)
        // эффект фона рисуется, только когда он виден (не под беседой и не под ассистентом)
        val fxOn = chatTop == null || chatTop.sheet
        FxLayer(pal, fx, fxOn)
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets(0, 0, 0, 0)).statusBarsPadding()) {
            AnimatedContent(
                targetState = t,
                transitionSpec = {
                    val dir = if (TAB_ORDER.indexOf(targetState) > TAB_ORDER.indexOf(initialState)) 1 else -1
                    (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { dir * it / 5 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { -dir * it / 5 } + fadeOut(tween(160)))
                },
                label = "tab",
            ) { cur ->
                when (cur) {
                    1 -> GradesScreen(pal, data)
                    2 -> QuarterScreen(pal, data)
                    4 -> ClassScreen(pal, data, ctx)
                    6 -> ProfileScreen(pal, ctx)
                    else -> ScheduleScreen(pal, data)
                }
            }
        }
        NavBar(pal, t, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        for (o in NativeHost.stack.toList()) key(o) { OverlayFrame(pal, o) { OverlayContent(pal, data, ctx, o) } }
        GateLayer(pal, ctx)
        ToastHost(pal)
    }
}

@Composable
private fun OverlayContent(pal: Pal, data: NData, ctx: Context, o: Ov) {
    when (o) {
        is Ov.Settings -> SettingsSheet(pal, data, ctx)
        is Ov.Chat -> ChatScreen(pal, ctx)
        is Ov.Ai -> AiScreen(pal, data, ctx)
        is Ov.Admin -> AdminScreen(pal, ctx)
        is Ov.Solver -> SolverScreen(pal, ctx)
        is Ov.Draw -> DrawScreen(pal, ctx)
        is Ov.Update -> UpdateSheet(pal)
        is Ov.Hw -> HwSheet(pal, ctx, o)
        is Ov.Card -> CardSheet(pal, ctx, o)
        is Ov.Media -> MediaViewer(o)
    }
}

/** Слой поверх: въезжает справа (экран) или снизу (лист), уезжает обратно и только потом убирается. */
@Composable
private fun OverlayFrame(pal: Pal, o: Ov, content: @Composable () -> Unit) {
    val closing = NativeHost.isClosing(o)
    val st = remember(o) { MutableTransitionState(false) }
    st.targetState = !closing
    LaunchedEffect(st.isIdle, st.currentState, closing) { if (closing && st.isIdle && !st.currentState) NativeHost.drop(o) }
    BackHandler(enabled = !closing) { NativeHost.close(o) }
    if (o.sheet) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(st, enter = fadeIn(tween(200)), exit = fadeOut(tween(180))) {
                Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(remember { MutableInteractionSource() }, null) { NativeHost.close(o) })
            }
            AnimatedVisibility(
                st, modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(dampingRatio = .82f, stiffness = 420f)) { it } + fadeIn(tween(120)),
                exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(200)),
            ) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 700.dp).clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                        .background(pal.card2).clickable(remember { MutableInteractionSource() }, null) {}
                        .navigationBarsPadding().imePadding(),
                ) {
                    Box(Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(pal.line))
                    content()
                }
            }
        }
    } else {
        val enter: EnterTransition; val exit: ExitTransition
        if (o is Ov.Media) { enter = fadeIn(tween(180)) + scaleIn(tween(220), .92f); exit = fadeOut(tween(160)) + scaleOut(tween(160), .92f) }
        else { enter = slideInHorizontally(spring(dampingRatio = .9f, stiffness = 500f)) { it } + fadeIn(tween(150)); exit = slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it } }
        AnimatedVisibility(st, enter = enter, exit = exit) {
            Box(Modifier.fillMaxSize().background(if (o is Ov.Media) Color.Black else pal.bg).clickable(remember { MutableInteractionSource() }, null) {}) { content() }
        }
    }
}

/* ---------------- уведомление-«тост» сверху ---------------- */

@Composable
private fun ToastHost(pal: Pal) {
    val msg by NativeHost.toastMsg
    var shown by remember { mutableStateOf<String?>(null) }
    var vis by remember { mutableStateOf(false) }
    LaunchedEffect(msg) {
        val m = msg ?: return@LaunchedEffect
        shown = m.first; vis = true
        delay(2300); vis = false
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 10.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(
            vis, enter = slideInVertically(spring(dampingRatio = .6f, stiffness = 500f)) { -it * 2 } + fadeIn(),
            exit = slideOutVertically(tween(220)) { -it * 2 } + fadeOut(),
        ) {
            Box(
                Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(18.dp)).background(pal.ink)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            ) { Text(shown ?: "", color = pal.bg, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/* ---------------- общие элементы ---------------- */

/** Заголовок раздела: дата, большое название и шестерёнка настроек. */
@Composable
fun Header(pal: Pal, title: String) {
    val c = Calendar.getInstance()
    val wd = arrayOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")[c.get(Calendar.DAY_OF_WEEK) - 1]
    val mon = MON[c.get(Calendar.MONTH)]
    val rot = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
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
            Modifier.size(46.dp).bounceClick {
                scope.launch { rot.animateTo(rot.value + 120f, spring(dampingRatio = .5f, stiffness = 300f)) }
                NativeHost.settings()
            }.clip(CircleShape).background(pal.card2),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Settings, "Настройки", tint = pal.ink, modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = rot.value }) }
    }
    Spacer(Modifier.height(16.dp))
}

val MON = arrayOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
val MONS = arrayOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")

private data class NavItem(val t: Int, val label: String, val icon: ImageVector)

private val NAV = listOf(
    NavItem(0, "Уроки", Icons.Filled.DateRange), NavItem(1, "Оценки", Icons.Filled.Star),
    NavItem(2, "Четверть", Icons.AutoMirrored.Filled.List), NavItem(4, "Класс", Icons.Filled.Face), NavItem(6, "Профиль", Icons.Filled.Person),
)

/** Нижняя панель: выбранный раздел плавно раздувается в капсулу с подписью, иконка подпрыгивает. */
@Composable
fun NavBar(pal: Pal, cur: Int, modifier: Modifier) {
    Row(
        modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(pal.card2).border(1.dp, pal.line, RoundedCornerShape(24.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in NAV) {
            val on = item.t == cur
            val w by animateFloatAsState(if (on) 2f else 1f, spring(dampingRatio = .7f, stiffness = 380f), label = "w")
            val a by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "a")
            val jump = remember { androidx.compose.animation.core.Animatable(1f) }
            LaunchedEffect(on) { if (on) { jump.snapTo(.7f); jump.animateTo(1f, spring(dampingRatio = .35f, stiffness = 500f)) } }
            Row(
                Modifier.weight(w).height(52.dp).clip(RoundedCornerShape(18.dp))
                    .drawBehind { if (a > 0f) drawRoundRect(pal.pink.copy(alpha = a), cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx())) }
                    .clickable(remember { MutableInteractionSource() }, null) {
                        if (item.t != cur) { NativeHost.haptic(); NativeHost.show(item.t) }
                    },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.icon, item.label, tint = if (on) pal.on else pal.mut, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = jump.value; scaleY = jump.value })
                AnimatedVisibility(on, enter = expandHorizontally(spring(stiffness = 500f)) + fadeIn(), exit = shrinkHorizontally(tween(150)) + fadeOut(tween(100))) {
                    Row {
                        Spacer(Modifier.width(6.dp))
                        Text(item.label, color = pal.on, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
    }
}

/** Нажатие с «пружинкой»: элемент чуть сжимается под пальцем и отскакивает. */
fun Modifier.bounceClick(enabled: Boolean = true, scale: Float = .94f, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && enabled) scale else 1f, spring(dampingRatio = .45f, stiffness = 600f), label = "press")
    this.graphicsLayer { scaleX = s; scaleY = s }.clickable(src, null, enabled = enabled, onClick = onClick)
}

/** Появление элемента списка: выезжает снизу с небольшой задержкой по номеру (лесенка). */
fun Modifier.appear(index: Int = 0, key: Any? = Unit): Modifier = composed {
    val p = remember(key) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(key) { delay((index.coerceAtMost(10) * 35).toLong()); p.animateTo(1f, spring(dampingRatio = .75f, stiffness = 300f)) }
    this.graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 40f }
}

/** Карточка в стиле приложения. */
@Composable
fun CardBox(pal: Pal, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(if (pal.style == "minimal") 6.dp else 18.dp)
    Box(
        modifier.fillMaxWidth().clip(shape).background(if (pal.style == "material") pal.card2 else pal.card)
            .then(if (pal.style == "material") Modifier else Modifier.border(1.dp, pal.line, shape)).padding(horizontal = 14.dp, vertical = 12.dp)
    ) { content() }
}

/** Главная карточка: градиент акцента с медленно плывущим бликом. */
@Composable
fun HeroBox(pal: Pal, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(if (pal.style == "minimal") 6.dp else 24.dp)
    val inf = rememberInfiniteTransition(label = "hero")
    val sh by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(6000), RepeatMode.Reverse), label = "sh")
    val m = when (pal.style) {
        "material" -> Modifier.background(pal.tonal)
        "minimal" -> Modifier.border(1.dp, pal.line, shape)
        "glass" -> Modifier.background(Brush.linearGradient(listOf(pal.pink.copy(alpha = .45f), Color(0xE61C1E2A)))).border(1.dp, Color(0x47FFFFFF), shape)
        else -> Modifier.background(Brush.linearGradient(listOf(pal.pink, pal.pink2)))
    }
    Box(
        Modifier.fillMaxWidth().clip(shape).then(m).drawBehind {
            if (pal.style == "grad" || pal.style == "glass") drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = .16f), Color.Transparent), center = Offset(size.width * sh, size.height * .1f), radius = size.width * .6f),
                radius = size.width * .6f, center = Offset(size.width * sh, size.height * .1f),
            )
        }.padding(20.dp)
    ) { content() }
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

/** Кнопка: kind 0 — главная (акцент), 1 — обычная, 2 — опасная. */
@Composable
fun Btn(pal: Pal, t: String, modifier: Modifier = Modifier, kind: Int = 1, enabled: Boolean = true, onClick: () -> Unit) {
    val bg = when (kind) { 0 -> pal.pink; 2 -> Color(0x33FF3B30); else -> pal.card }
    val fg = when (kind) { 0 -> pal.on; 2 -> Color(0xFFFF8F7A); else -> pal.ink }
    Box(
        modifier.bounceClick(enabled) { onClick() }.clip(RoundedCornerShape(14.dp)).background(if (enabled) bg else bg.copy(alpha = .5f))
            .then(if (kind == 1) Modifier.border(1.dp, pal.line, RoundedCornerShape(14.dp)) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(t, color = if (enabled) fg else fg.copy(alpha = .6f), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2) }
}

@Composable
fun SmallBtn(pal: Pal, t: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.bounceClick { onClick() }.clip(RoundedCornerShape(10.dp)).background(if (on) pal.pink else pal.card2)
            .border(1.dp, if (on) pal.pink else pal.line, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(t, color = if (on) pal.on else pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
fun Sec(pal: Pal, t: String, btn: String? = null, onBtn: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t.uppercase(), color = pal.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (btn != null) SmallBtn(pal, btn, onClick = onBtn)
    }
}

@Composable
fun Msg(pal: Pal, t: String, btn: String? = null, onBtn: () -> Unit = {}) {
    CardBox(pal) {
        Column {
            Text(t, color = pal.mut, fontSize = 14.sp)
            if (btn != null) Box(Modifier.padding(top = 10.dp)) { SmallBtn(pal, btn, onClick = onBtn) }
        }
    }
}

/** Заголовок листа. */
@Composable
fun SheetTitle(pal: Pal, t: String, sub: String? = null) {
    Text(t, color = pal.ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
    if (sub != null) Text(sub, color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
}

/** Содержимое листа с прокруткой. */
@Composable
fun SheetBody(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp), content = content)
}

/** Поле ввода в стиле приложения. */
@Composable
fun Field(
    pal: Pal, value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier,
    single: Boolean = true, max: Int = 200, minLines: Int = 1, caps: Boolean = true,
) {
    BasicTextField(
        value, { if (it.length <= max) onChange(it) }, singleLine = single, minLines = minLines, maxLines = if (single) 1 else 8,
        textStyle = TextStyle(color = pal.ink, fontSize = 16.sp), cursorBrush = SolidColor(pal.pink),
        keyboardOptions = KeyboardOptions(capitalization = if (caps) KeyboardCapitalization.Sentences else KeyboardCapitalization.None),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        decorationBox = { inner ->
            Box { if (value.isEmpty()) Text(placeholder, color = pal.mut, fontSize = 16.sp); inner() }
        },
    )
}

/** Окно по центру с «пружинным» появлением. */
@Composable
fun Modal(pal: Pal, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val p = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) { p.animateTo(1f, spring(dampingRatio = .62f, stiffness = 420f)) }
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { onDismiss() }.imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(20.dp).graphicsLayer { val s = .85f + .15f * p.value; scaleX = s; scaleY = s; alpha = p.value.coerceIn(0f, 1f) }
                    .fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(24.dp)).background(pal.card2).border(1.dp, pal.line, RoundedCornerShape(24.dp))
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .verticalScroll(rememberScrollState()).padding(18.dp),
                content = content,
            )
        }
    }
}

/** Кружок-аватарка: первая буква ника на цвете ника, сверху — картинка, если есть. */
@Composable
fun Avatar(nick: String?, url: String?, size: Dp = 36.dp, online: Boolean = false) {
    Box(Modifier.size(size)) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Pal.nickCol(nick)), contentAlignment = Alignment.Center) {
            Text((nick ?: "?").trim().let { if (it.isEmpty()) "?" else String(Character.toChars(it.codePointAt(0))).uppercase() },
                color = Color(0xFF1A1020), fontSize = (size.value * .42f).sp, fontWeight = FontWeight.ExtraBold)
            if (!url.isNullOrEmpty()) AsyncImage(url, null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
        }
        if (online) Box(Modifier.align(Alignment.BottomEnd).size(size / 3.6f).clip(CircleShape).background(Color(0xFF3DDC84)).border(2.dp, Color(0xFF111111), CircleShape))
    }
}

/** Картинка из сети (фото, GIF, стикеры). */
@Composable
fun NetImage(url: String, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop) {
    AsyncImage(url, null, modifier, contentScale = scale)
}

/** Превью data:image/…;base64 (миниатюра выбранного фото). */
@Composable
fun DataImage(data: String, modifier: Modifier = Modifier) {
    val bm: ImageBitmap? = remember(data) { decodeDataUrl(data) }
    if (bm != null) Image(bm, null, modifier, contentScale = ContentScale.Crop)
}

fun decodeDataUrl(data: String): ImageBitmap? = try {
    val b = android.util.Base64.decode(data.substringAfter(","), android.util.Base64.DEFAULT)
    android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
} catch (_: Throwable) { null }

/** Переливающаяся «сфера» ассистента. */
@Composable
fun Orb(size: Dp, spin: Boolean = true) {
    val inf = rememberInfiniteTransition(label = "orb")
    val r by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(if (spin) 2600 else 9000, easing = androidx.compose.animation.core.LinearEasing)), label = "r")
    val pulse by inf.animateFloat(.92f, 1.06f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "p")
    Box(
        Modifier.size(size).graphicsLayer { rotationZ = r; scaleX = pulse; scaleY = pulse }.clip(CircleShape)
            .background(Brush.sweepGradient(listOf(Color(0xFFFF4FA3), Color(0xFF8B5CF6), Color(0xFF38BDF8), Color(0xFF5FE0C0), Color(0xFFFF4FA3))))
    ) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.White.copy(alpha = .55f), Color.Transparent), center = Offset(size.value * .9f, size.value * .7f), radius = size.value * 1.2f)))
    }
}

/** Мерцающая полоска «загрузки». */
@Composable
fun Shimmer(pal: Pal, modifier: Modifier) {
    val inf = rememberInfiniteTransition(label = "sh")
    val x by inf.animateFloat(-1f, 2f, infiniteRepeatable(tween(1200)), label = "x")
    Box(modifier.clip(RoundedCornerShape(12.dp)).drawBehind {
        drawRect(pal.card)
        drawRect(Brush.linearGradient(listOf(Color.Transparent, pal.line.copy(alpha = .6f), Color.Transparent), start = Offset(size.width * x - 200f, 0f), end = Offset(size.width * x, size.height)))
    })
}

/** Бокс, растягивающийся на весь экран, с «шапкой» и кнопкой «назад». */
@Composable
fun TopBar(pal: Pal, title: String, sub: String? = null, onBack: () -> Unit, right: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).bounceClick { onBack() }.clip(CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pal.ink)
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, color = pal.mut, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        right()
    }
}

/* ---------------- сервер «Класса» ---------------- */

/** Запрос к серверу класса от имени этого телефона (HWID наружу не попадает). */
suspend fun api(ctx: Context, path: String, body: JSONObject? = null): JSONObject = suspendCancellableCoroutine { c ->
    Gate.club(ctx, path, body?.toString()) { r -> if (c.isActive) c.resume(r) }
}

/** Значение для адреса запроса — только те символы, что пропускает сервер. */
fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("*", "%2A")

fun hm(t: Long): String { val c = Calendar.getInstance().apply { timeInMillis = t }; return "%d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)) }

fun dayStart0(): Long = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
fun daysTo(t: Long): Int {
    val d = Calendar.getInstance().apply { timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
    return Math.round((d.timeInMillis - dayStart0()) / 864e5).toInt()
}
fun dayLbl(t: Long): String {
    val n = daysTo(t); val c = Calendar.getInstance().apply { timeInMillis = t }
    return if (n == 0) "Сегодня" else if (n == -1) "Вчера" else "${c.get(Calendar.DAY_OF_MONTH)} ${MONS[c.get(Calendar.MONTH)]}"
}
fun lastSeen(t: Long): String {
    if (t <= 0) return "давно не заходил(а)"
    val m = (System.currentTimeMillis() - t) / 60000.0
    if (m < 5) return "был(а) только что"
    if (m < 60) return "был(а) ${Math.round(m)} мин назад"
    val n = daysTo(t); val c = Calendar.getInstance().apply { timeInMillis = t }
    return "был(а) " + if (n == 0) "сегодня в ${hm(t)}" else if (n == -1) "вчера в ${hm(t)}" else "${c.get(Calendar.DAY_OF_MONTH)} ${MONS[c.get(Calendar.MONTH)]}"
}
fun mmss(ms: Long): String { val s = maxOf(0L, Math.round(ms / 1000.0)); return "${s / 60}:%02d".format(s % 60) }

fun copyText(ctx: Context, t: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("text", t))
}

@Suppress("unused")
private fun BoxScope.unused() = Unit
