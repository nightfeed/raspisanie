package kz.school.raspisanie8d

import android.content.Context
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.BreakIterator
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/* ---------------- данные беседы ---------------- */

private val REACTS = listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "👎", "🤡")
private val STK = "1f602 1f923 1f60d 1f970 1f618 1f60e 1f914 1f928 1f644 1f62d 1f621 1f92f 1f631 1f973 1f634 1f92e 1f975 1f976 1f480 1f921 1f47b 1f47d 1f916 1f4a9 1f648 1f60f 1f62c 1f97a 1f971 1f92b 1f911 1f920 1f607 1f608 1f44d 1f44e 1f44f 1f64f 1f4aa 1f44b 1f91d 1f525 1f496 1f494 1f4af 2728 1f389 1f381 1f382 1f4a5 1f440 1f9e0 1f436 1f431 1f98a 1f43c 1f984 1f422 1f419 1f355 1f354 1f3c6 1f680 1f308".split(" ")
private fun stkUrl(s: String) = "https://fonts.gstatic.com/s/e/notoemoji/latest/$s/512.webp"
private fun giphy(g: String, big: Boolean = false) = "https://media.giphy.com/media/$g/${if (big) "giphy" else "200w"}.webp"
private val CMDS = listOf(Triple("help", "все команды", 0), Triple("list", "участники беседы", 0), Triple("staff", "владелец, админы, модеры", 0), Triple("user", "@юзер — карточка", 0),
    Triple("me", "моя карточка", 0), Triple("roll", "случайное число", 0), Triple("coin", "орёл или решка", 0), Triple("mute", "@юзер 30m причина", 1), Triple("unmute", "@юзер", 1),
    Triple("del", "ответом — удалить сообщение", 1), Triple("ban", "@юзер причина", 2), Triple("unban", "@юзер", 2), Triple("pin", "ответом — закрепить", 2), Triple("unpin", "снять закреп", 2))
private val EMO = linkedMapOf(
    "Смайлы" to "😀😃😄😁😆😅🤣😂🙂🙃😉😊😇🥰😍🤩😘😗😚😙😋😛😜🤪😝🤑🤗🤭🤫🤔🤐🤨😐😑😶😏😒🙄😬😮‍💨🤥😌😔😪🤤😴😷🤒🤕🤢🤮🤧🥵🥶🥴😵🤯🤠🥳🥸😎🤓🧐😕😟🙁😮😯😲😳🥺😦😧😨😰😥😢😭😱😖😣😞😓😩😫🥱😤😡😠🤬😈👿💀☠️💩🤡👹👺👻👽👾🤖😺😸😹😻😼😽🙀😿😾",
    "Жесты" to "👋🤚🖐️✋🖖👌🤌🤏✌️🤞🤟🤘🤙👈👉👆🖕👇☝️👍👎✊👊🤛🤜👏🙌👐🤲🤝🙏✍️💅🤳💪🦾🦵🦶👂🦻👃🧠🫀🫁🦷🦴👀👁️👅👄💋🫶🫡🫠🫣🫢",
    "Символы" to "❤️🧡💛💚💙💜🖤🤍🤎💔❣️💕💞💓💗💖💘💝💟☮️✝️☯️🕉️☸️✡️🔯☦️⛎♈♉♊♋♌♍♎♏♐♑♒♓🆔⚛️💯💢💥💫💦💨🕳️💬🗨️🗯️💭💤",
    "Природа" to "🐶🐱🐭🐹🐰🦊🐻🐼🐨🐯🦁🐮🐷🐸🐵🙈🙉🙊🐒🐔🐧🐦🐤🦆🦅🦉🦇🐺🐗🐴🦄🐝🐛🦋🐌🐞🐜🦟🦗🕷️🦂🐢🐍🦎🦖🦕🐙🦑🦐🦞🦀🐡🐠🐟🐬🐳🐋🦈🐊🐅🐆🦓🦍🦧🐘🦛🦏🐪🐫🦒🦘🌵🎄🌲🌳🌴🌱🌿☘️🍀🍁🍂🍃🌺🌸🌼🌻🌞🌝🌚🌈☀️⛅☁️🌧️⛈️🌩️❄️☃️⛄🔥💧🌊",
    "Еда" to "🍏🍎🍐🍊🍋🍌🍉🍇🍓🫐🍈🍒🍑🥭🍍🥥🥝🍅🍆🥑🥦🥬🥒🌶️🫑🌽🥕🧄🧅🥔🍠🥐🥯🍞🥖🥨🧀🥚🍳🧈🥞🧇🥓🥩🍗🍖🌭🍔🍟🍕🫓🥪🥙🧆🌮🌯🥗🥘🍝🍜🍲🍛🍣🍱🥟🍤🍙🍚🍘🍥🥠🍢🍡🍧🍨🍦🥧🧁🍰🎂🍮🍭🍬🍫🍿🍩🍪🌰🥜🍯🥛🍼☕🍵🧃🥤🧋🧊",
    "Спорт и хобби" to "⚽🏀🏈⚾🥎🎾🏐🏉🥏🎱🪀🏓🏸🏒🏑🥍🏏🪃🥅⛳🪁🏹🎣🤿🥊🥋🎽🛹🛼🛷⛸️🥌🎿⛷️🏂🪂🏋️🤼🤸⛹️🤺🤾🏌️🏇🧘🏄🏊🤽🚣🧗🚵🚴🏆🥇🥈🥉🏅🎖️🎗️🎫🎟️🎪🤹🎭🩰🎨🎬🎤🎧🎼🎹🥁🎷🎺🎸🎻🎲♟️🎯🎳🎮🎰🧩",
    "Вещи" to "⌚📱💻⌨️🖥️🖨️🖱️💾💿📷📸📹🎥📞☎️📺📻🎙️⏰⌛⏳📡🔋🔌💡🔦🕯️💸💵💰💳💎⚖️🧰🔧🔨⚒️🛠️⛏️🔩⚙️🧱🧲💣🧨🔪🛡️🔮📿🧿💈⚗️🔭🔬🩹🩺💊💉🧬🦠🧪🌡️🧹🧺🧻🚽🚿🛁🧼🪥🧽🧴🔑🗝️🚪🪑🛋️🛏️🧸🖼️🛍️🛒🎁🎈🎀🪄🎊🎉📚📖📝✏️🖊️🖌️🖍️📐📏📌📍✂️🗑️🔒🔓",
    "Места" to "🚗🚕🚙🚌🚎🏎️🚓🚑🚒🚐🛻🚚🚛🚜🛴🚲🛵🏍️🚨🚔🚍🚘🚖🚡🚠🚟🚃🚋🚞🚝🚄🚅🚈🚂🚆🚇🚊🚉✈️🛫🛬💺🛰️🚀🛸🚁⛵🚤🛳️⛴️🚢⚓⛽🚧🚦🗺️🗿🗽🗼🏰🏯🏟️🎡🎢🎠⛲🏖️🏝️🏜️🌋⛰️🏔️🗻🏕️⛺🏠🏡🏢🏬🏥🏦🏨🏫🏛️⛪🕌🌃🏙️🌄🌅🌆🌇🌉🎆🎇🌠🌌",
    "Флаги" to "🇰🇿🇷🇺🇺🇿🇰🇬🇹🇯🇹🇲🇺🇦🇧🇾🇹🇷🇺🇸🇬🇧🇩🇪🇫🇷🇮🇹🇪🇸🇯🇵🇰🇷🇨🇳🇮🇳🇧🇷🇦🇷🇨🇦🇦🇺🏳️🏴🏁🚩🏳️‍🌈🏴‍☠️",
)
private val WALLS = listOf("off" to "Без обоев", "stars" to "Звёзды", "fireflies" to "Светлячки", "meteors" to "Метеоры", "aurora" to "Сияние", "lava" to "Лава-лампа",
    "bubbles" to "Пузыри", "rain" to "Дождь", "snow" to "Снег", "petals" to "Лепестки", "waves" to "Волны", "matrix" to "Матрица", "net" to "Созвездие", "neon" to "Неон")

fun graphemes(s: String): List<String> {
    val it = BreakIterator.getCharacterInstance(); it.setText(s)
    val out = ArrayList<String>(); var a = it.first(); var b = it.next()
    while (b != BreakIterator.DONE) { val g = s.substring(a, b); if (g.isNotBlank()) out.add(g); a = b; b = it.next() }
    return out
}
private fun isPicto(g: String): Boolean { val c = g.codePointAt(0); return c >= 0x1F000 || c in 0x2190..0x2BFF || c in 0x2300..0x23FF || c == 0x00A9 || c == 0x00AE || c in 0x3030..0x303D }
private fun emoCode(g: String): String = g.codePoints().toArray().joinToString("_") { Integer.toHexString(it) }

/** Сообщение ещё отправляется (текст, вложение, голосовое, стикер). */
private class Pend(val id: String, val text: String, val reply: JSONObject?, media: JSONObject?) {
    var media by mutableStateOf(media)
    var p by mutableIntStateOf(0)
    var wait by mutableStateOf(false)
    var sent by mutableLongStateOf(0L)
    val at = System.currentTimeMillis()
}

private object CH {
    val msgs = mutableStateListOf<JSONObject>()
    val pend = mutableStateListOf<Pend>()
    var last = 0L
    var first = 0L
    var more by mutableStateOf(true)
    var old = false
    var busy = false
    var admin by mutableStateOf(false)
    var mod by mutableStateOf(false)
    var canPin by mutableStateOf(false)
    var mute by mutableLongStateOf(0L)
    var rd by mutableLongStateOf(0L)
    var pin by mutableStateOf<JSONObject?>(null)
    var rs = 0L
    var typing by mutableStateOf<List<String>>(emptyList())
    var status by mutableStateOf("")
    var sched by mutableIntStateOf(0)
    var act = 0L
    var pn = 0
    var loaded by mutableStateOf(false)
}

private suspend fun chatPoll(ctx: Context) {
    if (CH.busy) return
    CH.busy = true
    val r = api(ctx, if (CH.last > 0) "chat?after=${CH.last}&rs=${CH.rs}&rv=${People.tagV}" else "chat")
    CH.busy = false
    if (!r.optBoolean("ok")) { CH.status = "📴 " + r.optString("error", "нет связи"); return }
    val ty = r.optJSONArray("typing")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
    CH.typing = ty; if (ty.isNotEmpty()) CH.act = System.currentTimeMillis()
    merge(r, if (CH.last == 0L) "init" else "new")
    CH.loaded = true
    ChatJob.seen(ctx, CH.last)
}

private fun merge(r: JSONObject, mode: String) {
    r.optJSONObject("av")?.let { o -> for (k in o.keys()) People.avs[k] = o.optString(k) }
    if (r.has("sched")) CH.sched = r.optInt("sched")
    CH.admin = r.optBoolean("admin"); CH.mod = r.optBoolean("mod")
    if (r.has("canPin")) CH.canPin = r.optBoolean("canPin")
    CH.mute = r.optLong("mute")
    if (r.has("rd")) CH.rd = maxOf(CH.rd, r.optLong("rd"))
    if (r.has("pin")) CH.pin = r.optJSONObject("pin")
    if (r.has("rs")) CH.rs = r.optLong("rs")
    r.optJSONArray("roles")?.let { People.setTags(it, if (r.has("rv")) r.optInt("rv") else null) }
    val got = r.optJSONArray("msgs") ?: JSONArray()
    val list = (0 until got.length()).mapNotNull { got.optJSONObject(it) }
    when (mode) {
        "old" -> { CH.msgs.addAll(0, list.filter { m -> CH.msgs.none { it.optLong("id") == m.optLong("id") } }); if (list.size < 60) CH.more = false }
        "init" -> { CH.msgs.clear(); CH.msgs.addAll(list); CH.more = list.size >= 60 }
        else -> { val have = CH.msgs.map { it.optLong("id") }.toHashSet(); val add = list.filter { it.optLong("id") !in have }; if (add.isNotEmpty()) CH.act = System.currentTimeMillis(); CH.msgs.addAll(add) }
    }
    r.optJSONArray("gone")?.let { g -> val s = (0 until g.length()).map { g.optLong(it) }.toHashSet(); CH.msgs.removeAll { it.optLong("id") in s } }
    if (CH.msgs.size > 300) { val cut = CH.msgs.size - 250; repeat(cut) { CH.msgs.removeAt(0) }; CH.more = true }
    if (CH.msgs.isNotEmpty()) { CH.last = maxOf(CH.last, CH.msgs.last().optLong("id")); CH.first = CH.msgs.first().optLong("id") }
    r.optJSONObject("rx")?.let { rx -> for (k in rx.keys()) { val i = CH.msgs.indexOfFirst { it.optLong("id").toString() == k }; if (i >= 0) { val m = JSONObject(CH.msgs[i].toString()).put("rx", rx.optJSONArray(k)); CH.msgs[i] = m } } }
    CH.pend.removeAll { p -> p.sent > 0 && CH.msgs.any { it.optLong("id") == p.sent } }
}

/** Плеер голосовых — один на всю беседу. */
private object Voice {
    var url by mutableStateOf("")
    var playing by mutableStateOf(false)
    var pos by mutableFloatStateOf(0f)
    var cur by mutableLongStateOf(0L)
    private var mp: MediaPlayer? = null
    fun toggle(u: String) {
        if (u == url && mp != null) { val p = mp!!; if (p.isPlaying) { p.pause(); playing = false } else { p.start(); playing = true }; return }
        stop(); url = u
        try {
            mp = MediaPlayer().apply {
                setDataSource(u); setOnPreparedListener { start(); playing = true }
                setOnCompletionListener { stop() }; setOnErrorListener { _, _, _ -> NativeHost.toast("Голосовое не загрузилось"); stop(); true }
                prepareAsync()
            }
        } catch (_: Exception) { NativeHost.toast("Не получилось включить"); stop() }
    }
    fun tick() { val p = mp ?: return; try { if (p.isPlaying && p.duration > 0) { pos = p.currentPosition.toFloat() / p.duration; cur = p.currentPosition.toLong() } } catch (_: Exception) {} }
    fun stop() { try { mp?.release() } catch (_: Exception) {}; mp = null; playing = false; pos = 0f; cur = 0; url = "" }
}

/* ---------------- экран беседы ---------------- */

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(pal: Pal, ctx: Context) {
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var input by remember { mutableStateOf(TextFieldValue("")) }
    var reply by remember { mutableStateOf<JSONObject?>(null) }
    var panel by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf<JSONObject?>(null) }
    var modal by remember { mutableStateOf("") }
    var modalArg by remember { mutableStateOf<JSONObject?>(null) }
    var userAct by remember { mutableStateOf<JSONObject?>(null) }
    var rec by remember { mutableStateOf(false) }
    var recCancel by remember { mutableStateOf(false) }
    var recT0 by remember { mutableLongStateOf(0L) }
    var recLv by remember { mutableFloatStateOf(0f) }
    var backP by remember { mutableFloatStateOf(0f) }
    var typAt by remember { mutableLongStateOf(0L) }
    var hints by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val prefs = remember { ctx.getSharedPreferences("chat_ui", Context.MODE_PRIVATE) }
    var wall by remember { mutableStateOf(prefs.getString("wall", "off") ?: "off") }
    val muted = CH.mute > System.currentTimeMillis()

    LaunchedEffect(Unit) {
        if (!ChatJob.enabled(ctx) && !ChatJob.prefs(ctx).getBoolean("asked", false)) NativeHost.chatNotify(true)
        CH.act = System.currentTimeMillis()
        while (true) {
            chatPoll(ctx)
            val idle = System.currentTimeMillis() - CH.act
            delay(if (idle < 30_000) 2500 else if (idle < 120_000) 5000 else 9000)
        }
    }
    LaunchedEffect(Unit) { while (true) { delay(200); Voice.tick() } }
    DisposableEffect(Unit) { onDispose { Voice.stop(); ChatMedia.voiceCancel(); ChatJob.seen(ctx, CH.last) } }
    // вложения из галереи и голосовые
    LaunchedEffect(Unit) {
        NativeHost.media.collect { o ->
            val tag = o.optString("tag")
            val p = CH.pend.firstOrNull { it.id == tag } ?: return@collect
            when (o.optString("stage")) {
                "error" -> { CH.pend.remove(p); NativeHost.toast(o.optString("error", "Не получилось")) }
                "prep" -> { p.wait = false; p.media = JSONObject().put("k", o.optString("kind")).put("thumb", o.optString("thumb")).put("w", o.optInt("w")).put("h", o.optInt("h")).put("d", o.optInt("dur")); CH.act = System.currentTimeMillis() }
                "up" -> p.p = o.optInt("p")
                "done" -> {
                    p.p = 100
                    val r = api(ctx, "chat/send", JSONObject().put("media", JSONObject().put("id", o.optString("id"))).put("text", p.text).put("reply", p.reply?.optLong("id") ?: 0))
                    if (!r.optBoolean("ok")) { CH.pend.remove(p); NativeHost.toast(r.optString("error", "Не отправилось")) } else { p.sent = r.optLong("id"); CH.busy = false; chatPoll(ctx) }
                }
            }
        }
    }
    // новые сообщения — плавно вниз, если ты внизу
    val count = CH.msgs.size + CH.pend.size
    LaunchedEffect(count) { if (list.firstVisibleItemIndex <= 2) list.animateScrollToItem(0) }
    // докрутил вверх — грузим старые
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.collect { idx ->
            if (idx >= CH.msgs.size + CH.pend.size - 3 && CH.more && !CH.old && CH.first > 0 && CH.msgs.size >= 60) {
                CH.old = true; val r = api(ctx, "chat?before=${CH.first}"); CH.old = false
                if (r.optBoolean("ok") && (r.optJSONArray("msgs")?.length() ?: 0) == 0) CH.more = false
                merge(r, "old")
            }
        }
    }
    // подсказки: команды бота и @упоминания
    LaunchedEffect(input.text) {
        val v = input.text
        val sl = Regex("^/(\\w*)$").find(v); val at = Regex("(^|\\s)@([a-z0-9_]*)$", RegexOption.IGNORE_CASE).find(v)
        val rk = if (CH.admin) 2 else if (CH.mod) 1 else 0
        hints = when {
            sl != null -> CMDS.filter { it.third <= rk && it.first.startsWith(sl.groupValues[1].lowercase()) }.map { "/${it.first} " to it.second }
            at != null -> { val q = at.groupValues[2].lowercase(); Members.get(ctx).filter { it.optString("uname").isNotEmpty() && !it.optBoolean("me") && (it.optString("uname").startsWith(q) || it.optString("nick").lowercase().startsWith(q)) }.take(6).map { "@" + it.optString("uname") to it.optString("nick") } }
            else -> emptyList()
        }
        if (v.isNotBlank() && System.currentTimeMillis() - typAt > 4000 && !muted) { typAt = System.currentTimeMillis(); api(ctx, "chat/typing", JSONObject()) }
    }

    suspend fun sendText(at: Long = 0) {
        val text = input.text.trim(); if (text.isEmpty()) return
        val rep = reply
        if (at > 0) {
            val r = api(ctx, "chat/send", JSONObject().put("text", text).put("reply", rep?.optLong("id") ?: 0).put("at", at))
            if (!r.optBoolean("ok")) { NativeHost.toast(r.optString("error", "Не получилось")); return }
            input = TextFieldValue(""); reply = null; CH.sched++
            val due = r.optLong("due").takeIf { it > 0 } ?: at
            NativeHost.toast("🕓 Отправится ${if (daysTo(due) == 0) "сегодня" else if (daysTo(due) == 1) "завтра" else dayLbl(due)} в ${hm(due)}"); return
        }
        val p = Pend("t" + (++CH.pn), text, rep?.let { JSONObject().put("id", it.optLong("id")).put("nick", it.optString("nick")).put("text", it.optString("text").take(90)) }, null)
        CH.pend.add(p); input = TextFieldValue(""); reply = null; NativeHost.haptic(); CH.act = System.currentTimeMillis(); typAt = 0
        val r = api(ctx, "chat/send", JSONObject().put("text", text).put("reply", rep?.optLong("id") ?: 0))
        if (!r.optBoolean("ok")) {
            CH.pend.remove(p); NativeHost.toast(r.optString("error", "Не отправилось"))
            if (r.has("muted")) CH.mute = r.optLong("muted")
            if (input.text.isEmpty()) input = TextFieldValue(text, TextRange(text.length)); return
        }
        p.sent = r.optLong("id"); CH.busy = false; chatPoll(ctx)
    }
    fun sendMedia(md: JSONObject, body: JSONObject) {
        val rep = reply
        val p = Pend("g" + (++CH.pn), "", rep?.let { JSONObject().put("id", it.optLong("id")).put("nick", it.optString("nick")).put("text", it.optString("text").take(90)) }, md)
        CH.pend.add(p); reply = null; NativeHost.haptic(); CH.act = System.currentTimeMillis()
        scope.launch {
            val r = api(ctx, "chat/send", body.put("reply", rep?.optLong("id") ?: 0))
            if (!r.optBoolean("ok")) { CH.pend.remove(p); NativeHost.toast(r.optString("error", "Не отправилось")); return@launch }
            p.sent = r.optLong("id"); CH.busy = false; chatPoll(ctx)
        }
    }

    // «назад»: сначала панели и меню, потом беседа уезжает за пальцем
    PredictiveBackHandler(enabled = !NativeHost.isClosing(Ov.Chat)) { flow ->
        try { flow.collect { backP = it.progress }; NativeHost.close(Ov.Chat) } catch (e: CancellationException) { backP = 0f; throw e }
    }
    BackHandler(panel.isNotEmpty() || reply != null || menu != null) { if (menu != null) menu = null else if (panel.isNotEmpty()) panel = "" else reply = null }

    val bp by animateFloatAsState(backP, spring(stiffness = 800f), label = "bp")
    val w = LocalConfiguration.current.screenWidthDp
    Box(Modifier.fillMaxSize().graphicsLayer { translationX = bp * w * density * .9f; shadowElevation = if (bp > 0) 30f else 0f }.background(pal.bg)) {
        if (wall != "off") FxLayer(pal, wall, true)
        Column(Modifier.fillMaxSize().imePadding()) {
            // шапка
            Row(Modifier.fillMaxWidth().background(pal.card2.copy(alpha = .92f)).statusBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).bounceClick { NativeHost.close(Ov.Chat) }, contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pal.ink) }
                Box(Modifier.size(40.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(pal.pink, pal.pink2))), contentAlignment = Alignment.Center) { Text("8Д", color = pal.on, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                Column(Modifier.weight(1f).padding(start = 10.dp).bounceClick(scale = .98f) { modal = "members" }) {
                    Text("Беседа 8 «Д»", color = pal.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    val ty = CH.typing
                    AnimatedContent(if (ty.isNotEmpty()) "t" else CH.status.ifEmpty { "s" }, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "st") { k ->
                        if (k == "t") TypingLine(pal, ty) else Text(if (k == "s") "весь класс · нажми — участники" else k, color = pal.mut, fontSize = 12.sp, maxLines = 1)
                    }
                }
                Box(Modifier.size(44.dp).bounceClick { modal = "wall" }, contentAlignment = Alignment.Center) { Text("🎨", fontSize = 20.sp) }
            }
            // закреп
            AnimatedVisibility(CH.pin?.optString("text")?.isNotEmpty() == true, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val pin = CH.pin ?: JSONObject()
                Row(Modifier.fillMaxWidth().background(pal.card).bounceClick(scale = .99f) {
                    val id = pin.optLong("msg"); val i = CH.msgs.indexOfFirst { it.optLong("id") == id }
                    if (i >= 0) scope.launch { list.animateScrollToItem(CH.pend.size + (CH.msgs.size - 1 - i)) }
                }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📌", fontSize = 16.sp); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pin.optString("text"), color = pal.ink, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val by = pin.optString("by"); val from = pin.optString("from")
                        if (by.isNotEmpty()) Text(if (from.isNotEmpty() && from != by) "$from · закрепил(а) $by" else "закрепил(а) $by", color = pal.mut, fontSize = 11.sp)
                    }
                    if (CH.canPin) Box(Modifier.size(32.dp).bounceClick { scope.launch { val r = api(ctx, "chat/pin", JSONObject().put("unpin", true)); if (r.optBoolean("ok")) { CH.pin = null; NativeHost.toast("Откреплено") } else NativeHost.toast(r.optString("error", "Не получилось")) } }, contentAlignment = Alignment.Center) { Text("✕", color = pal.mut) }
                }
            }
            AnimatedVisibility(CH.sched > 0, enter = expandVertically(), exit = shrinkVertically()) {
                Text("🕓 ${plural(CH.sched, "отложенное", "отложенных", "отложенных")} — нажми, чтобы посмотреть", color = pal.mint, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().background(pal.card).bounceClick(scale = .99f) { modal = "sched" }.padding(horizontal = 14.dp, vertical = 8.dp))
            }
            // лента (снизу вверх)
            Box(Modifier.weight(1f)) {
                LazyColumn(Modifier.fillMaxSize(), state = list, reverseLayout = true, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) {
                    for (p in CH.pend.reversed()) item(key = "p" + p.id) { Box(Modifier.animateItem()) { PendBubble(pal, p) } }
                    val ms = CH.msgs
                    for (i in ms.indices.reversed()) {
                        val m = ms[i]; val prev = ms.getOrNull(i - 1)
                        item(key = m.optLong("id")) {
                            Column(Modifier.animateItem()) {
                                if (prev == null || dayLbl(prev.optLong("at")) != dayLbl(m.optLong("at"))) DaySep(pal, dayLbl(m.optLong("at")))
                                val grp = prev != null && prev.optString("nick") == m.optString("nick") && prev.optBoolean("mine") == m.optBoolean("mine") &&
                                    m.optLong("at") - prev.optLong("at") < 300_000 && dayLbl(prev.optLong("at")) == dayLbl(m.optLong("at"))
                                Bubble(pal, ctx, m, grp, CH.rd,
                                    onTap = { menu = m },
                                    onReply = { reply = m },
                                    onReact = { e -> scope.launch { react(ctx, m, e) } },
                                    onReacts = { modalArg = m; modal = "reacts" },
                                    onWho = { q -> NativeHost.open(Ov.Card(q)) },
                                    onJump = { id -> val k = CH.msgs.indexOfFirst { it.optLong("id") == id }; if (k >= 0) scope.launch { list.animateScrollToItem(CH.pend.size + (CH.msgs.size - 1 - k)) } })
                            }
                        }
                    }
                    if (CH.msgs.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(top = 160.dp), contentAlignment = Alignment.Center) {
                        Text(if (!CH.loaded) "Загружаю беседу…" else "Тут пока тихо. Напиши первым 👋", color = pal.mut, fontSize = 15.sp) } }
                    else if (CH.more && CH.msgs.size >= 60) item { DaySep(pal, "↑ листай выше — старые") }
                }
                // кнопка «вниз»
                val far by remember { derivedStateOf { list.firstVisibleItemIndex > 4 } }
                androidx.compose.animation.AnimatedVisibility(far, Modifier.align(Alignment.BottomEnd).padding(14.dp), enter = scaleIn(spring(dampingRatio = .5f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                    Box(Modifier.size(46.dp).bounceClick { scope.launch { list.animateScrollToItem(0) } }.clip(CircleShape).background(pal.card2).border(1.dp, pal.line, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.KeyboardArrowDown, "Вниз", tint = pal.ink)
                    }
                }
            }
            // ответ на сообщение
            AnimatedVisibility(reply != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val r = reply
                Row(Modifier.fillMaxWidth().background(pal.card2).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(34.dp).background(pal.pink))
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("↩ " + if (r?.optBoolean("mine") == true) "Себе" else r?.optString("nick") ?: "", color = Pal.nickCol(r?.optString("nick")), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text((r?.optString("text") ?: "").ifEmpty { "Вложение" }.take(90), color = pal.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.size(32.dp).bounceClick { reply = null }, contentAlignment = Alignment.Center) { Text("✕", color = pal.mut) }
                }
            }
            // подсказки команд и @
            AnimatedVisibility(hints.isNotEmpty(), enter = expandVertically(), exit = shrinkVertically()) {
                Column(Modifier.fillMaxWidth().background(pal.card2).heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    for ((k, d) in hints) Row(Modifier.fillMaxWidth().bounceClick(scale = .98f) {
                        val v = if (k.startsWith("/")) k else input.text.replace(Regex("@([a-z0-9_]*)$", RegexOption.IGNORE_CASE), "$k ")
                        input = TextFieldValue(v, TextRange(v.length))
                    }.padding(horizontal = 16.dp, vertical = 10.dp)) { Text(k.trim(), color = pal.mint, fontWeight = FontWeight.Bold, fontSize = 14.sp); Spacer(Modifier.width(10.dp)); Text(d, color = pal.mut, fontSize = 13.sp) }
                }
            }
            // поле ввода / запись / мут
            if (muted) {
                val far = CH.mute - System.currentTimeMillis() > 86_400_000L * 300
                Text("🔇 Ты в муте " + if (far) "навсегда" else "до ${hm(CH.mute)}", color = Color(0xFFFF8F7A), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().background(pal.card2).navigationBarsPadding().padding(16.dp))
            } else Row(Modifier.fillMaxWidth().background(pal.card2.copy(alpha = .95f)).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                if (rec) {
                    val inf = rememberInfiniteTransition(label = "rec")
                    val bl by inf.animateFloat(.3f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "b")
                    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(Unit) { while (true) { delay(120); now = System.currentTimeMillis(); recLv = minOf(1f, (NativeHost.act?.voiceLevel() ?: 0) / 12000f) } }
                    Row(Modifier.weight(1f).height(48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).graphicsLayer { scaleX = 1 + recLv * .8f; scaleY = 1 + recLv * .8f; alpha = bl }.clip(CircleShape).background(Color(0xFFFF3B30)))
                        Spacer(Modifier.width(10.dp))
                        Text(mmss(now - recT0), color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.weight(1f))
                        Text(if (recCancel) "Отпусти — отменить" else "◀ влево — отмена", color = if (recCancel) Color(0xFFFF6B6B) else pal.mut, fontSize = 13.sp)
                    }
                } else {
                    RoundIcon(pal, if (panel.isNotEmpty()) "⌨️" else "😊") { panel = if (panel.isNotEmpty()) "" else "emo" }
                    BasicTextField(input, { input = it }, textStyle = TextStyle(color = pal.ink, fontSize = 16.sp), cursorBrush = SolidColor(pal.pink),
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp).heightIn(min = 44.dp, max = 140.dp).clip(RoundedCornerShape(22.dp)).background(pal.card).padding(horizontal = 14.dp, vertical = 11.dp),
                        decorationBox = { inner -> Box { if (input.text.isEmpty()) Text("Сообщение", color = pal.mut, fontSize = 16.sp); inner() } })
                    if (input.text.isBlank()) RoundIcon(pal, "📎") { val k = "m" + (++CH.pn); CH.pend.add(Pend(k, "", null, null).apply { wait = true }); NativeHost.pickMedia(k)
                        scope.launch { delay(60_000); CH.pend.removeAll { it.id == k && it.wait } } }
                }
                // отправка / микрофон
                val hasText = input.text.isNotBlank()
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(if (rec) Color(0xFFFF3B30) else pal.pink)
                        .then(if (hasText) Modifier.combinedClickable(onClick = { scope.launch { sendText() } }, onLongClick = { NativeHost.haptic(); modal = "sendmenu" })
                        else Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val st = NativeHost.act?.voiceStart() ?: "err"
                                if (st == "perm") { NativeHost.toast("Разреши микрофон и зажми кнопку ещё раз"); return@awaitEachGesture }
                                if (st != "ok") { NativeHost.toast("Микрофон не включился"); return@awaitEachGesture }
                                NativeHost.haptic(); rec = true; recCancel = false; recT0 = System.currentTimeMillis(); panel = ""
                                var dx = 0f
                                while (true) {
                                    val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    dx += ch.positionChange().x; recCancel = dx < -90 * density
                                    if (!ch.pressed) break
                                    if (System.currentTimeMillis() - recT0 > 179_000) break
                                }
                                rec = false
                                val dur = System.currentTimeMillis() - recT0
                                if (recCancel || dur < 600) { NativeHost.act?.voiceStop(false, ""); if (recCancel) NativeHost.toast("Голосовое отменено"); return@awaitEachGesture }
                                val k = "v" + (++CH.pn)
                                CH.pend.add(Pend(k, "", reply?.let { JSONObject().put("id", it.optLong("id")).put("nick", it.optString("nick")).put("text", it.optString("text").take(90)) }, JSONObject().put("k", "voice").put("d", dur)))
                                reply = null
                                NativeHost.act?.voiceStop(true, k)
                            }
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(hasText, transitionSpec = { (scaleIn(spring(dampingRatio = .5f)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "snd") { t ->
                        if (t) Icon(Icons.AutoMirrored.Filled.Send, "Отправить", tint = pal.on) else Text("🎤", fontSize = 20.sp)
                    }
                }
            }
            // смайлики / стикеры / GIF
            AnimatedVisibility(panel.isNotEmpty() && !muted, enter = expandVertically(spring(dampingRatio = .85f, stiffness = 500f)), exit = shrinkVertically(tween(180))) {
                EmojiPanel(pal, ctx, panel, { panel = it }, { e ->
                    val t = input.text; val a = input.selection.min; val z = input.selection.max
                    input = TextFieldValue(t.substring(0, a) + e + t.substring(z), TextRange(a + e.length))
                }) { md, body -> sendMedia(md, body) }
            }
        }
    }

    // меню сообщения
    menu?.let { m -> MsgMenu(pal, ctx, m, { menu = null }) { a ->
        menu = null
        when (a) {
            "reply" -> reply = m
            "seen" -> { modalArg = m; modal = "seen" }
            "rxw" -> { modalArg = m; modal = "reacts" }
            "copy" -> { copyText(ctx, m.optString("text")); NativeHost.toast("Скопировано") }
            "mute" -> userAct = JSONObject().put("hwid", "").put("msg", m.optLong("id")).put("nick", m.optString("nick")).put("status", "approved").put("muteNow", true)
            "unmute" -> scope.launch { val r = api(ctx, "admin/user", JSONObject().put("msg", m.optLong("id")).put("act", "unmute")); NativeHost.toast(if (r.optBoolean("ok")) "🔊 ${m.optString("nick")} размучен" else r.optString("error", "Не получилось")) }
            "pin" -> scope.launch { val r = api(ctx, "chat/pin", JSONObject().put("id", m.optLong("id"))); if (r.optBoolean("ok")) { CH.pin = r.optJSONObject("pin"); NativeHost.toast("📌 Закреплено") } else NativeHost.toast(r.optString("error", "Не получилось")) }
            "del" -> scope.launch { val r = api(ctx, "chat/del", JSONObject().put("id", m.optLong("id"))); if (r.optBoolean("ok")) CH.msgs.removeAll { it.optLong("id") == m.optLong("id") } else NativeHost.toast(r.optString("error", "Не получилось")) }
            "rep" -> scope.launch { val r = api(ctx, "report", JSONObject().put("kind", "msg").put("id", m.optLong("id"))); NativeHost.toast(if (r.optBoolean("ok")) "Жалоба отправлена админу" else r.optString("error", "Не получилось")) }
            else -> if (a.startsWith("rx:")) scope.launch { react(ctx, m, a.substring(3)) }
        }
    } }
    when (modal) {
        "members" -> MembersModal(pal, ctx, { modal = "" }) { x, role -> modal = ""
            if (x.optBoolean("can") || (x.optBoolean("me") && (RK[role] ?: 0) >= 2)) userAct = JSONObject().put("hwid", x.optString("pid")).put("nick", x.optString("nick")).put("role", x.optString("role")).put("mute", x.optLong("mute")).put("me", x.optBoolean("me")).put("tag", x.opt("tag") ?: "").put("status", "approved")
            else NativeHost.open(Ov.Card(if (x.optBoolean("me")) "" else "?pid=" + enc(x.optString("pid")))) }
        "seen" -> SeenModal(pal, ctx, modalArg ?: JSONObject()) { modal = "" }
        "reacts" -> ReactsModal(pal, ctx, modalArg ?: JSONObject()) { modal = "" }
        "wall" -> Modal(pal, { modal = "" }) {
            SheetTitle(pal, "🎨 Обои беседы", "Видно только тебе. Цвет берётся из темы приложения.")
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((k, n) in WALLS) SmallBtn(pal, n, on = wall == k) { wall = k; prefs.edit().putString("wall", k).apply() }
            }
            Spacer(Modifier.height(12.dp)); Btn(pal, "Готово", Modifier.fillMaxWidth(), kind = 0) { modal = "" }
        }
        "sendmenu" -> Modal(pal, { modal = "" }) {
            Btn(pal, "🕓 Отправить позже", Modifier.fillMaxWidth()) { modal = "sched_pick" }
            Spacer(Modifier.height(8.dp))
            Btn(pal, "➤ Отправить сейчас", Modifier.fillMaxWidth(), kind = 0) { modal = ""; scope.launch { sendText() } }
        }
        "sched_pick" -> SchedPick(pal, { modal = "" }) { t -> modal = ""; scope.launch { sendText(t) } }
        "sched" -> SchedList(pal, ctx) { modal = "" }
    }
    userAct?.let { u -> UserModal(pal, ctx, u, myRank() == 1 || (!CH.admin && CH.mod), { userAct = null }) { userAct = null; CH.busy = false; scope.launch { chatPoll(ctx) } } }
    @Suppress("UNUSED_VARIABLE") val unused = Modifier.offset { IntOffset.Zero }.alpha(1f).drawBehind {}
}

private suspend fun react(ctx: Context, m: JSONObject, emo: String) {
    // сразу рисуем у себя, потом подтверждаем у сервера
    val i = CH.msgs.indexOfFirst { it.optLong("id") == m.optLong("id") }; if (i < 0) return
    val rx = ArrayList<Triple<String, Int, Int>>()
    CH.msgs[i].optJSONArray("rx")?.let { a -> for (k in 0 until a.length()) a.optJSONArray(k)?.let { rx.add(Triple(it.optString(0), it.optInt(1), it.optInt(2))) } }
    val cur = rx.firstOrNull { it.third == 1 }
    var out = rx.map { if (cur != null && it.first == cur.first) Triple(it.first, it.second - 1, 0) else it }.filter { it.second > 0 }.toMutableList()
    if (cur == null || cur.first != emo) { val c = out.indexOfFirst { it.first == emo }; if (c >= 0) out[c] = Triple(emo, out[c].second + 1, 1) else out.add(Triple(emo, 1, 1)) }
    out = out.sortedBy { REACTS.indexOf(it.first) }.toMutableList()
    CH.msgs[i] = JSONObject(CH.msgs[i].toString()).put("rx", JSONArray(out.map { JSONArray().put(it.first).put(it.second).put(it.third) }))
    NativeHost.haptic()
    val r = api(ctx, "chat/react", JSONObject().put("id", m.optLong("id")).put("emo", emo))
    val j = CH.msgs.indexOfFirst { it.optLong("id") == m.optLong("id") }
    if (r.optBoolean("ok")) { if (j >= 0) CH.msgs[j] = JSONObject(CH.msgs[j].toString()).put("rx", r.optJSONArray("rx")) } else NativeHost.toast(r.optString("error", "Не получилось"))
}

/** Участники беседы — для подсказок @ и списка. */
private object Members {
    var list: List<JSONObject> = emptyList(); var at = 0L
    suspend fun get(ctx: Context): List<JSONObject> {
        if (list.isNotEmpty() && System.currentTimeMillis() - at < 120_000) return list
        val r = api(ctx, "chat/members")
        if (r.optBoolean("ok")) { val a = r.optJSONArray("list") ?: JSONArray(); list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }; at = System.currentTimeMillis(); list.forEach { x -> if (x.optString("ava").isNotEmpty()) People.avs[x.optString("pid")] = x.optString("ava") } }
        return list
    }
}

@Composable
private fun TypingLine(pal: Pal, ty: List<String>) {
    val inf = rememberInfiniteTransition(label = "ty")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${ty.take(2).joinToString(", ")}${if (ty.size > 2) " и ещё ${ty.size - 2}" else ""} ${if (ty.size > 1) "печатают" else "печатает"}", color = pal.mint, fontSize = 12.sp, maxLines = 1)
        for (k in 0..2) {
            val y by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(600, delayMillis = k * 150), RepeatMode.Reverse), label = "d$k")
            Box(Modifier.padding(start = 3.dp).size(4.dp).graphicsLayer { translationY = -y * 6f }.clip(CircleShape).background(pal.mint))
        }
    }
}

@Composable
private fun RoundIcon(pal: Pal, t: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).bounceClick(scale = .85f) { onClick() }, contentAlignment = Alignment.Center) { Text(t, fontSize = 22.sp) }
}

@Composable
private fun DaySep(pal: Pal, t: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(t, color = pal.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(pal.card2.copy(alpha = .85f)).padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** Пузырь сообщения: свайп вправо — ответить, нажатие — меню, двойное — ❤️. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun Bubble(pal: Pal, ctx: Context, m: JSONObject, grp: Boolean, rd: Long, onTap: () -> Unit, onReply: () -> Unit, onReact: (String) -> Unit,
                   onReacts: () -> Unit, onWho: (String) -> Unit, onJump: (Long) -> Unit) {
    val mine = m.optBoolean("mine"); val bot = m.optBoolean("bot")
    val nick = m.optString("nick")
    val md = m.optJSONObject("media")
    val isCard = md?.optString("k") == "card"
    val text = if (isCard) "" else m.optString("text")
    val gs = remember(text) { if (md == null && text.isNotBlank()) graphemes(text.replace(Regex("\\s+"), "")) else emptyList() }
    val bigEmo = md == null && gs.isNotEmpty() && gs.size <= 3 && gs.all { isPicto(it) }
    val stk = md != null && (md.optString("k") == "stk" || md.optInt("st") == 1)
    val bare = bigEmo || stk || (md != null && text.isEmpty() && md.optString("k") != "voice" && !isCard)
    // появление нового сообщения: «пружинка»
    val pop = remember { Animatable(if (System.currentTimeMillis() - m.optLong("at") < 8000) 0f else 1f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = .55f, stiffness = 380f)) }
    // свайп-ответ
    val sw = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var armed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(top = if (grp) 2.dp else 8.dp).pointerInput(m.optLong("id")) {
        detectHorizontalDragGestures(onDragEnd = {
            if (sw.value >= 58f * density) onReply()
            armed = false; scope.launch { sw.animateTo(0f, spring(dampingRatio = .6f)) }
        }, onDragCancel = { scope.launch { sw.animateTo(0f) } }) { ch, dx ->
            val v = (sw.value + dx).coerceAtLeast(0f); val lim = 72f * density
            scope.launch { sw.snapTo(if (v < lim) v else lim + (v - lim) * .22f) }
            val go = sw.value >= 58f * density; if (go && !armed) NativeHost.haptic(); armed = go; ch.consume()
        }
    }) {
        if (sw.value > 4f) Text("↩", color = pal.ink, fontSize = 18.sp, modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).graphicsLayer { val s = (sw.value / (58f * density)).coerceIn(0f, 1.2f); scaleX = s; scaleY = s; alpha = s.coerceAtMost(1f) })
        Row(Modifier.fillMaxWidth().offset { IntOffset(sw.value.roundToInt(), 0) }.graphicsLayer {
            scaleX = .8f + .2f * pop.value; scaleY = .8f + .2f * pop.value; alpha = pop.value.coerceIn(0f, 1f)
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (mine) 1f else 0f, 1f)
        }, horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Bottom) {
            if (!mine) {
                if (!grp) Box(Modifier.bounceClick { if (!bot) onWho("?msg=" + m.optLong("id")) else NativeHost.toast("🤖 Бот беседы: «кто я» — твоя карточка, /help — все команды") }) {
                    if (bot) Box(Modifier.size(34.dp).clip(CircleShape).background(pal.tonal), contentAlignment = Alignment.Center) { Text("🤖", fontSize = 18.sp) }
                    else Avatar(nick, People.avs[m.optString("pid")], 34.dp)
                } else Spacer(Modifier.width(34.dp))
                Spacer(Modifier.width(6.dp))
            }
            Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start, modifier = Modifier.widthIn(max = 300.dp)) {
                val shape = RoundedCornerShape(18.dp, 18.dp, if (mine) 4.dp else 18.dp, if (mine) 18.dp else 4.dp)
                Column(
                    Modifier.clip(shape).then(if (bare) Modifier else Modifier.background(if (mine) pal.pink.copy(alpha = .9f) else pal.card2))
                        .combinedClickable(onClick = onTap, onDoubleClick = { onReact("❤️") }, onLongClick = { NativeHost.haptic(); onTap() })
                        .padding(if (bare) 0.dp else 10.dp),
                ) {
                    val ink = if (mine && !bare) pal.on else pal.ink
                    if (!mine && !grp) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nick, color = if (bot) pal.mint else Pal.nickCol(nick), fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.bounceClick { if (!bot) onWho("?msg=" + m.optLong("id")) })
                        if (bot) RankTagBot() else RoleTag(m.opt("tag"))
                    }
                    m.optJSONObject("reply")?.let { rp ->
                        Row(Modifier.padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x22000000)).bounceClick(scale = .98f) { onJump(rp.optLong("id")) }.padding(6.dp)) {
                            Box(Modifier.width(3.dp).height(30.dp).background(Pal.nickCol(rp.optString("nick"))))
                            Column(Modifier.padding(start = 6.dp)) {
                                Text(rp.optString("nick"), color = if (mine) ink else Pal.nickCol(rp.optString("nick")), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(rp.optString("text").ifEmpty { "Вложение" }, color = ink.copy(alpha = .8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (md != null) MediaBox(pal, md, false, 0, onWho)
                    if (bigEmo) BigEmoji(gs)
                    if (text.isNotEmpty() && !bigEmo) Text(linkify(text, if (mine) pal.on else pal.mint), color = ink, fontSize = 16.sp, lineHeight = 21.sp)
                    Row(Modifier.align(Alignment.End).padding(top = 2.dp).then(if (bare) Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x66000000)).padding(horizontal = 6.dp, vertical = 1.dp) else Modifier), verticalAlignment = Alignment.CenterVertically) {
                        Text(hm(m.optLong("at")), color = if (bare) Color.White else ink.copy(alpha = .7f), fontSize = 11.sp)
                        if (mine) { val read = m.optLong("id") <= rd; Text(if (read) " ✓✓" else " ✓", color = if (bare) Color.White else if (read) pal.mint.takeIf { !mine } ?: ink else ink.copy(alpha = .7f), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                val rx = m.optJSONArray("rx")
                if (rx != null && rx.length() > 0) FlowRow(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (k in 0 until rx.length()) { val x = rx.optJSONArray(k) ?: continue
                        key(x.optString(0)) {
                            val sc = remember { Animatable(.4f) }
                            LaunchedEffect(x.optInt(1)) { sc.snapTo(.7f); sc.animateTo(1f, spring(dampingRatio = .4f, stiffness = 600f)) }
                            Row(Modifier.graphicsLayer { scaleX = sc.value; scaleY = sc.value }.clip(RoundedCornerShape(12.dp))
                                .background(if (x.optInt(2) == 1) pal.pink.copy(alpha = .35f) else pal.card2).border(1.dp, if (x.optInt(2) == 1) pal.pink else pal.line, RoundedCornerShape(12.dp))
                                .combinedClickable(onClick = { onReact(x.optString(0)) }, onLongClick = { NativeHost.haptic(); onReacts() }).padding(horizontal = 7.dp, vertical = 2.dp)) {
                                Text(x.optString(0), fontSize = 14.sp); Text(" ${x.optInt(1)}", color = pal.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun key(k: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

@Composable
private fun RankTagBot() {
    Box(Modifier.padding(start = 4.dp).clip(RoundedCornerShape(7.dp)).background(Color(0x335FE0C0)).padding(horizontal = 6.dp, vertical = 1.dp)) { Text("бот", color = Color(0xFF5FE0C0), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
}

private fun linkify(t: String, c: Color) = buildAnnotatedString {
    val re = Regex("(^|\\s)@([\\p{L}\\p{N}._-]{2,20})")
    var pos = 0
    for (m in re.findAll(t)) {
        val s = m.range.first + m.groupValues[1].length
        append(t.substring(pos, s)); withStyle(SpanStyle(color = c, fontWeight = FontWeight.Bold)) { append("@" + m.groupValues[2]) }; pos = m.range.last + 1
    }
    append(t.substring(pos))
}

/** 1–3 эмодзи — большие и анимированные (набор Noto, Google, CC BY 4.0), как в Telegram. */
@Composable
private fun BigEmoji(gs: List<String>) {
    val sz = if (gs.size == 1) 110.dp else 72.dp
    val inf = rememberInfiniteTransition(label = "be")
    val b by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "b")
    Row {
        for (g in gs) {
            var fail by remember(g) { mutableStateOf(0) }
            val code = emoCode(g).let { if (fail == 1) it.replace("_fe0f", "") else it }
            Box(Modifier.size(sz).graphicsLayer { translationY = -b * 6f }, contentAlignment = Alignment.Center) {
                if (fail >= 2) Text(g, fontSize = (sz.value * .7f).sp)
                else AsyncImage(stkUrl(code), g, Modifier.fillMaxSize(), onError = { fail = if (fail == 0 && code.contains("_fe0f")) 1 else 2 })
            }
        }
    }
}

/** Вложение: карточка «кто я», стикер, GIF, фото, видео, голосовое. */
@Composable
private fun MediaBox(pal: Pal, md: JSONObject, pend: Boolean, p: Int, onWho: (String) -> Unit) {
    val k = md.optString("k")
    fun box(w0: Int, h0: Int, max: Int = 250): Modifier { val w = if (w0 > 0) w0 else 4; val h = if (h0 > 0) h0 else 3; val kk = minOf(1f, max / w.toFloat(), 330f / h)
        return Modifier.width(maxOf(120, (w * kk).roundToInt()).dp).aspectRatio(w / h.toFloat()) }
    when {
        k == "card" && md.optJSONObject("c") != null -> { val c = md.optJSONObject("c")!!
            Column(Modifier.width(260.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x22000000)).bounceClick(scale = .98f) { onWho("?pid=" + enc(c.optString("pid"))) }.padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.optString("nick"), c.optString("ava"), 36.dp); Spacer(Modifier.width(8.dp))
                    Column { Text(c.optString("nick"), color = pal.ink, fontWeight = FontWeight.Bold); if (c.optString("uname").isNotEmpty()) Text("@" + c.optString("uname"), color = pal.mint, fontSize = 12.sp) }
                }
                Spacer(Modifier.height(6.dp)); CardBlocks(pal, c.also { if (it.opt("ach") is Number) it.put("ach", JSONArray()) })
                Text("🪪 карточка · нажми — профиль", color = pal.mut, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        k == "stk" -> { var fail by remember { mutableStateOf(false) }; val s = md.optString("s")
            if (fail) Text(graphemes(String(s.split("_").map { it.toInt(16) }.toIntArray(), 0, s.split("_").size)).firstOrNull() ?: "🙂", fontSize = 90.sp)
            else AsyncImage(stkUrl(s), "Стикер", Modifier.size(150.dp), onError = { fail = true }) }
        k == "gif" && md.optString("g").isNotEmpty() -> {
            val g = md.optString("g")
            if (md.optInt("st") == 1) AsyncImage(giphy(g), "Стикер", Modifier.size(150.dp))
            else AsyncImage(giphy(g), "GIF", box(md.optInt("w"), md.optInt("h"), 220).clip(RoundedCornerShape(14.dp)).bounceClick(scale = .97f) { NativeHost.open(Ov.Media(giphy(g, true), false)) }, contentScale = ContentScale.Crop)
        }
        k == "photo" || k == "gif" -> Box(box(md.optInt("w"), md.optInt("h")).clip(RoundedCornerShape(14.dp)).background(pal.card)) {
            if (pend) { if (md.optString("thumb").isNotEmpty()) DataImage(md.optString("thumb"), Modifier.fillMaxSize()); Prog(p) }
            else AsyncImage(md.optString("url"), "Фото", Modifier.fillMaxSize().bounceClick(scale = .97f) { NativeHost.open(Ov.Media(md.optString("url"), false)) }, contentScale = ContentScale.Crop)
        }
        k == "video" -> Box(box(if (md.optInt("w") > 0) md.optInt("w") else 9, if (md.optInt("h") > 0) md.optInt("h") else 16, 220).clip(RoundedCornerShape(14.dp)).background(Color.Black)
            .bounceClick(enabled = !pend, scale = .97f) { NativeHost.open(Ov.Media(md.optString("url"), true)) }, contentAlignment = Alignment.Center) {
            if (pend && md.optString("thumb").isNotEmpty()) DataImage(md.optString("thumb"), Modifier.fillMaxSize())
            Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0x88000000)), contentAlignment = Alignment.Center) { Text(if (pend) "$p%" else "▶", color = Color.White, fontSize = if (pend) 14.sp else 22.sp, fontWeight = FontWeight.Bold) }
            if (md.optLong("d") > 0) Text(mmss(md.optLong("d")), color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        k == "voice" -> VoiceRow(pal, md, pend, p)
        else -> Text("📎 Файл", color = pal.ink)
    }
}

@Composable private fun Prog(p: Int) { Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text("$p%", color = Color.White, fontWeight = FontWeight.Bold) } }

@Composable
private fun VoiceRow(pal: Pal, md: JSONObject, pend: Boolean, p: Int) {
    val url = md.optString("url"); val d = md.optLong("d")
    val me = !pend && Voice.url == url && url.isNotEmpty()
    Row(Modifier.width(230.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).bounceClick(!pend, .85f) { Voice.toggle(url) }.clip(CircleShape).background(pal.ink), contentAlignment = Alignment.Center) {
            Text(if (pend) "$p%" else if (me && Voice.playing) "❚❚" else "▶", color = pal.bg, fontSize = if (pend) 11.sp else 15.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.weight(1f).height(30.dp).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until 26) {
                val h = .3f + .6f * abs(sin((i + 1) * 1.7f + (d % 7)))
                val on = me && i / 26f <= Voice.pos
                Box(Modifier.weight(1f).fillMaxSize(h).clip(RoundedCornerShape(2.dp)).background(if (on) pal.ink else pal.ink.copy(alpha = .4f)))
            }
        }
        Text(mmss(if (me) Voice.cur else d), color = pal.ink, fontSize = 12.sp)
    }
}

@Composable
private fun PendBubble(pal: Pal, p: Pend) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = .55f, stiffness = 380f)) }
    if (p.wait) return
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).graphicsLayer { scaleX = .8f + .2f * pop.value; scaleY = .8f + .2f * pop.value; alpha = pop.value.coerceIn(0f, 1f); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f) },
        horizontalArrangement = Arrangement.End) {
        val md = p.media
        Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(if (md == null || md.optString("k") == "voice") pal.pink.copy(alpha = .6f) else Color.Transparent).padding(if (md == null || md.optString("k") == "voice") 10.dp else 0.dp)) {
            p.reply?.let { Text("↩ ${it.optString("nick")}: ${it.optString("text")}", color = pal.on.copy(alpha = .8f), fontSize = 12.sp, maxLines = 1) }
            if (md != null) MediaBox(pal, md, true, p.p) {}
            if (p.text.isNotEmpty()) Text(p.text, color = pal.on, fontSize = 16.sp)
            Text("🕓", fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
        }
    }
}

/* ---------------- панель смайликов, стикеров и GIF ---------------- */

@Composable
private fun EmojiPanel(pal: Pal, ctx: Context, which: String, setWhich: (String) -> Unit, onEmoji: (String) -> Unit, onSend: (JSONObject, JSONObject) -> Unit) {
    val prefs = remember { ctx.getSharedPreferences("chat_ui", Context.MODE_PRIVATE) }
    var recentE by remember { mutableStateOf(prefs.getString("emo", "")!!.split(" ").filter { it.isNotEmpty() }) }
    var recentS by remember { mutableStateOf(try { JSONArray(prefs.getString("stk", "[]")) } catch (_: Exception) { JSONArray() }) }
    var q by remember(which) { mutableStateOf("") }
    val gifs = remember(which) { mutableStateListOf<JSONObject>() }
    var gmsg by remember(which) { mutableStateOf("") }
    var off by remember(which) { mutableIntStateOf(0) }
    var end by remember(which) { mutableStateOf(false) }
    var busy by remember(which) { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    suspend fun load(more: Boolean) {
        if (busy) return; if (!more) { gifs.clear(); off = 0; end = false }; if (end) return
        if (which == "stk" && q.isBlank()) return
        busy = true; gmsg = "Загружаю…"
        val r = api(ctx, "gif?q=${enc(q)}&off=$off" + if (which == "stk") "&st=1" else ""); busy = false
        if (!r.optBoolean("ok")) { gmsg = if (r.optString("error") == "nokey") "Поиск GIF ещё не настроен: админ должен добавить ключ GIPHY_KEY в Cloudflare. GIF можно отправить из галереи через 📎." else "😕 " + r.optString("error", "Не загрузилось"); return }
        val a = r.optJSONArray("gifs") ?: JSONArray(); if (a.length() == 0) end = true
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { gifs.add(it) }; off += a.length(); gmsg = if (end && off == 0) "Ничего не нашлось" else ""
    }
    LaunchedEffect(which, q) { if (which != "emo") { delay(if (q.isEmpty()) 0 else 450); load(false) } }
    LaunchedEffect(grid, which) { snapshotFlow { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.collect { if (which != "emo" && it > gifs.size - 6 && gifs.isNotEmpty()) load(true) } }
    fun remember(it: JSONObject) { val out = JSONArray().put(it); val key = it.optString("s").ifEmpty { it.optString("g") }
        for (i in 0 until recentS.length()) { val x = recentS.optJSONObject(i) ?: continue; if (x.optString("s").ifEmpty { x.optString("g") } != key && out.length() < 16) out.put(x) }
        recentS = out; prefs.edit().putString("stk", out.toString()).apply() }
    fun stk(s: String) { remember(JSONObject().put("s", s)); onSend(JSONObject().put("k", "stk").put("s", s), JSONObject().put("stk", s)) }
    fun gif(g: JSONObject, st: Boolean) {
        if (st) remember(JSONObject().put("g", g.optString("id")).put("w", g.optInt("w")).put("h", g.optInt("h")))
        else setWhich("")
        onSend(JSONObject().put("k", "gif").put("g", g.optString("id")).put("w", g.optInt("w")).put("h", g.optInt("h")).put("st", if (st) 1 else 0),
            JSONObject().put("gif", JSONObject().put("id", g.optString("id")).put("w", g.optInt("w")).put("h", g.optInt("h")).put("st", if (st) 1 else 0)))
    }
    Column(Modifier.fillMaxWidth().height(320.dp).background(pal.card2).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((k, n) in listOf("emo" to "😊 Смайлы", "stk" to "🌟 Стикеры", "gif" to "GIF")) SmallBtn(pal, n, on = which == k) { setWhich(k) }
        }
        if (which != "emo") Field(pal, q, { q = it }, if (which == "stk") "Поиск стикеров: кот, привет, ок…" else "Поиск GIF…", Modifier.padding(horizontal = 8.dp), caps = false)
        val cols = if (which == "emo") 8 else if (which == "stk") 4 else 3
        LazyVerticalGrid(GridCells.Fixed(cols), Modifier.weight(1f).padding(horizontal = 6.dp), state = grid) {
            if (which == "emo") {
                if (recentE.isNotEmpty()) { item(span = { GridItemSpan(cols) }) { Hdr(pal, "Недавние") }; for (e in recentE) item { EmoCell(e) { onEmoji(e) } } }
                for ((cat, s) in EMO) {
                    item(span = { GridItemSpan(cols) }) { Hdr(pal, cat) }
                    for (e in graphemes(s)) item { EmoCell(e) {
                        onEmoji(e); recentE = (listOf(e) + recentE.filter { it != e }).take(24); prefs.edit().putString("emo", recentE.joinToString(" ")).apply()
                    } }
                }
            } else if (which == "stk") {
                if (q.isBlank()) {
                    if (recentS.length() > 0) { item(span = { GridItemSpan(cols) }) { Hdr(pal, "Недавние") }
                        for (i in 0 until recentS.length()) { val x = recentS.optJSONObject(i) ?: continue
                            item { Cell { if (x.optString("s").isNotEmpty()) AsyncImage(stkUrl(x.optString("s")), null, Modifier.fillMaxSize().bounceClick(scale = .8f) { stk(x.optString("s")) })
                                else AsyncImage(giphy(x.optString("g")), null, Modifier.fillMaxSize().bounceClick(scale = .8f) { gif(JSONObject().put("id", x.optString("g")).put("w", x.optInt("w")).put("h", x.optInt("h")), true) }) } } } }
                    item(span = { GridItemSpan(cols) }) { Hdr(pal, "Анимированные") }
                    for (s in STK) item { Cell { AsyncImage(stkUrl(s), null, Modifier.fillMaxSize().bounceClick(scale = .8f) { stk(s) }) } }
                } else for (g in gifs) item { Cell { AsyncImage(giphy(g.optString("id")), null, Modifier.fillMaxSize().bounceClick(scale = .8f) { gif(g, true) }) } }
                item(span = { GridItemSpan(cols) }) { Text("Анимированные стикеры: Noto Emoji, Google (CC BY 4.0) · поиск: GIPHY", color = pal.mut, fontSize = 10.sp, modifier = Modifier.padding(8.dp)) }
            } else for (g in gifs) item { Box(Modifier.padding(2.dp).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(pal.card)) {
                AsyncImage(giphy(g.optString("id")), null, Modifier.fillMaxSize().bounceClick(scale = .9f) { gif(g, false) }, contentScale = ContentScale.Crop) } }
            if (gmsg.isNotEmpty() && which != "emo") item(span = { GridItemSpan(cols) }) { Text(gmsg, color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(10.dp)) }
        }
    }
}

@Composable private fun Hdr(pal: Pal, t: String) = Text(t, color = pal.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 4.dp))
@Composable private fun EmoCell(e: String, onClick: () -> Unit) = Box(Modifier.aspectRatio(1f).bounceClick(scale = .7f) { onClick() }, contentAlignment = Alignment.Center) { Text(e, fontSize = 26.sp) }
@Composable private fun Cell(content: @Composable () -> Unit) = Box(Modifier.padding(4.dp).aspectRatio(1f)) { content() }

/* ---------------- окна беседы ---------------- */

@Composable
private fun MsgMenu(pal: Pal, ctx: Context, m: JSONObject, onClose: () -> Unit, act: (String) -> Unit) {
    val mine = m.optBoolean("mine")
    var seen by remember { mutableStateOf("👁 Кто прочитал…") }
    var muteLbl by remember { mutableStateOf<String?>(if ((CH.admin || CH.mod) && !mine) "mute" else null) }
    LaunchedEffect(Unit) {
        val r = api(ctx, "chat/seen?id=${m.optLong("id")}")
        if (r.optBoolean("ok")) { val n = r.optJSONArray("list")?.length() ?: 0; seen = if (n > 0) "👁 Прочитали: $n${if (r.optInt("total") > 0) " из " + r.optInt("total") else ""}" else "👁 Пока никто не прочитал" }
        if (muteLbl != null) { val w = api(ctx, "admin/who?msg=${m.optLong("id")}"); if (w.optBoolean("ok")) muteLbl = if (!w.optBoolean("can")) null else if (w.optLong("mute") > System.currentTimeMillis()) "unmute" else "mute" }
    }
    val myRx = m.optJSONArray("rx")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.firstOrNull { it.optInt(2) == 1 }?.optString(0) }
    Modal(pal, onClose) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((i, e) in REACTS.withIndex()) {
                val a = remember { Animatable(0f) }
                LaunchedEffect(Unit) { delay(i * 30L); a.animateTo(1f, spring(dampingRatio = .45f, stiffness = 500f)) }
                Box(Modifier.size(44.dp).graphicsLayer { scaleX = a.value; scaleY = a.value }.bounceClick(scale = .7f) { act("rx:$e") }.clip(CircleShape)
                    .background(if (e == myRx) pal.pink.copy(alpha = .4f) else Color.Transparent), contentAlignment = Alignment.Center) { Text(e, fontSize = 24.sp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        val items = ArrayList<Pair<String, String>>()
        items.add("seen" to seen)
        m.optJSONArray("rx")?.let { a -> if (a.length() > 0) items.add("rxw" to "Реакции: ${(0 until a.length()).sumOf { a.optJSONArray(it)?.optInt(1) ?: 0 }} — кто поставил") }
        items.add("reply" to "↩ Ответить")
        if (CH.canPin) items.add("pin" to "📌 Закрепить")
        if (m.optString("text").isNotEmpty()) items.add("copy" to "📋 Копировать")
        if (mine || CH.admin || CH.mod) items.add("del" to "🗑 Удалить" + if (!mine) (if (CH.admin) " (админ)" else " (модер)") else "")
        if (!mine) items.add("rep" to "🚩 Пожаловаться")
        muteLbl?.let { items.add(it to if (it == "mute") "🔇 Замутить ${m.optString("nick")}" else "🔊 Размутить ${m.optString("nick")}") }
        for ((i, it) in items.withIndex()) Text(it.second, color = if (it.first == "del" || it.first == "rep") Color(0xFFFF8F7A) else pal.ink, fontSize = 16.sp,
            modifier = Modifier.fillMaxWidth().appear(i).bounceClick(scale = .98f) { act(it.first) }.padding(vertical = 12.dp, horizontal = 4.dp))
    }
}

@Composable
private fun MembersModal(pal: Pal, ctx: Context, onClose: () -> Unit, onPick: (JSONObject, String) -> Unit) {
    var r by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(Unit) { val x = api(ctx, "chat/members"); x.optJSONArray("roles")?.let { People.setTags(it) }; r = x }
    Modal(pal, onClose) {
        val x = r
        val ls = x?.optJSONArray("list")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
        SheetTitle(pal, "👥 Участники" + if (ls.isNotEmpty()) " · ${ls.size}" else "", ls.count { it.optBoolean("on") }.takeIf { it > 0 }?.let { "$it в беседе сейчас" })
        if (x == null) Shimmer(pal, Modifier.fillMaxWidth().height(120.dp))
        else if (!x.optBoolean("ok")) Text("😕 ${x.optString("error", "Не загрузилось")}", color = pal.mut)
        else for ((i, m) in ls.withIndex()) Row(Modifier.fillMaxWidth().appear(i).bounceClick(scale = .98f) { onPick(m, x.optString("role")) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(m.optString("nick"), m.optString("ava"), 40.dp, online = m.optBoolean("on"))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.optString("nick"), color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                    RoleTag(m.opt("tag")); if (m.optBoolean("me")) Text(" ты", color = pal.mut, fontSize = 12.sp); RankTag(m.optString("role"))
                    if (m.optLong("mute") > System.currentTimeMillis()) Text(" 🔇", fontSize = 12.sp)
                }
                if (m.optString("uname").isNotEmpty()) Text("@" + m.optString("uname"), color = pal.mint, fontSize = 12.sp)
                Text(if (m.optBoolean("on")) "в беседе сейчас" else lastSeen(m.optLong("last")), color = if (m.optBoolean("on")) Color(0xFF3DDC84) else pal.mut, fontSize = 12.sp)
            }
        }
        Text("Здесь все, кто заходил во вкладку «Класс» за последние 4 месяца. Напиши в беседу «кто я» — увидишь свою карточку.", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun SeenModal(pal: Pal, ctx: Context, m: JSONObject, onClose: () -> Unit) {
    var r by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(Unit) { r = api(ctx, "chat/seen?id=${m.optLong("id")}") }
    Modal(pal, onClose) {
        val x = r; val ls = x?.optJSONArray("list")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
        SheetTitle(pal, "👁 Прочитали" + if (x != null) ": ${ls.size}${if (x.optInt("total") > 0) " из " + x.optInt("total") else ""}" else "")
        if (x == null) Shimmer(pal, Modifier.fillMaxWidth().height(80.dp))
        else if (ls.isEmpty()) Text("Пока никто не прочитал.\nПрочитанным считается, когда человек открыл беседу после этого сообщения.", color = pal.mut, fontSize = 14.sp)
        else for ((i, s) in ls.withIndex()) Row(Modifier.appear(i).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(s.optString("nick"), null, 34.dp); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(s.optString("nick"), color = pal.ink, fontWeight = FontWeight.Bold); if (s.optLong("at") > 0) Text(if (daysTo(s.optLong("at")) == 0) "в ${hm(s.optLong("at"))}" else lastSeen(s.optLong("at")).removePrefix("был(а) "), color = pal.mut, fontSize = 12.sp) }
            if (s.optString("emo").isNotEmpty()) Text(s.optString("emo"), fontSize = 20.sp)
        }
    }
}

@Composable
private fun ReactsModal(pal: Pal, ctx: Context, m: JSONObject, onClose: () -> Unit) {
    var r by remember { mutableStateOf<JSONObject?>(null) }
    var cur by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { r = api(ctx, "chat/reacts?id=${m.optLong("id")}") }
    Modal(pal, onClose) {
        SheetTitle(pal, "Реакции")
        val x = r; val ls = x?.optJSONArray("list")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
        if (x == null) { Shimmer(pal, Modifier.fillMaxWidth().height(80.dp)); return@Modal }
        val cnt = ls.groupingBy { it.optString("emo") }.eachCount()
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallBtn(pal, "Все ${ls.size}", on = cur.isEmpty()) { cur = "" }
            for ((e, n) in cnt) SmallBtn(pal, "$e $n", on = cur == e) { cur = e }
        }
        for ((i, s) in ls.filter { cur.isEmpty() || it.optString("emo") == cur }.withIndex()) Row(Modifier.appear(i).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(s.optString("nick"), null, 34.dp); Spacer(Modifier.width(10.dp))
            Text(s.optString("nick"), color = pal.ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text(s.optString("emo"), fontSize = 20.sp)
        }
    }
}

@Composable
private fun SchedPick(pal: Pal, onClose: () -> Unit, go: (Long) -> Unit) {
    fun at(dd: Int, h: Int, mi: Int) = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_MONTH, dd); set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, mi); set(java.util.Calendar.SECOND, 0) }.timeInMillis
    val now = System.currentTimeMillis()
    val opts = listOf(now + 30 * 60_000L to "Через 30 минут", now + 3_600_000L to "Через 1 час", now + 3 * 3_600_000L to "Через 3 часа", at(0, 20, 0) to "Сегодня в 20:00",
        at(1, 7, 30) to "Завтра в 7:30", at(1, 8, 0) to "Завтра в 8:00", at(1, 14, 0) to "Завтра в 14:00", at(1, 20, 0) to "Завтра в 20:00").filter { it.first > now + 60_000 }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Modal(pal, onClose) {
        SheetTitle(pal, "🕓 Отправить позже", "Сообщение уйдёт в беседу само в выбранное время — даже если приложение закрыто.")
        for ((i, o) in opts.withIndex()) Btn(pal, o.second, Modifier.fillMaxWidth().padding(top = 6.dp).appear(i)) { go(o.first) }
        Btn(pal, "📅 Своё время…", Modifier.fillMaxWidth().padding(top = 10.dp), kind = 0) {
            val c = java.util.Calendar.getInstance().apply { add(java.util.Calendar.HOUR_OF_DAY, 2) }
            android.app.DatePickerDialog(ctx, { _, y, mo, d ->
                android.app.TimePickerDialog(ctx, { _, h, mi ->
                    val t = java.util.Calendar.getInstance().apply { set(y, mo, d, h, mi, 0) }.timeInMillis
                    if (t < System.currentTimeMillis() + 60_000) NativeHost.toast("Выбери время попозже") else go(t)
                }, c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), true).show()
            }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH)).show()
        }
    }
}

@Composable
private fun SchedList(pal: Pal, ctx: Context, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var r by remember { mutableStateOf<JSONObject?>(null) }
    var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(n) { val x = api(ctx, "chat/sched"); r = x; if (x.optBoolean("ok")) CH.sched = x.optJSONArray("list")?.length() ?: 0 }
    Modal(pal, onClose) {
        SheetTitle(pal, "🕓 Отложенные")
        val x = r
        if (x == null) { Shimmer(pal, Modifier.fillMaxWidth().height(80.dp)); return@Modal }
        val ls = x.optJSONArray("list")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
        if (ls.isEmpty()) Text("Отложенных нет", color = pal.mut)
        for (s in ls) Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { val d = s.optLong("due"); Text("${if (daysTo(d) == 0) "сегодня" else if (daysTo(d) == 1) "завтра" else dayLbl(d)} в ${hm(d)}", color = pal.ink, fontWeight = FontWeight.Bold); Text(s.optString("text"), color = pal.mut, fontSize = 13.sp, maxLines = 2) }
            SmallBtn(pal, "➤") { scope.launch { val y = api(ctx, "chat/schednow", JSONObject().put("id", s.optLong("id"))); NativeHost.toast(if (y.optBoolean("ok")) "➤ Отправлено" else y.optString("error", "Не получилось")); CH.busy = false; n++ } }
            Spacer(Modifier.width(6.dp))
            SmallBtn(pal, "✕") { scope.launch { val y = api(ctx, "chat/scheddel", JSONObject().put("id", s.optLong("id"))); NativeHost.toast(if (y.optBoolean("ok")) "Удалено" else y.optString("error", "Не получилось")); n++ } }
        }
    }
    @Suppress("UNUSED_VARIABLE") val u = Icons.Filled.Add to Icons.Filled.MoreVert to Icons.Filled.Phone to mutableStateMapOf<String, Int>()
}
