package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Роли (плашки у ника), аватарки и звания — общие для беседы, профиля и админки. */
object People {
    val tags = mutableStateMapOf<String, JSONObject>()
    var tagV = 0
    val avs = mutableStateMapOf<String, String>()
    fun setTags(a: JSONArray?, v: Int? = null) {
        tags.clear(); if (a != null) for (i in 0 until a.length()) a.optJSONObject(i)?.let { tags[it.optString("id")] = it }
        if (v != null) tagV = v
    }
    /** Роль: строка-id готовой роли или объект {n,e,c} своей. */
    fun tagObj(t: Any?): Triple<String, String, Color>? {
        if (t == null || t == JSONObject.NULL) return null
        if (t is String) { if (t.isEmpty()) return null; val r = tags[t] ?: return null; return Triple(r.optString("emoji"), r.optString("name"), col(r.optString("color"))) }
        if (t is JSONObject) { val n = t.optString("n"); if (n.isEmpty()) return null; return Triple(t.optString("e"), n, col(t.optString("c"))) }
        return null
    }
    fun col(s: String): Color = try { if (Regex("^#[0-9a-fA-F]{6}$").matches(s)) Color(android.graphics.Color.parseColor(s)) else Color(0xFF9B8CFF) } catch (_: Exception) { Color(0xFF9B8CFF) }
}

val ROLE_RU = mapOf("owner" to "👑 владелец", "coowner" to "💎 совладелец", "admin" to "⭐ админ", "mod" to "🛡 модер")
val RK = mapOf("owner" to 4, "coowner" to 3, "admin" to 2, "mod" to 1)
private val ACH_RU = mapOf("no3" to "🛡 Без троек", "perfect" to "💯 Отличник", "attend" to "📅 Без пропусков", "sor" to "📝 СОР на высший",
    "streak" to "🔥 Серия", "helper" to "🤝 Помощник", "voter" to "🗳 Голосует", "first" to "🥇 Первый")
private val CARD_BL = mapOf("bio" to "📝 Био", "stats" to "📊 Статистика", "ach" to "🏆 Ачивки", "info" to "📅 В классе с · 🎂 ДР")
private val PTH = listOf("snow" to "❄️ Снег", "stars" to "✨ Звёзды", "hearts" to "💖 Сердечки", "sakura" to "🌸 Сакура", "bubbles" to "🫧 Пузыри",
    "confetti" to "🎉 Конфетти", "aurora" to "🌌 Сияние", "fire" to "🔥 Огонь", "matrix" to "💻 Матрица")

@Composable
fun RoleTag(t: Any?) {
    val r = People.tagObj(t) ?: return
    Box(Modifier.padding(start = 4.dp).clip(RoundedCornerShape(7.dp)).background(r.third.copy(alpha = .22f)).border(1.dp, r.third.copy(alpha = .6f), RoundedCornerShape(7.dp))
        .padding(horizontal = 6.dp, vertical = 1.dp)) {
        Text((if (r.first.isNotEmpty()) r.first + " " else "") + r.second, color = r.third, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun RankTag(role: String) {
    val n = ROLE_RU[role] ?: return
    Box(Modifier.padding(start = 4.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x33FFD166)).padding(horizontal = 6.dp, vertical = 1.dp)) {
        Text(n, color = Color(0xFFFFD166), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Частицы темы профиля на баннере. */
@Composable
fun ThemeFx(t: String, modifier: Modifier) {
    if (PTH.none { it.first == t }) return
    val inf = rememberInfiniteTransition(label = "pt")
    val time by inf.animateFloat(0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "t")
    val parts = remember(t) {
        val r = Random(7 + t.length * 13)
        val n = mapOf("snow" to 26, "stars" to 20, "hearts" to 12, "sakura" to 12, "bubbles" to 14, "confetti" to 24, "aurora" to 3, "fire" to 14, "matrix" to 12)[t] ?: 10
        List(n) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER } }
    val conf = listOf(Color(0xFFFF4D6D), Color(0xFFFFD166), Color(0xFF06D6A0), Color(0xFF4CC9F0), Color(0xFFB388FF), Color(0xFFFF9F1C))
    Canvas(modifier) {
        val w = size.width; val h = size.height; val tt = time
        for ((i, p) in parts.withIndex()) {
            val dur = 4f + p[2] * 5f
            val ph = ((tt / dur + p[1]) % 1f)
            val x = p[0] * w
            when (t) {
                "snow" -> drawCircle(Color.White.copy(alpha = .85f), 3f + p[3] * 6f, Offset(x + sin(tt + i) * 20f, ph * (h + 20) - 10))
                "stars" -> drawCircle(Color.White.copy(alpha = abs(sin(tt * (1 + p[2]) + i))), 3f + p[3] * 5f, Offset(x, p[1] * h))
                "bubbles" -> drawCircle(Color.White.copy(alpha = .5f), 6f + p[3] * 16f, Offset(x + sin(tt + i) * 15f, h - ph * (h + 40) + 20), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
                "confetti" -> drawRect(conf[i % conf.size], Offset(x + sin(tt * 2 + i) * 25f, ph * (h + 20) - 10), androidx.compose.ui.geometry.Size(12f, 18f))
                "aurora" -> { val cx = w * (.3f + .4f * sin(tt * .2f + i * 2)); val cc = listOf(Color(0xFF2BFFB0), Color(0xFF7B5CFF), Color(0xFF3FA9FF))[i % 3]
                    drawCircle(Brush.radialGradient(listOf(cc.copy(alpha = .5f), Color.Transparent), Offset(cx, h * .5f), w * .5f), w * .5f, Offset(cx, h * .5f)) }
                else -> {
                    val ch = when (t) { "hearts" -> listOf("💖", "💗", "❤️", "💕")[i % 4]; "sakura" -> "🌸"; "fire" -> if (i % 3 == 0) "✨" else "🔥"; else -> listOf("0", "1", "ア", "イ", "ウ")[i % 5] }
                    val up = t == "hearts" || t == "fire"
                    paint.textSize = 30f + p[3] * 24f
                    paint.color = if (t == "matrix") Color(0xFF3DFF8A).toArgb() else android.graphics.Color.WHITE
                    val y = if (up) h - ph * (h + 60) + 30 else ph * (h + 60) - 30
                    drawContext.canvas.nativeCanvas.drawText(ch, x + sin(tt + i) * 20f, y, paint)
                }
            }
        }
    }
}

/** Шапка профиля: баннер с темой, аватарка, ник, @юзернейм, звание и роль. */
@Composable
fun ProfHead(pal: Pal, r: JSONObject, edit: Boolean, upWhich: String = "", upThumb: String = "", upP: Int = -1, onAct: (String) -> Unit = {}) {
    val nick = r.optString("nick")
    val h = Pal.hueOf(nick).toFloat()
    val c1 = Pal.nickCol(nick); val c2 = Pal.hslColor(h + 70, .65f, .42f)
    Box(Modifier.fillMaxWidth().height(190.dp)) {
        Box(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(c1, c2)))) {
            val ban = if (upWhich == "banner" && upThumb.isNotEmpty()) "" else r.optString("banner")
            if (upWhich == "banner" && upThumb.isNotEmpty()) DataImage(upThumb, Modifier.fillMaxSize())
            else if (ban.isNotEmpty()) NetImage(ban, Modifier.fillMaxSize())
            ThemeFx(r.optString("ptheme"), Modifier.fillMaxSize())
            if (upWhich == "banner" && upP >= 0) Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text(if (upP < 100) "$upP%" else "⏳", color = Color.White, fontWeight = FontWeight.Bold) }
            if (edit) Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(38.dp).bounceClick { onAct("banner") }.clip(CircleShape).background(Color(0x88000000)), contentAlignment = Alignment.Center) { Text("🏞", fontSize = 18.sp) }
        }
        Box(Modifier.align(Alignment.BottomStart).padding(start = 18.dp)) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(pal.bg).padding(4.dp)) {
                Avatar(nick, if (upWhich == "ava") null else r.optString("ava"), 88.dp)
                if (upWhich == "ava" && upThumb.isNotEmpty()) DataImage(upThumb, Modifier.fillMaxSize().clip(CircleShape))
                if (upWhich == "ava" && upP >= 0) Box(Modifier.fillMaxSize().clip(CircleShape).background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text(if (upP < 100) "$upP%" else "⏳", color = Color.White, fontWeight = FontWeight.Bold) }
            }
            if (edit) Box(Modifier.align(Alignment.BottomEnd).size(32.dp).bounceClick { onAct("ava") }.clip(CircleShape).background(pal.pink), contentAlignment = Alignment.Center) { Text("📷", fontSize = 15.sp) }
        }
    }
    Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
        Text(nick, color = pal.ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        val un = r.optString("uname")
        if (un.isNotEmpty()) Text("@$un", color = pal.mint, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.bounceClick { if (edit) onAct("uname") else onAct("ucopy") })
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RankTag(r.optString("role"))
            if (People.tagObj(r.opt("tag")) != null) RoleTag(r.opt("tag")) else if (r.optBoolean("self")) Text("без роли", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/** Блоки карточки в порядке, что выбрал человек: био, статистика, ачивки, «в классе с / ДР». */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardBlocks(pal: Pal, c: JSONObject) {
    val lay = c.optJSONArray("layout")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: listOf("bio", "stats", "ach", "info")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (b in lay) when (b) {
            "bio" -> if (c.optString("bio").isNotEmpty()) Text(c.optString("bio"), color = pal.ink, fontSize = 15.sp)
            "stats" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((n, l) in listOf(c.optInt("msgs") to "сообщений", c.optInt("reacts") to "реакций", c.optInt("thanks") to "спасибо", c.optInt("points") to "очков"))
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(pal.card2).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CountUp(n, pal); Text(l, color = pal.mut, fontSize = 11.sp)
                    }
            }
            "ach" -> { val a = c.optJSONArray("ach"); if (a != null && a.length() > 0) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until a.length()) Box(Modifier.clip(RoundedCornerShape(10.dp)).background(pal.tonal).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(ACH_RU[a.optString(i)] ?: a.optString(i), color = pal.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold) } } }
            "info" -> {
                val since = c.optLong("since"); val bd = c.optString("bday")
                val parts = ArrayList<String>()
                if (since > 0) { val x = java.util.Calendar.getInstance().apply { timeInMillis = since }; parts.add("📅 В классе с ${x.get(5)} ${MONS[x.get(2)]} ${x.get(1)}") }
                if (bd.length >= 5) parts.add("🎂 ${bd.substring(3).toIntOrNull() ?: ""} ${MONS[(bd.substring(0, 2).toIntOrNull() ?: 1) - 1]}")
                if (parts.isNotEmpty()) Text(parts.joinToString(" · "), color = pal.mut, fontSize = 13.sp)
            }
        }
    }
}

/** Число, которое «набегает» при появлении. */
@Composable
fun CountUp(n: Int, pal: Pal) {
    val a = remember(n) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(n) { a.animateTo(n.toFloat(), tween(900)) }
    Text("${a.value.toInt()}", color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
}

private object Prof {
    var r by mutableStateOf<JSONObject?>(null)
    var err by mutableStateOf("")
    var upWhich by mutableStateOf("")
    var upTag = ""
    var upThumb by mutableStateOf("")
    var upP by mutableIntStateOf(-1)
    var upBad = false
    var n = 0
}

suspend fun loadMe(ctx: Context) {
    val r = api(ctx, "me/card")
    if (r.optBoolean("ok")) { r.optJSONArray("roles")?.let { People.setTags(it) }; Prof.r = r; Prof.err = "" } else if (Prof.r == null) Prof.err = r.optString("error", "Нет связи")
}

/** Вкладка «Профиль». */
@Composable
fun ProfileScreen(pal: Pal, ctx: Context) {
    val scope = rememberCoroutineScope()
    val shown by NativeHost.shown
    var dlg by remember { mutableStateOf("") }
    LaunchedEffect(shown) { loadMe(ctx) }
    LaunchedEffect(Unit) {
        NativeHost.media.collect { o ->
            if (o.optString("tag") != Prof.upTag || Prof.upTag.isEmpty()) return@collect
            when (o.optString("stage")) {
                "error" -> { Prof.upWhich = ""; Prof.upTag = ""; NativeHost.toast(o.optString("error", "Не получилось")) }
                "prep" -> { if (o.optString("kind") != "photo" && o.optString("kind") != "gif") { Prof.upBad = true; NativeHost.toast("Нужна картинка или GIF, не видео") }; Prof.upThumb = o.optString("thumb"); Prof.upP = 0 }
                "up" -> Prof.upP = o.optInt("p")
                "done" -> {
                    val which = Prof.upWhich
                    if (Prof.upBad) { Prof.upWhich = ""; Prof.upTag = ""; return@collect }
                    val r = api(ctx, "me/ava", JSONObject().put("id", o.optString("id")).put("which", which))
                    Prof.upWhich = ""; Prof.upTag = ""; Prof.upP = -1; Prof.upThumb = ""
                    if (!r.optBoolean("ok")) { NativeHost.toast(r.optString("error", "Не получилось")); return@collect }
                    Prof.r?.put(which, r.optString("url")); Prof.r = Prof.r?.let { JSONObject(it.toString()) }
                    NativeHost.toast(if (which == "ava") "📷 Аватарка стоит" else "🏞 Баннер стоит"); NativeHost.haptic()
                }
            }
        }
    }
    val r = Prof.r
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Header(pal, "Профиль") }
        if (r == null) {
            item { if (Prof.err.isNotEmpty()) Msg(pal, "😕 ${Prof.err}", "Повторить") { scope.launch { loadMe(ctx) } } else Shimmer(pal, Modifier.fillMaxWidth().height(200.dp)) }
            return@LazyColumn
        }
        item {
            Box(Modifier.appear(0)) {
                ProfHead(pal, r, true, Prof.upWhich, Prof.upThumb, Prof.upP) { a -> if (a == "uname") dlg = "uname" else avaMenu(a) { dlg = it } }
            }
        }
        item {
            val B = listOf("ava" to ("📷" to "Аватарка"), "banner" to ("🏞" to "Баннер"), "theme" to ("✨" to "Тема"), "uname" to ("@" to "Юзернейм"),
                "nick" to ("✏️" to "Ник"), "bio" to ("📝" to "Био"), "role" to ("🏷" to "Роль"), "cfg" to ("⚙️" to "Карточка"))
            Column(Modifier.appear(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in B.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((k, v) in row) Column(
                        Modifier.weight(1f).bounceClick {
                            when (k) { "ava", "banner" -> avaMenu(k) { dlg = it }; "theme", "uname", "nick" -> dlg = k; else -> NativeHost.open(Ov.Card("", k)) }
                        }.clip(RoundedCornerShape(16.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(16.dp)).padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { Text(v.first, fontSize = 20.sp, color = pal.ink); Text(v.second, color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }
        item { Sec(pal, "Так тебя видят другие") }
        item {
            CardBox(pal, Modifier.appear(2)) {
                Column {
                    if (r.optString("bio").isEmpty()) Text("Тут будет твоё био — нажми «📝 Био» ✏️", color = pal.mut, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                    CardBlocks(pal, r)
                }
            }
        }
        item { Sec(pal, "В беседе") }
        item {
            Msg(pal, "👉 Свайп вправо по сообщению — ответить\n🕓 Зажми кнопку отправки — отложенное сообщение\n🤖 /help — команды бота, «кто я» — твоя карточка\n@${r.optString("uname").ifEmpty { "юзер" }} — так тебя можно упомянуть")
        }
    }
    when (dlg) {
        "theme" -> ThemePick(pal, ctx, r ?: return) { dlg = "" }
        "uname" -> TextAsk(pal, "@ Юзернейм", "@" + (r?.optString("uname") ?: ""), 21,
            "Латиница, цифры и _ — от 3 до 20 символов, начинается с буквы. Менять можно раз в 5 минут.", { dlg = "" }) { v, done ->
            scope.launch { val x = api(ctx, "me/uname", JSONObject().put("uname", v)); if (x.optBoolean("ok")) { Prof.r?.put("uname", x.optString("uname")); Prof.r = Prof.r?.let { JSONObject(it.toString()) }; NativeHost.toast("Теперь ты @" + x.optString("uname")); dlg = "" }; done(x) }
        }
        "nick" -> TextAsk(pal, "✏️ Новый ник", r?.optString("nick") ?: "", 20,
            "2–20 символов: буквы, цифры, пробел, точка, _ и -. Менять можно раз в 10 минут. Админ видит все смены ников.", { dlg = "" }) { v, done ->
            scope.launch { val x = api(ctx, "nick", JSONObject().put("nick", v)); if (x.optBoolean("ok")) { Prof.r?.put("nick", x.optString("nick")); Prof.r = Prof.r?.let { JSONObject(it.toString()) }; NativeHost.toast("Теперь ты " + x.optString("nick")); dlg = "" }; done(x) }
        }
        "del_ava", "del_banner" -> {
            val which = dlg.removePrefix("del_")
            Modal(pal, { dlg = "" }) {
                SheetTitle(pal, if (which == "ava") "📷 Аватарка" else "🏞 Баннер", if (which == "ava") "Видна всем в беседе, в участниках и в карточке." else "Широкая картинка сверху профиля. Лучше горизонтальная. Можно и GIF.")
                Spacer(Modifier.height(10.dp))
                Btn(pal, "🖼 Выбрать из галереи", Modifier.fillMaxWidth()) { dlg = ""; avaPick(which) }
                Spacer(Modifier.height(8.dp))
                Btn(pal, "🗑 Убрать", Modifier.fillMaxWidth(), kind = 2) {
                    scope.launch { val x = api(ctx, "me/ava", JSONObject().put("which", which).put("clear", true))
                        if (!x.optBoolean("ok")) NativeHost.toast(x.optString("error", "Не получилось")) else { Prof.r?.put(which, ""); Prof.r = Prof.r?.let { JSONObject(it.toString()) }; dlg = "" } }
                }
            }
        }
    }
}

private fun avaMenu(which: String, ask: (String) -> Unit) {
    val r = Prof.r ?: return
    if (r.optString(which).isNotEmpty()) ask("del_$which") else avaPick(which)
}

private fun avaPick(which: String) {
    if (Prof.upTag.isNotEmpty()) { NativeHost.toast("Подожди — ещё загружается"); return }
    val tag = (if (which == "ava") "a" else "b") + (++Prof.n)
    Prof.upTag = tag; Prof.upWhich = which; Prof.upThumb = ""; Prof.upP = -1; Prof.upBad = false
    NativeHost.pickMedia(tag)
}

@Composable
private fun ThemePick(pal: Pal, ctx: Context, r: JSONObject, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var cur by remember { mutableStateOf(r.optString("ptheme")) }
    val nick = r.optString("nick"); val h = Pal.hueOf(nick).toFloat()
    Modal(pal, onClose) {
        SheetTitle(pal, "✨ Тема профиля", "Анимация на баннере — видят все, кто открывает твой профиль.")
        for (row in (listOf("" to "🚫 Без темы") + PTH).chunked(2)) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((k, n) in row) Box(
                Modifier.weight(1f).height(70.dp).bounceClick {
                    scope.launch { val x = api(ctx, "me/ptheme", JSONObject().put("t", k)); if (!x.optBoolean("ok")) NativeHost.toast(x.optString("error", "Не получилось"))
                        else { cur = x.optString("ptheme"); Prof.r?.put("ptheme", cur); Prof.r = Prof.r?.let { JSONObject(it.toString()) }; NativeHost.haptic() } }
                }.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Pal.nickCol(nick), Pal.hslColor(h + 70, .65f, .42f))))
                    .border(if (cur == k) 3.dp else 0.dp, if (cur == k) pal.ink else Color.Transparent, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.BottomStart,
            ) { ThemeFx(k, Modifier.fillMaxSize()); Text(n, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        Btn(pal, "Готово", Modifier.fillMaxWidth(), kind = 0) { onClose() }
    }
}

/** Окно с одним полем: done(ответ сервера) — ошибка показывается под полем. */
@Composable
fun TextAsk(pal: Pal, title: String, init: String, max: Int, hint: String, onClose: () -> Unit, onOk: (String, (JSONObject) -> Unit) -> Unit) {
    var v by remember { mutableStateOf(init) }
    var e by remember { mutableStateOf("") }
    var wait by remember { mutableStateOf(false) }
    Modal(pal, onClose) {
        SheetTitle(pal, title)
        Spacer(Modifier.height(10.dp))
        Field(pal, v, { v = it }, "", max = max, caps = false)
        Text(hint, color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        if (e.isNotEmpty()) Text(e, color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(pal, "Отмена", Modifier.weight(1f)) { onClose() }
            Btn(pal, if (wait) "…" else "Готово", Modifier.weight(1f), kind = 0, enabled = !wait) { wait = true; onOk(v) { r -> wait = false; if (!r.optBoolean("ok")) e = r.optString("error", "Не получилось") } }
        }
    }
}

/** Карточка человека («кто я», нажатие на аватарку): профиль + для себя — био, роль и настройка карточки. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardSheet(pal: Pal, ctx: Context, o: Ov.Card) {
    val scope = rememberCoroutineScope()
    var r by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(o.go) }
    LaunchedEffect(Unit) {
        val x = api(ctx, "me/card" + o.q)
        if (x.optBoolean("ok")) { x.optJSONArray("roles")?.let { People.setTags(it) }; r = x } else err = x.optString("error", "Не загрузилось")
    }
    fun sync(x: JSONObject) { r = JSONObject(x.toString()); if (x.optBoolean("self")) Prof.r = JSONObject(x.toString()) }
    SheetBody {
        val c = r
        if (c == null) { if (err.isNotEmpty()) Msg(pal, "😕 $err") else Shimmer(pal, Modifier.fillMaxWidth().height(220.dp)); return@SheetBody }
        AnimatedContent(page, transitionSpec = {
            (slideInHorizontally { if (targetState.isEmpty()) -it / 3 else it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { if (targetState.isEmpty()) it / 3 else -it / 3 } + fadeOut())
        }, label = "card") { pg ->
            Column {
                when (pg) {
                    "bio" -> {
                        var bio by remember { mutableStateOf(c.optString("bio")) }
                        SheetTitle(pal, "✏️ Био")
                        Spacer(Modifier.height(8.dp))
                        Field(pal, bio, { bio = it }, "Пара слов о себе: что любишь, чем занимаешься…", single = false, max = 200, minLines = 4)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Btn(pal, "← Назад", Modifier.weight(1f)) { page = "" }
                            Btn(pal, "💾 Сохранить", Modifier.weight(1f), kind = 0) {
                                scope.launch { val x = api(ctx, "me/bio", JSONObject().put("bio", bio)); if (!x.optBoolean("ok")) NativeHost.toast(x.optString("error", "Не получилось"))
                                    else { c.put("bio", x.optString("bio")); sync(c); NativeHost.toast("✏️ Био сохранено"); page = "" } }
                            }
                        }
                    }
                    "role" -> {
                        SheetTitle(pal, "🏷 Моя роль")
                        if (c.optBoolean("tagBan")) { Msg(pal, "🚫 Админ запретил тебе ставить роли."); Btn(pal, "← Назад", Modifier.fillMaxWidth()) { page = "" } }
                        else {
                            val cur = c.opt("tag"); val curId = if (cur is String) cur else ""
                            val curObj = if (cur is JSONObject) cur else null
                            if (People.tags.isNotEmpty()) {
                                Text("Выбери из готовых:", color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for ((id, t) in People.tags) SmallBtn(pal, "${t.optString("emoji")} ${t.optString("name")}", on = id == curId) {
                                        scope.launch { val x = api(ctx, "me/tag", JSONObject().put("id", id)); if (!x.optBoolean("ok")) NativeHost.toast(x.optString("error", "Не получилось")) else { c.put("tag", x.opt("tag")); sync(c); NativeHost.toast("🏷 Роль поставлена"); page = "" } }
                                    }
                                }
                            }
                            var e by remember { mutableStateOf(curObj?.optString("e") ?: "") }
                            var n by remember { mutableStateOf(curObj?.optString("n") ?: "") }
                            var col by remember { mutableStateOf(curObj?.optString("c")?.ifEmpty { null } ?: "#9b8cff") }
                            Text(if (People.tags.isNotEmpty()) "…или придумай свою:" else "Придумай себе роль:", color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Field(pal, e, { e = it }, "😎", Modifier.width(70.dp), max = 8)
                                Field(pal, n, { n = it }, "Название роли", Modifier.weight(1f), max = 24)
                            }
                            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (cc in listOf("#ff5c8a", "#ffb340", "#3ddc84", "#6ea8ff", "#b38cff", "#00d1c1", "#9b8cff", "#ff3b30")) Box(
                                    Modifier.size(30.dp).bounceClick { col = cc }.clip(CircleShape).background(People.col(cc)).border(if (col == cc) 3.dp else 0.dp, pal.ink, CircleShape))
                            }
                            Btn(pal, "💾 Поставить свою роль", Modifier.fillMaxWidth(), kind = 0) {
                                scope.launch { val x = api(ctx, "me/tag", JSONObject().put("name", n).put("emoji", e).put("color", col)); if (!x.optBoolean("ok")) NativeHost.toast(x.optString("error", "Не получилось")) else { c.put("tag", x.opt("tag")); sync(c); NativeHost.toast("🏷 Роль поставлена"); page = "" } }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (cur != null && cur != JSONObject.NULL && cur != "") Btn(pal, "✕ Убрать роль", Modifier.weight(1f)) {
                                    scope.launch { val x = api(ctx, "me/tag", JSONObject().put("clear", true)); if (x.optBoolean("ok")) { c.put("tag", JSONObject.NULL); sync(c); NativeHost.toast("Роль убрана"); page = "" } else NativeHost.toast(x.optString("error", "Не получилось")) }
                                }
                                Btn(pal, "← Назад", Modifier.weight(1f)) { page = "" }
                            }
                        }
                    }
                    "cfg" -> {
                        val cfg = c.optJSONObject("cardCfg")
                        val order = remember { mutableStateListOf<String>().apply { addAll(cfg?.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: listOf("bio", "stats", "ach", "info")) } }
                        val hide = remember { mutableStateListOf<String>().apply { cfg?.optJSONArray("hide")?.let { a -> for (i in 0 until a.length()) add(a.optString(i)) } } }
                        SheetTitle(pal, "⚙️ Моя карточка", "👁 — показывать или прятать, ↑↓ — порядок. Спрятанное другие не видят.")
                        for ((i, b) in order.toList().withIndex()) Row(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.card).padding(8.dp).alpha(if (b in hide) .5f else 1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(CARD_BL[b] ?: b, color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            SmallBtn(pal, if (b in hide) "🙈" else "👁") { if (b in hide) hide.remove(b) else hide.add(b) }
                            Spacer(Modifier.width(4.dp))
                            SmallBtn(pal, "↑") { if (i > 0) { order.removeAt(i); order.add(i - 1, b) } }
                            Spacer(Modifier.width(4.dp))
                            SmallBtn(pal, "↓") { if (i < order.size - 1) { order.removeAt(i); order.add(i + 1, b) } }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Btn(pal, "← Назад", Modifier.weight(1f)) { page = "" }
                            Btn(pal, "💾 Сохранить", Modifier.weight(1f), kind = 0) {
                                scope.launch {
                                    val x = api(ctx, "me/cardcfg", JSONObject().put("order", JSONArray(order.toList())).put("hide", JSONArray(hide.toList())))
                                    if (!x.optBoolean("ok")) { NativeHost.toast(x.optString("error", "Не получилось")); return@launch }
                                    val cc = x.optJSONObject("cardCfg") ?: JSONObject()
                                    c.put("cardCfg", cc)
                                    val hs = cc.optJSONArray("hide")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
                                    c.put("layout", JSONArray((cc.optJSONArray("order")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()).filter { it !in hs }))
                                    sync(c); NativeHost.toast("⚙️ Карточка настроена"); page = ""
                                }
                            }
                        }
                    }
                    else -> {
                        ProfHead(pal, c, false) { a -> if (a == "ucopy") { copyText(ctx, "@" + c.optString("uname")); NativeHost.toast("@${c.optString("uname")} скопирован") } }
                        if (c.optBoolean("self") && c.optString("bio").isEmpty()) Text("Тут будет твоё био — расскажи о себе ✏️", color = pal.mut, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                        CardBlocks(pal, c)
                        if (c.optBoolean("self")) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Btn(pal, "🏷 Роль", Modifier.weight(1f)) { page = "role" }
                            Btn(pal, "✏️ Био", Modifier.weight(1f)) { page = "bio" }
                            Btn(pal, "⚙️ Карточка", Modifier.weight(1f)) { page = "cfg" }
                        }
                        Spacer(Modifier.height(10.dp))
                        Btn(pal, "Закрыть", Modifier.fillMaxWidth()) { NativeHost.close(o) }
                    }
                }
            }
        }
    }
    @Suppress("UNUSED_VARIABLE") val unused = Modifier.offset(0.dp)
}
