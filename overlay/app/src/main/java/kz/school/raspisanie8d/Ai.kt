package kz.school.raspisanie8d

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** Сообщение в чате ассистента. */
private class AMsg(val user: Boolean, text: String = "") {
    var text by mutableStateOf(text)       // вопрос
    var raw by mutableStateOf("")          // ответ модели как есть (может содержать <think>)
    var th by mutableStateOf("")           // размышления (отдельным каналом)
    var done by mutableStateOf(user)
    var err by mutableStateOf("")
    var t0 = System.currentTimeMillis()
    var tA by mutableLongStateOf(0L)
    var open by mutableStateOf(false)
}

private val EFF = linkedMapOf("low" to ("Быстро" to "Отвечает сразу, без размышлений"), "mid" to ("Средний" to "Немного подумает перед ответом"), "high" to ("Высокий" to "Думает дольше — для сложных задач"))

private object AiS {
    val msgs = mutableStateListOf<AMsg>()
    var cid = ""
    var gen by mutableStateOf(false)
    var turn = -1
    var need = true
    var st by mutableStateOf<JSONObject?>(null)
    var dl by mutableStateOf<JSONObject?>(null)
    var loading by mutableStateOf(false)
    var eff by mutableStateOf("mid")
    var relJob: kotlinx.coroutines.Job? = null
}

private fun splitRaw(m: AMsg): Pair<String, String> {
    val raw = m.raw; var th = m.th; var ans = raw
    val a = raw.indexOf("<think>")
    if (a >= 0) {
        val b = raw.indexOf("</think>", a)
        if (b < 0) { th += raw.substring(a + 7); ans = raw.substring(0, a) } else { th += raw.substring(a + 7, b); ans = raw.substring(0, a) + raw.substring(b + 8) }
    }
    return th.trim() to ans.trimStart()
}

private fun aiPrefs(c: Context) = c.getSharedPreferences("ai_chats", Context.MODE_PRIVATE)
private fun loadChats(c: Context): JSONArray = try { JSONArray(aiPrefs(c).getString("list", "[]")) } catch (_: Exception) { JSONArray() }
private fun saveChats(c: Context, a: JSONArray) {
    val out = JSONArray(); for (i in 0 until minOf(40, a.length())) out.put(a.get(i))
    aiPrefs(c).edit().putString("list", out.toString()).apply()
}

private fun storeCur(c: Context) {
    val ms = AiS.msgs.filter { it.user || it.done }
    if (ms.isEmpty()) return
    if (AiS.cid.isEmpty()) AiS.cid = "c" + java.lang.Long.toString(System.currentTimeMillis(), 36)
    val arr = JSONArray()
    for (m in ms) arr.put(if (m.user) JSONObject().put("r", "u").put("text", m.text) else JSONObject().put("r", "a").put("raw", m.raw).put("th", m.th).put("err", m.err).put("t0", m.t0).put("tA", m.tA))
    val title = (ms.firstOrNull { it.user }?.text ?: "Чат").replace(Regex("\\s+"), " ").take(60)
    val all = loadChats(c); val out = JSONArray().put(JSONObject().put("id", AiS.cid).put("title", title).put("at", System.currentTimeMillis()).put("msgs", arr))
    for (i in 0 until all.length()) { val x = all.optJSONObject(i) ?: continue; if (x.optString("id") != AiS.cid) out.put(x) }
    saveChats(c, out)
}

private fun openStored(id: String, c: Context) {
    val all = loadChats(c)
    for (i in 0 until all.length()) {
        val x = all.optJSONObject(i) ?: continue
        if (x.optString("id") != id) continue
        AiS.msgs.clear(); AiS.cid = id; AiS.need = true
        val a = x.optJSONArray("msgs") ?: JSONArray()
        for (k in 0 until a.length()) { val m = a.optJSONObject(k) ?: continue
            if (m.optString("r") == "u") AiS.msgs.add(AMsg(true, m.optString("text")))
            else AiS.msgs.add(AMsg(false).apply { raw = m.optString("raw"); th = m.optString("th"); err = m.optString("err"); done = true; t0 = m.optLong("t0"); tA = m.optLong("tA") }) }
    }
}

private fun lessonsTxt(data: NData, d: Calendar): String {
    val l = data.lessonsFor(d); if (l.isEmpty()) return "уроков нет"
    return l.mapIndexed { i, x -> "${i + 1}) ${x.start}–${x.end} ${x.subject}${if (x.room.isNotEmpty()) ", каб. " + x.room else ""}" }.joinToString("; ")
}

private fun sysPrompt(data: NData): String {
    val d = Calendar.getInstance(); val t = (d.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
    val wd = arrayOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")
    return "Ты — Ассистент в школьном приложении «Расписание уроков» 8 «Д» класса (Казахстан). Помогаешь ученику с учёбой: объясняешь темы простыми словами, решаешь задачи с пояснением шагов, помогаешь с текстами, планами и расписанием. " +
        "Отвечай на языке вопроса (обычно по-русски), понятно и по делу, без воды. Оформляй ответ Markdown: короткие абзацы, списки, **жирный** для главного. Если не уверен в факте — так и скажи, не выдумывай. " +
        "Собеседник — подросток: не пиши взрослый, опасный или оскорбительный контент.\n" +
        "Сейчас: ${wd[d.get(Calendar.DAY_OF_WEEK) - 1]}, ${d.get(Calendar.DAY_OF_MONTH)} ${MON[d.get(Calendar.MONTH)]} ${d.get(Calendar.YEAR)}, %02d:%02d.\n".format(d.get(Calendar.HOUR_OF_DAY), d.get(Calendar.MINUTE)) +
        "Уроки сегодня: ${lessonsTxt(data, d)}.\nУроки завтра (${wd[t.get(Calendar.DAY_OF_WEEK) - 1]}): ${lessonsTxt(data, t)}."
}

private fun histOf(): String {
    val out = JSONArray()
    for (m in AiS.msgs) if (m.user) out.put(JSONObject().put("r", "u").put("t", m.text.take(700))) else if (m.done && m.err.isEmpty()) { val a = splitRaw(m).second; if (a.isNotEmpty()) out.put(JSONObject().put("r", "a").put("t", a.take(900))) }
    val tail = JSONArray(); for (i in maxOf(0, out.length() - 8) until out.length()) tail.put(out.get(i))
    return tail.toString()
}

private fun mb(n: Long): String = if (n >= 1e9) "%.2f ГБ".format(n / 1e9).replace(Regex("[.,]?0+ ГБ$"), " ГБ") else "${Math.round(n / 1e6)} МБ"

/** Ассистент: локальная модель на телефоне, чат в стиле Claude. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiScreen(pal: Pal, data: NData, ctx: Context) {
    val ai = remember { LocalAi.get(ctx) }
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var drawer by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf("") }
    var chats by remember { mutableStateOf(loadChats(ctx)) }
    val list = rememberLazyListState()
    fun st() { AiS.st = try { JSONObject(ai.state()) } catch (_: Exception) { null } }
    fun haveAny() = AiS.st?.optJSONArray("models")?.let { a -> (0 until a.length()).any { a.optJSONObject(it)?.optBoolean("have") == true } } == true
    LaunchedEffect(Unit) {
        AiS.relJob?.cancel()
        AiS.eff = ctx.getSharedPreferences("ai_chats", Context.MODE_PRIVATE).getString("eff", "mid") ?: "mid"
        st(); AiS.st?.optJSONObject("dl")?.let { AiS.dl = it }
        NativeHost.ai.collect { e ->
            val t = e.optString("t")
            if (t == "start") { AiS.turn = e.optInt("n"); return@collect }
            if (e.has("n") && e.optInt("n") != AiS.turn) return@collect // хвост остановленного ответа
            val c = AiS.msgs.lastOrNull()?.takeIf { !it.user && !it.done }
            when (t) {
                "dl" -> AiS.dl = JSONObject().put("id", e.optString("id")).put("got", e.optLong("got")).put("total", e.optLong("total"))
                "dlend" -> { AiS.dl = null; st(); if (e.optBoolean("ok")) { NativeHost.toast("Модель скачана"); AiS.need = true } else if (e.optString("err").isNotEmpty() && e.optString("err") != "stopped") NativeHost.toast("Не скачалось: " + e.optString("err")) }
                "state" -> { st(); if (AiS.st?.optString("loaded").isNullOrEmpty()) AiS.need = true }
                "loading" -> AiS.loading = true
                "loaded" -> { AiS.loading = false; st() }
                "tok" -> if (c != null) { if (e.optString("think").isNotEmpty() && c.tA == 0L) { /* думает */ }; c.raw += e.optString("text"); c.th += e.optString("think")
                    if (c.tA == 0L && splitRaw(c).second.isNotEmpty() && splitRaw(c).first.isNotEmpty()) c.tA = System.currentTimeMillis() }
                "err" -> { AiS.loading = false; if (c != null) c.err = e.optString("msg") else NativeHost.toast(e.optString("msg")) }
                "done" -> { AiS.gen = false; AiS.loading = false
                    if (c != null) { c.done = true; if (c.tA == 0L && splitRaw(c).first.isNotEmpty()) c.tA = System.currentTimeMillis(); if (c.raw.isEmpty() && c.th.isEmpty() && c.err.isEmpty()) c.err = "Ответ остановлен" }
                    st(); storeCur(ctx); chats = loadChats(ctx) }
            }
        }
    }
    // закрыли ассистента — через 20 с выгружаем модель из памяти
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { AiS.relJob = kotlinx.coroutines.MainScope().launch { delay(20000); if (!AiS.gen) { ai.release(); AiS.need = true } } }
    }
    LaunchedEffect(AiS.msgs.size) { if (AiS.msgs.isNotEmpty()) list.animateScrollToItem(AiS.msgs.size - 1) }
    val last = AiS.msgs.lastOrNull()
    LaunchedEffect(last?.raw?.length, last?.th?.length) { if (AiS.gen && AiS.msgs.isNotEmpty()) list.scrollToItem(AiS.msgs.size - 1, 100000) }

    fun send(text0: String) {
        val text = text0.trim(); if (text.isEmpty() || AiS.gen) return
        st(); if (!haveAny()) { NativeHost.toast("Сначала скачай модель"); return }
        if (AiS.need) { ai.openChat(sysPrompt(data), histOf()); AiS.need = false }
        AiS.msgs.add(AMsg(true, text)); AiS.msgs.add(AMsg(false))
        AiS.gen = true; AiS.turn = -2; input = ""
        ai.send(text, AiS.eff)
    }
    fun newChat() { if (AiS.gen) ai.stop(); storeCur(ctx); AiS.msgs.clear(); AiS.cid = ""; AiS.need = true; AiS.gen = false; chats = loadChats(ctx) }

    BackHandler(drawer || sheet.isNotEmpty()) { drawer = false; sheet = "" }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            // шапка
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).bounceClick { drawer = true }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Menu, "Чаты", tint = pal.ink) }
                Column(Modifier.weight(1f).bounceClick { sheet = "models" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Ассистент", color = pal.ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    val s = AiS.st; val dl = AiS.dl
                    val m = s?.optJSONArray("models")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull { it.optString("id") == s.optString("sel") } }
                    val sub = when {
                        dl != null -> "скачиваю ${dl.optLong("got") * 100 / maxOf(1L, dl.optLong("total"))}%"
                        AiS.loading -> "загружаю модель…"
                        m == null -> ""
                        m.optBoolean("have") -> "${m.optString("name")} · ${if (s.optString("loaded") == m.optString("id") && s.optString("backend").isNotEmpty()) s.optString("backend") + " · " else ""}на телефоне ▾"
                        else -> "модель не скачана ▾"
                    }
                    Text(sub, color = pal.mut, fontSize = 12.sp, maxLines = 1)
                }
                Box(Modifier.size(44.dp).bounceClick { newChat() }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Add, "Новый чат", tint = pal.ink) }
            }
            // лента
            Box(Modifier.weight(1f)) {
                if (AiS.msgs.isEmpty()) Hello(pal, ai, ::send)
                else LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    itemsIndexed(AiS.msgs, key = { i, _ -> i }) { _, m ->
                        Box(Modifier.appear(0, m)) { if (m.user) UserBubble(pal, m) else Answer(pal, ctx, m) }
                    }
                }
            }
            // поле ввода
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(pal.card2).border(1.dp, pal.line, RoundedCornerShape(24.dp)).padding(12.dp)) {
                    BasicTextField(input, { input = it }, textStyle = TextStyle(color = pal.ink, fontSize = 16.sp), cursorBrush = SolidColor(pal.pink),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp, max = 160.dp),
                        decorationBox = { inner -> Box { if (input.isEmpty()) Text("Спроси что угодно", color = pal.mut, fontSize = 16.sp); inner() } })
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.bounceClick { sheet = "eff" }.clip(RoundedCornerShape(12.dp)).background(pal.card).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            EffBars(pal, when (AiS.eff) { "low" -> 1; "high" -> 3; else -> 2 })
                            Spacer(Modifier.width(6.dp))
                            Text(EFF[AiS.eff]?.first ?: "", color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.weight(1f))
                        val canSend = AiS.gen || input.isNotBlank()
                        Box(
                            Modifier.size(40.dp).bounceClick(canSend, .85f) { if (AiS.gen) ai.stop() else send(input) }.clip(CircleShape)
                                .background(if (canSend) pal.pink else pal.line), contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(AiS.gen, transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) }, label = "send") { g ->
                                if (g) Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(pal.on))
                                else Text("↑", color = pal.on, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
                Text("Работает без интернета, прямо на телефоне. Может ошибаться.", color = pal.mut, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
            }
        }
        // затемнение под шторкой/листом
        AnimatedVisibility(drawer || sheet.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(remember { MutableInteractionSource() }, null) { drawer = false; sheet = "" })
        }
        // шторка с чатами
        AnimatedVisibility(drawer, enter = slideInHorizontally(spring(dampingRatio = .85f, stiffness = 500f)) { -it }, exit = slideOutHorizontally(tween(200)) { -it }) {
            Column(Modifier.fillMaxHeight().width(300.dp).background(pal.card2).statusBarsPadding().navigationBarsPadding().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Чаты", color = pal.ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                    Box(Modifier.size(40.dp).bounceClick { drawer = false }, contentAlignment = Alignment.Center) { Text("✕", color = pal.ink, fontSize = 18.sp) }
                }
                Btn(pal, "+  Новый чат", Modifier.fillMaxWidth().padding(vertical = 8.dp), kind = 0) { newChat(); drawer = false }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (chats.length() == 0) Text("Тут появятся твои чаты", color = pal.mut, fontSize = 14.sp, modifier = Modifier.padding(12.dp))
                    for (i in 0 until chats.length()) {
                        val c = chats.optJSONObject(i) ?: continue
                        var sure by remember(c.optString("id")) { mutableStateOf(false) }
                        Row(
                            Modifier.fillMaxWidth().appear(i).padding(vertical = 2.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (c.optString("id") == AiS.cid) pal.tonal else Color.Transparent)
                                .bounceClick(scale = .97f) { if (!AiS.gen) { storeCur(ctx); openStored(c.optString("id"), ctx); drawer = false } }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(c.optString("title", "Чат"), color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val at = c.optLong("at"); Text(if (daysTo(at) == 0) hm(at) else dayLbl(at), color = pal.mut, fontSize = 12.sp)
                            }
                            Box(Modifier.size(36.dp).bounceClick {
                                if (!sure) { sure = true; return@bounceClick }
                                val out = JSONArray(); for (k in 0 until chats.length()) chats.optJSONObject(k)?.let { if (it.optString("id") != c.optString("id")) out.put(it) }
                                saveChats(ctx, out); if (AiS.cid == c.optString("id")) { AiS.cid = ""; AiS.msgs.clear(); AiS.need = true }; chats = loadChats(ctx)
                            }.clip(CircleShape).background(if (sure) Color(0x55FF3B30) else Color.Transparent), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Delete, "Удалить", tint = if (sure) Color(0xFFFF6B6B) else pal.mut, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().bounceClick { drawer = false; NativeHost.close(Ov.Ai) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = pal.mut); Spacer(Modifier.width(8.dp)); Text("Выйти из ассистента", color = pal.mut, fontSize = 14.sp)
                }
            }
        }
        // листы снизу: уровень размышлений и модели
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            AnimatedVisibility(sheet.isNotEmpty(), enter = slideInVertically(spring(dampingRatio = .82f, stiffness = 420f)) { it }, exit = slideOutVertically(tween(200)) { it }) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(pal.card2).navigationBarsPadding().padding(18.dp)) {
                    if (sheet == "eff") {
                        Text("Сколько думать", color = pal.ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 8.dp))
                        for ((k, v) in EFF) Row(Modifier.fillMaxWidth().bounceClick(scale = .97f) {
                            AiS.eff = k; ctx.getSharedPreferences("ai_chats", Context.MODE_PRIVATE).edit().putString("eff", k).apply(); sheet = ""
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            EffBars(pal, when (k) { "low" -> 1; "high" -> 3; else -> 2 })
                            Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(v.first, color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp); Text(v.second, color = pal.mut, fontSize = 13.sp) }
                            if (AiS.eff == k) Text("✓", color = pal.pink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else ModelsSheet(pal, ai) { st() }
                }
            }
        }
    }
}

@Composable
private fun EffBars(pal: Pal, n: Int) {
    Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        for (k in 0..2) Box(Modifier.width(4.dp).fillMaxHeight(.45f + k * .27f).clip(RoundedCornerShape(2.dp)).background(if (k < n) pal.ink else pal.line))
    }
}

@Composable
private fun ModelsSheet(pal: Pal, ai: LocalAi, refresh: () -> Unit) {
    val s = AiS.st ?: JSONObject()
    Text("Модель", color = pal.ink, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 8.dp))
    val ms = s.optJSONArray("models") ?: JSONArray()
    for (i in 0 until ms.length()) {
        val m = ms.optJSONObject(i) ?: continue
        val dl = AiS.dl?.takeIf { it.optString("id") == m.optString("id") }
        var sure by remember(m.optString("id")) { mutableStateOf(false) }
        CardBox(pal, Modifier.padding(bottom = 8.dp)) {
            Column {
                Row { Text(m.optString("name"), color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (s.optString("sel") == m.optString("id") && m.optBoolean("have")) Text("выбрана", color = pal.mint, fontSize = 12.sp) }
                Text("${m.optString("desc")} · ${mb(m.optLong("size"))}", color = pal.mut, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                if (dl != null) {
                    DlBar(pal, dl)
                    Btn(pal, "Остановить", Modifier.padding(top = 8.dp)) { ai.cancelDownload() }
                } else if (m.optBoolean("have")) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (s.optString("sel") != m.optString("id")) Btn(pal, "Выбрать", kind = 0) { ai.select(m.optString("id")); AiS.need = true; refresh() }
                    Btn(pal, if (sure) "Точно удалить?" else "Удалить", kind = 2) { if (!sure) sure = true else { ai.delete(m.optString("id")); sure = false } }
                } else Btn(pal, if (m.optLong("part") > 0) "Продолжить (${m.optLong("part") * 100 / maxOf(1L, m.optLong("size"))}%)" else "Скачать", kind = 0, enabled = AiS.dl == null) {
                    ai.download(m.optString("id")); AiS.dl = JSONObject().put("id", m.optString("id")).put("got", 0).put("total", 1)
                }
            }
        }
    }
    Text("Модель хранится только на этом телефоне, вопросы никуда не отправляются. Свободно: ${mb(s.optLong("free"))}." +
        (if (s.optString("backend").isNotEmpty()) " Сейчас считает: " + (if (s.optString("backend") == "GPU") "видеокарта" else "процессор") + "." else ""), color = pal.mut, fontSize = 12.sp)
}

@Composable
private fun DlBar(pal: Pal, dl: JSONObject) {
    val pc = (dl.optLong("got") * 100 / maxOf(1L, dl.optLong("total"))).toInt()
    val p by androidx.compose.animation.core.animateFloatAsState(pc / 100f, spring(stiffness = 100f), label = "dl")
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(pal.line)) {
        Box(Modifier.fillMaxWidth(p).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Brush.horizontalGradient(listOf(pal.pink, pal.pink2))))
    }
    Text("${mb(dl.optLong("got"))} из ${mb(dl.optLong("total"))} · $pc%", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hello(pal: Pal, ai: LocalAi, send: (String) -> Unit) {
    val s = AiS.st
    val mods = s?.optJSONArray("models")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } } ?: emptyList()
    val have = mods.any { it.optBoolean("have") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Orb(72.dp)
        Text("Чем помочь?", color = pal.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 18.dp))
        if (!have) {
            Text("Сначала скачай модель — дальше всё работает прямо на телефоне, без интернета.", color = pal.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            CardBox(pal) {
                Column {
                    val dl = AiS.dl
                    if (dl != null) { Text("Скачиваю ${mods.firstOrNull { it.optString("id") == dl.optString("id") }?.optString("name") ?: ""}…", color = pal.ink, fontWeight = FontWeight.Bold); Spacer(Modifier.height(8.dp)); DlBar(pal, dl); Btn(pal, "Остановить", Modifier.padding(top = 8.dp)) { ai.cancelDownload() } }
                    else {
                        for (z in mods) Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("${z.optString("name")} · ${mb(z.optLong("size"))}", color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(z.optString("desc"), color = pal.mut, fontSize = 12.sp) }
                            Btn(pal, if (z.optLong("part") > 0) "Продолжить" else "Скачать", kind = 0) { ai.download(z.optString("id")); AiS.dl = JSONObject().put("id", z.optString("id")).put("got", 0).put("total", 1) }
                        }
                        Text("Лучше по Wi-Fi. Вопросы никуда не отправляются.", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        } else {
            Text("Я работаю прямо на твоём телефоне — без интернета", color = pal.mut, fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, t) in listOf("Объясни теорему Пифагора", "Какие у меня завтра уроки?", "Помоги составить план сочинения", "Проверь ошибки в тексте").withIndex())
                    Box(Modifier.appear(i).bounceClick { send(t) }.clip(RoundedCornerShape(16.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text(t, color = pal.ink, fontSize = 14.sp)
                    }
            }
        }
    }
}

@Composable
private fun UserBubble(pal: Pal, m: AMsg) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)).background(pal.tonal).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(m.text, color = pal.ink, fontSize = 16.sp)
        }
    }
}

@Composable
private fun Answer(pal: Pal, ctx: Context, m: AMsg) {
    val (th, ans) = splitRaw(m)
    val live = !m.done
    Column {
        if (th.isNotEmpty()) {
            val thinking = live && ans.isEmpty()
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(thinking) { while (thinking) { delay(500); now = System.currentTimeMillis() } }
            val sec = maxOf(1L, ((if (m.tA > 0) m.tA else now) - m.t0) / 1000)
            Row(Modifier.bounceClick(scale = .97f) { m.open = !m.open }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (thinking) Orb(18.dp) else Text("✦", color = pal.mut, fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                ShimmerText(if (thinking) "Размышляю…" else "Размышлял $sec с", pal, thinking)
                Icon(if (m.open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = pal.mut, modifier = Modifier.size(18.dp))
            }
            AnimatedVisibility(m.open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Box(Modifier.padding(start = 6.dp, top = 4.dp, bottom = 8.dp).border(width = 0.dp, color = Color.Transparent).background(Color.Transparent)) {
                    Row { Box(Modifier.width(2.dp).heightIn(min = 20.dp).background(pal.line)); Text(th, color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(start = 10.dp)) }
                }
            }
        }
        if (ans.isNotEmpty()) Markdown(pal, ans)
        if (live && ans.isEmpty() && th.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) { Orb(22.dp); Spacer(Modifier.width(10.dp)); ShimmerText("Собираюсь с мыслями…", pal, true) }
        else if (live && ans.isNotEmpty()) Box(Modifier.padding(top = 6.dp)) { Orb(14.dp) }
        if (m.err.isNotEmpty()) Text(m.err, color = Color(0xFFFF8F7A), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        if (m.done && ans.isNotEmpty()) Text("⧉ Копировать", color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).bounceClick { copyText(ctx, ans); NativeHost.toast("Скопировано") })
    }
}

@Composable
private fun ShimmerText(t: String, pal: Pal, on: Boolean) {
    if (!on) { Text(t, color = pal.mut, fontSize = 14.sp); return }
    val inf = rememberInfiniteTransition(label = "st")
    val x by inf.animateFloat(-200f, 600f, infiniteRepeatable(tween(1400)), label = "x")
    Text(t, fontSize = 14.sp, style = TextStyle(brush = Brush.linearGradient(listOf(pal.mut, pal.ink, pal.mut), start = androidx.compose.ui.geometry.Offset(x, 0f), end = androidx.compose.ui.geometry.Offset(x + 200f, 0f))))
}

/** Markdown, который пишут маленькие модели: заголовки, списки, код, **жирный**, *курсив*, `код`. */
@Composable
fun Markdown(pal: Pal, src: String) {
    val parts = src.split("```")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((i, p) in parts.withIndex()) {
            if (i % 2 == 1) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x33000000)).horizontalScroll(rememberScrollState()).padding(12.dp)) {
                    Text(p.replace(Regex("^[\\w+-]*\\n"), "").trimEnd(), color = pal.ink, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                continue
            }
            val para = ArrayList<String>()
            @Composable fun flush() { if (para.isNotEmpty()) { Text(inl(pal, para.joinToString("\n")), color = pal.ink, fontSize = 16.sp, lineHeight = 23.sp); para.clear() } }
            for (ln in p.split("\n")) {
                val t = ln.trim()
                val h = Regex("^(#{1,4})\\s+(.*)").find(t)
                val ul = Regex("^[-*•]\\s+(.*)").find(t)
                val ol = Regex("^(\\d+)[.)]\\s+(.*)").find(t)
                when {
                    t.isEmpty() -> flush()
                    h != null -> { flush(); Text(inl(pal, h.groupValues[2]), color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) }
                    ul != null -> { flush(); Row { Text("•  ", color = pal.pink, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text(inl(pal, ul.groupValues[1]), color = pal.ink, fontSize = 16.sp, lineHeight = 23.sp) } }
                    ol != null -> { flush(); Row { Text("${ol.groupValues[1]}.  ", color = pal.pink, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text(inl(pal, ol.groupValues[2]), color = pal.ink, fontSize = 16.sp, lineHeight = 23.sp) } }
                    else -> para.add(t)
                }
            }
            flush()
        }
    }
}

private fun inl(pal: Pal, t: String): AnnotatedString = buildAnnotatedString {
    val re = Regex("`([^`\\n]+)`|\\*\\*([^*\\n]+)\\*\\*|\\*([^*\\n]+)\\*")
    var pos = 0
    for (m in re.findAll(t)) {
        append(t.substring(pos, m.range.first))
        when {
            m.groupValues[1].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x33000000), color = pal.mint)) { append(m.groupValues[1]) }
            m.groupValues[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(m.groupValues[2]) }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
        }
        pos = m.range.last + 1
    }
    append(t.substring(pos))
}

@Suppress("unused") private val unusedRS = RepeatMode.Reverse
