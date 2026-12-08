package kz.school.raspisanie8d

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private val MONS = arrayOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
private val KIND = mapOf("sor" to "СОР", "soch" to "СОЧ", "kr" to "Контрольная", "event" to "Событие", "holiday" to "Каникулы", "bday" to "ДР")
private val KIND_COL = mapOf("sor" to Color(0xFF879557), "soch" to Color(0xFF824240), "kr" to Color(0xFF96993B), "bday" to Color(0xFFB0558F), "holiday" to Color(0xFF557663))

private class Ach(val k: String, val e: String, val n: String, val d: String, val need: Int)
private val ACHS = listOf(
    Ach("no3", "🛡️", "Без троек", "Неделя без троек и двоек (хотя бы 2 оценки)", 1),
    Ach("perfect", "👑", "Отличник", "Неделя только на пятёрки (3+ оценки)", 1),
    Ach("attend", "📅", "Без пропусков", "Учебная неделя без пропусков", 1),
    Ach("sor", "🎯", "Снайпер", "СОР или СОЧ на 85% и выше", 1),
    Ach("streak", "🔥", "Серия", "3 недели подряд без троек", 3),
    Ach("helper", "🤝", "Помощник", "3 «спасибо» от одноклассников за помощь", 3),
    Ach("voter", "🗳️", "Активист", "Проголосовал в 5 опросах", 5),
    Ach("first", "🚀", "В классе", "Зашёл в раздел «Класс»", 1),
)

/** Данные раздела «Класс» с сервера (тот же /club/feed, что раньше брала страница). */
object Club {
    val feed = mutableStateOf<JSONObject?>(null)
    val err = mutableStateOf("")
    val busy = mutableStateOf(false)
    val hw = mutableStateListOf<JSONObject>()
    private var at = 0L
    private var hwAt = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("club_native", Context.MODE_PRIVATE)

    fun api(c: Context, path: String, body: JSONObject?, done: (JSONObject) -> Unit) =
        Gate.club(c, path, body?.toString()) { r -> done(r) }

    fun load(c: Context, force: Boolean) {
        if (feed.value == null) prefs(c).getString("feed", null)?.let { try { feed.value = JSONObject(it) } catch (_: Exception) {} }
        if (busy.value || (!force && System.currentTimeMillis() - at < 15000)) return
        busy.value = true
        api(c, "feed", null) { r ->
            busy.value = false; at = System.currentTimeMillis()
            if (r.optBoolean("ok")) {
                feed.value = r; err.value = ""
                prefs(c).edit().putString("feed", r.toString()).apply()
                pushStats(c, r.optJSONObject("me"))
            } else err.value = r.optString("error", "Ошибка")
        }
        if (force || System.currentTimeMillis() - hwAt > 60000) {
            val t = Calendar.getInstance()
            val from = NData.iso((t.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -3) })
            val to = NData.iso((t.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 10) })
            api(c, "hw?from=$from&to=$to", null) { r ->
                if (r.optBoolean("ok")) { hwAt = System.currentTimeMillis(); hw.clear(); r.optJSONArray("hw")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { hw.add(it) } } }
            }
        }
    }

    /** Ачивки считаются на телефоне по своим оценкам; на сервер уходят только значки и очки. */
    private fun pushStats(c: Context, me: JSONObject?) {
        val data = NData.load(c)
        if (!data.hasDays) return
        val a = computeAch(data, me)
        val key = "${a.points}|${a.got.joinToString(",")}"
        if (prefs(c).getString("st", "") == key) return
        api(c, "stats", JSONObject().put("ach", JSONArray(a.got)).put("points", a.points)) { r ->
            if (r.optBoolean("ok")) prefs(c).edit().putString("st", key).apply()
        }
    }

    fun toast(c: Context, t: String) = Toast.makeText(c, t, Toast.LENGTH_SHORT).show()

    /** Ответ сервера: при успехе — обновить, иначе показать ошибку. */
    fun after(c: Context, okText: String?): (JSONObject) -> Unit = { r ->
        if (r.optBoolean("ok")) { if (okText != null) toast(c, okText); load(c, true) } else toast(c, r.optString("error", "Не получилось"))
    }
}

private class AchRes(val c: Map<String, Int>, val got: List<String>, val points: Int)

private fun computeAch(data: NData, me: JSONObject?): AchRes {
    val c = HashMap<String, Int>()
    for (k in listOf("no3", "perfect", "attend", "sor", "streak")) c[k] = 0
    c["helper"] = me?.optInt("thanksGot") ?: 0; c["voter"] = me?.optInt("votes") ?: 0; c["first"] = if (me != null) 1 else 0
    val days = data.days
    if (days != null) {
        val now = Calendar.getInstance()
        val thisMon = NData.iso(monday(now))
        class W { val g = ArrayList<Int>(); var les = 0; var abs = 0 }
        val wk = HashMap<String, W>()
        for (k in days.keys()) {
            val d = parseIso(k) ?: continue
            val mon = NData.iso(monday(d))
            if (mon >= thisMon) continue
            val w = wk.getOrPut(mon) { W() }
            val a = days.optJSONObject(k)?.optJSONArray("lessons") ?: continue
            for (i in 0 until a.length()) {
                val l = a.optJSONObject(i) ?: continue
                w.les++
                val att = l.optString("att", "")
                if (att.isNotEmpty() && !Regex("присут|present|был", RegexOption.IGNORE_CASE).containsMatchIn(att)) w.abs++
                val mv = l.opt("mark")
                val v = when (mv) { is Number -> mv.toDouble(); is String -> mv.trim().toDoubleOrNull(); else -> null }
                if (v != null) {
                    val mx = l.optDouble("max").let { if (it.isNaN() || it <= 0) 10.0 else it }
                    w.g.add(NData.g10(if (mx != 10.0) v / mx * 10 else v))
                }
                for ((x, mx) in listOf(l.optDouble("sor") to l.optDouble("sorMax"), l.optDouble("soch") to l.optDouble("sochMax")))
                    if (!x.isNaN() && !mx.isNaN() && mx > 0 && x / mx >= .85) c["sor"] = c["sor"]!! + 1
            }
        }
        var run = 0
        for (mon in wk.keys.sorted()) {
            val w = wk[mon]!!
            val ok = w.g.size >= 2 && w.g.all { it >= 4 }
            if (ok) c["no3"] = c["no3"]!! + 1
            if (w.g.size >= 3 && w.g.all { it == 5 }) c["perfect"] = c["perfect"]!! + 1
            if (w.les >= 10 && w.abs == 0) c["attend"] = c["attend"]!! + 1
            run = if (ok) run + 1 else 0
            c["streak"] = maxOf(c["streak"]!!, run)
        }
    }
    val got = ACHS.filter { (c[it.k] ?: 0) >= it.need }.map { it.k }
    val points = c["no3"]!! * 10 + c["perfect"]!! * 20 + c["attend"]!! * 5 + c["sor"]!! * 8 + (if (c["streak"]!! >= 3) 30 else 0) +
        minOf(c["voter"]!!, 100) + got.size * 5
    return AchRes(c, got, points)
}

private fun monday(c: Calendar): Calendar = (c.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_MONTH, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
}

private fun parseIso(s: String): Calendar? = try {
    val p = s.split("-"); Calendar.getInstance().apply { clear(); set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
} catch (_: Exception) { null }

private fun today0(): Calendar = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
private fun daysTo(d: Calendar): Int = Math.round((d.timeInMillis - today0().timeInMillis) / 864e5).toInt()
private fun inDays(n: Int) = if (n == 0) "сегодня" else if (n == 1) "завтра" else "через " + plural(n, "день", "дня", "дней")

private class Hol(val big: String, val lab: String, val sub: String, val date: String?, val last: Boolean)

/** Сколько до каникул — по четвертям с сервера, из BilimClass или запасным датам. */
private fun holidayInfo(feed: JSONObject?, data: NData): Hol {
    val qs = ArrayList<NQuarter>()
    feed?.optJSONArray("quarters")?.let { a ->
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { x ->
            if (x.optString("start").isNotEmpty() && x.optString("end").isNotEmpty()) qs.add(NQuarter(x.optInt("n"), x.optString("start"), x.optString("end")))
        }
    }
    val q = (if (qs.isNotEmpty()) qs else data.quarters).sortedBy { it.start }
    val t = NData.iso(Calendar.getInstance())
    for (i in q.indices) {
        if (t < q[i].start) {
            val n = daysTo(parseIso(q[i].start)!!)
            return if (i > 0) Hol("$n", "Каникулы 🎉", "До учёбы " + inDays(n), null, false)
            else Hol("$n", "До начала учёбы", plural(n, "день", "дня", "дней").split(" ")[1], null, false)
        }
        if (t <= q[i].end) {
            val st = parseIso(q[i].end)!!.apply { add(Calendar.DAY_OF_MONTH, 1) }
            val n = daysTo(st); val last = i == q.size - 1
            return Hol("$n", if (last) "До летних каникул" else "До каникул",
                plural(n, "день", "дня", "дней").split(" ")[1] + if (last) " ☀️" else " · с ${st.get(Calendar.DAY_OF_MONTH)} ${MONS[st.get(Calendar.MONTH)]}",
                NData.iso(st), last)
        }
    }
    return Hol("☀️", "Лето!", "Учёба закончилась", null, false)
}

private class Item(val d: Calendar, val t: String, val k: String, val id: Int, val mine: Boolean, val ev: Boolean)

/** Какой диалог сейчас открыт. */
private sealed class Dlg {
    object None : Dlg()
    object Nick : Dlg()
    object Poll : Dlg()
    object Event : Dlg()
    class Report(val kind: String, val id: Int) : Dlg()
    class Ach(val text: String) : Dlg()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassScreen(pal: Pal, data: NData, ctx: Context) {
    val feed by Club.feed
    val err by Club.err
    val busy by Club.busy
    var dlg by remember { mutableStateOf<Dlg>(Dlg.None) }
    var sure by remember { mutableStateOf("") }
    var tick by remember { mutableLongStateOf(0L) }
    val shown by NativeHost.shown
    LaunchedEffect(shown) { Club.load(ctx, false) }
    val F = feed
    val me = F?.optJSONObject("me")
    val h0 = holidayInfo(F, data)
    val admin = F?.optBoolean("admin") == true
    val mod = F?.optBoolean("mod") == true

    val items = ArrayList<Item>()
    if (F != null) {
        F.optJSONArray("events")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { e ->
                parseIso(e.optString("date"))?.let { items.add(Item(it, e.optString("title"), e.optString("kind"), e.optInt("id"), e.optBoolean("mine"), true)) }
            }
        }
        F.optJSONArray("bdays")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { b ->
                val md = b.optString("md").split("-")
                if (md.size == 2) {
                    val n = today0(); val x = (n.clone() as Calendar).apply { set(Calendar.MONTH, md[0].toInt() - 1); set(Calendar.DAY_OF_MONTH, md[1].toInt()) }
                    if (x.before(n)) x.add(Calendar.YEAR, 1)
                    items.add(Item(x, if (b.optBoolean("me")) "Мой день рождения" else b.optString("nick"), "bday", 0, false, false))
                }
            }
        }
    }
    if (h0.date != null) parseIso(h0.date)?.let { items.add(Item(it, if (h0.last) "Летние каникулы" else "Начало каникул", "holiday", 0, false, false)) }
    items.sortBy { it.d.timeInMillis }
    val up = items.filter { daysTo(it.d) <= 120 }

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Header(pal, "Класс 8 «Д»") }
        item {
            Tile(pal, null, "Ассистент", "спроси или поручи что угодно", orb = true) { NativeHost.web("aiOpen()") }
        }
        item {
            HeroBox(pal) {
                val ink = heroInk(pal)
                Column {
                    Text(h0.lab, color = ink.copy(alpha = .8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(h0.big, color = ink, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold)
                    Text(h0.sub, color = ink.copy(alpha = .85f), fontSize = 14.sp)
                    val soon = up.filter { it.k != "holiday" }.take(3)
                    if (soon.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (x in soon) {
                            val n = daysTo(x.d)
                            val ic = if (x.k == "bday") "🎂" else if (x.k == "sor" || x.k == "soch") "📝" else "📌"
                            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(ink.copy(alpha = .14f)).padding(horizontal = 9.dp, vertical = 5.dp)) {
                                Text("$ic ${if (x.t.length > 18) x.t.take(17) + "…" else x.t} · ${if (n == 0) "сегодня" else "$n дн."}", color = ink, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        if (F == null) {
            item { Msg(pal, if (busy || err.isEmpty()) "Загружаю класс…" else "😕 $err", if (!busy && err.isNotEmpty()) "Повторить" else null) { Club.load(ctx, true) } }
            return@LazyColumn
        }
        if (admin || mod) item {
            val owner = F.optBoolean("owner")
            val maint = F.optJSONObject("maint")?.optBoolean("on") == true
            Tile(pal, if (!admin) "🛡" else if (owner) "👑" else "⭐",
                if (!admin) "Модерка" else if (owner) "Панель владельца" else "Админ-панель",
                if (!admin) "Мут в беседе, удаление чужих сообщений, опросов, ДЗ" else if (maint) "🛠 Сейчас техработы — приложение закрыто для всех" else "Люди, мут, бан, контент, каникулы, техработы",
            ) { NativeHost.web("admOpen()") }
        }
        item {
            val lc = F.optJSONObject("chat")
            val seen = ChatJob.prefs(ctx).getLong("seen", 0)
            val unread = lc != null && lc.optLong("id") > seen
            Tile(pal, "💬", "Беседа класса", if (lc != null) "${lc.optString("nick")}: ${lc.optString("text")}" else "Напиши первым 👋", badge = if (unread) "новое" else null) {
                NativeHost.web("chatOpen()")
            }
        }

        // свежая домашка класса
        item { Sec(pal, "📚 Домашка класса") }
        if (Club.hw.isEmpty()) item { Msg(pal, "Пока пусто. Сделал ДЗ? Открой «Уроки», нажми на предмет и выложи фото — класс увидит.", null) {} }
        else {
            class G(val subj: String, val date: String) { var n = 0; val who = ArrayList<String>() }
            val by = LinkedHashMap<String, G>()
            for (p in Club.hw) {
                val k = p.optString("date") + "|" + p.optString("skey")
                val g = by.getOrPut(k) { G(p.optString("subj"), p.optString("date")) }
                g.n++; val nk = p.optString("nick"); if (!g.who.contains(nk)) g.who.add(nk)
            }
            val gs = by.values.sortedBy { it.date }.take(8)
            for (g in gs) item {
                val d = parseIso(g.date)
                Row2(pal, d, g.subj, "📷 ${plural(g.n, "загрузка", "загрузки", "загрузок")} · ${g.who.take(3).joinToString(", ")}") {
                    NativeHost.web("hwOpen(${JSONObject.quote(g.subj)},${JSONObject.quote(g.date)},\"\")")
                }
            }
        }
        if (err.isNotEmpty()) item { Msg(pal, "📴 $err — показываю сохранённое.", "Обновить") { Club.load(ctx, true) } }

        // календарь
        item { Sec(pal, "Календарь", "＋ Событие") { dlg = Dlg.Event } }
        if (up.isEmpty()) item { Msg(pal, "Пока пусто. Добавь СОР, СОЧ или контрольную — увидит весь класс.", null) {} }
        for (x in up.take(25)) item {
            val n = daysTo(x.d)
            val canDel = x.mine || admin || mod
            CardBox(pal) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DateBox(pal, x.d)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(x.t, color = pal.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                            KIND[x.k]?.let {
                                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(KIND_COL[x.k] ?: pal.tonal).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                    Text(it, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(if (n == 0 && x.k == "bday") "🎉 сегодня!" else inDays(n), color = pal.mut, fontSize = 12.sp)
                        }
                    }
                    if (x.ev) {
                        val key = "ev${x.id}"
                        SmallBtn(pal, if (canDel) (if (sure == key) "Да?" else "✕") else "⋯") {
                            if (!canDel) dlg = Dlg.Report("event", x.id)
                            else if (sure != key) sure = key
                            else { sure = ""; Club.api(ctx, "event/del", JSONObject().put("id", x.id), Club.after(ctx, "Удалено")) }
                        }
                    }
                }
            }
        }

        // опросы
        item { Sec(pal, "Опросы", "＋ Опрос") { dlg = Dlg.Poll } }
        val polls = F.optJSONArray("polls") ?: JSONArray()
        if (polls.length() == 0) item { Msg(pal, "Опросов нет. Создай первый — например, куда пойти классом.", null) {} }
        for (pi in 0 until polls.length()) item {
            val p = polls.optJSONObject(pi) ?: return@item
            val id = p.optInt("id")
            val res = p.optJSONArray("counts")
            val tot = p.optInt("total")
            val my = if (p.has("my") && !p.isNull("my")) p.optInt("my") else -1
            val closed = p.optBoolean("closed")
            val canDel = p.optBoolean("mine") || admin || mod
            CardBox(pal) {
                Column {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(p.optString("q"), color = pal.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        val key = "pl$id"
                        SmallBtn(pal, if (canDel) (if (sure == key) "Да?" else "✕") else "⋯") {
                            if (!canDel) dlg = Dlg.Report("poll", id)
                            else if (sure != key) sure = key
                            else { sure = ""; Club.api(ctx, "poll/del", JSONObject().put("id", id), Club.after(ctx, "Удалено")) }
                        }
                    }
                    val opts = p.optJSONArray("opts") ?: JSONArray()
                    for (i in 0 until opts.length()) {
                        val n = res?.optInt(i) ?: 0
                        val pc = if (tot > 0 && res != null) Math.round(n * 100f / tot) else 0
                        Box(
                            Modifier.padding(top = 8.dp).fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp)).background(pal.card2)
                                .border(if (my == i) 2.dp else 1.dp, if (my == i) pal.pink else pal.line, RoundedCornerShape(12.dp))
                                .clickable(enabled = !closed) {
                                    Club.api(ctx, "poll/vote", JSONObject().put("id", id).put("opt", i)) { r ->
                                        if (!r.optBoolean("ok")) Club.toast(ctx, r.optString("error", "Не получилось")); Club.load(ctx, true)
                                    }
                                },
                        ) {
                            if (res != null) Box(Modifier.fillMaxWidth(pc / 100f).height(42.dp).background(pal.pink.copy(alpha = .28f)))
                            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text((if (my == i) "✓ " else "") + opts.optString(i), color = pal.ink, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (res != null) Text("$pc%", color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val end = Calendar.getInstance().apply { timeInMillis = p.optLong("ends") }
                    Text(
                        "${plural(tot, "голос", "голоса", "голосов")} · ${if (closed) "закрыт" else "до ${end.get(Calendar.DAY_OF_MONTH)} ${MONS[end.get(Calendar.MONTH)]}"} · анонимно" +
                            if (res == null) " · результаты после голоса" else "",
                        color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }

        // ачивки
        val A = computeAch(data, me)
        item { Sec(pal, "Ачивки · ${A.points} очк.") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 4) {
                for (a in ACHS) {
                    val v = A.c[a.k] ?: 0; val has = v >= a.need
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(14.dp))
                            .alpha(if (has) 1f else .45f).clickable { dlg = Dlg.Ach("${a.e} ${a.d}") }.padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(a.e, fontSize = 22.sp)
                        Text(a.n, color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (a.need > 1 && v < a.need) "$v/${a.need}" else if (v > 1) "×$v" else if (has) "есть" else "—", color = pal.mut, fontSize = 10.sp)
                    }
                }
            }
        }
        if (!data.hasDays) item { Text("Ачивки за оценки появятся, когда подключишь BilimClass.", color = pal.mut, fontSize = 12.sp) }

        // спасибо
        item { Sec(pal, "Спасибо за помощь") }
        item {
            CardBox(pal) {
                Column {
                    Text("Помог кто-то с домашкой? Скажи спасибо — ему засчитается в ачивку «Помощник». До 3 в день. Тебя благодарили: ${me?.optInt("thanksGot") ?: 0}",
                        color = pal.mut, fontSize = 13.sp)
                    val people = F.optJSONArray("people") ?: JSONArray()
                    val done = HashSet<String>(); me?.optJSONArray("thankedToday")?.let { for (i in 0 until it.length()) done.add(it.optString(i)) }
                    if (people.length() == 0) Text("Одноклассники появятся здесь, когда тоже откроют «Класс».", color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    else FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (i in 0 until people.length()) {
                            val p = people.optJSONObject(i) ?: continue
                            val pid = p.optString("pid"); val got = done.contains(pid)
                            Box(
                                Modifier.clip(RoundedCornerShape(10.dp)).background(if (got) pal.tonal else pal.card2).border(1.dp, pal.line, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !got) { Club.api(ctx, "thanks", JSONObject().put("pid", pid), Club.after(ctx, "🤝 Спасибо отправлено!")) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) { Text((if (got) "✓ " else "🤝 ") + p.optString("nick"), color = pal.ink, fontSize = 13.sp) }
                        }
                    }
                }
            }
        }

        // ник и уведомления
        item { Sec(pal, "Беседа и уведомления") }
        item {
            CardBox(pal) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Мой ник", color = pal.mut, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(me?.optString("nick") ?: "", color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        SmallBtn(pal, "✏️ Изменить") { dlg = Dlg.Nick }
                    }
                    val nst = remember(tick) { notifState(ctx) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🔔 На телефон", color = pal.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = nst == "on" || nst == "denied", onCheckedChange = { on ->
                            NativeHost.chatNotify(on); Club.toast(ctx, if (on) "🔔 Уведомления включены" else "Уведомления выключены"); tick++
                        }, colors = SwitchDefaults.colors(checkedTrackColor = pal.pink))
                    }
                    if (nst == "denied") Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Уведомления запрещены в настройках телефона", color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        SmallBtn(pal, "Открыть") { NativeHost.notifSettings() }
                    }
                    if (me?.optBoolean("hasTg") == true) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚡ Мгновенно в Telegram", color = pal.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = me?.optBoolean("tgNotify") == true, onCheckedChange = { on ->
                            Club.api(ctx, "notif", JSONObject().put("tg", on), Club.after(ctx, if (on) "⚡ Бот пришлёт сообщение — проверь Telegram" else "Telegram-уведомления выключены"))
                        }, colors = SwitchDefaults.colors(checkedTrackColor = pal.pink))
                    }
                }
            }
        }
        item {
            Text(
                (if (Push.active(ctx)) "⚡ На телефон приходит сразу. Если не приходят, когда приложение закрыто: Настройки телефона → Приложения → Расписание → включи «Автозапуск» и Батарея → «Нет ограничений»."
                else "На телефон пока приходит примерно раз в 15 минут.") +
                    "\nВидят только одобренные одноклассники. Оценки на сервер не отправляются. Опросы анонимные: голоса видны только числами.",
                color = pal.mut, fontSize = 12.sp,
            )
        }
    }

    // диалоги
    when (val d = dlg) {
        is Dlg.Nick -> TextDialog(pal, "Новый ник", me?.optString("nick") ?: "", 20,
            "2–20 символов: буквы, цифры, пробел, точка, _ и -. Менять можно раз в 10 минут.", { dlg = Dlg.None }) { v, done ->
            Club.api(ctx, "nick", JSONObject().put("nick", v)) { r -> if (r.optBoolean("ok")) { Club.toast(ctx, "Теперь ты ${r.optString("nick")}"); Club.load(ctx, true); dlg = Dlg.None }; done(r) }
        }
        is Dlg.Poll -> PollDialog(pal, ctx) { dlg = Dlg.None }
        is Dlg.Event -> EventDialog(pal, ctx) { dlg = Dlg.None }
        is Dlg.Report -> AlertDialog(
            onDismissRequest = { dlg = Dlg.None }, containerColor = pal.card2,
            title = { Text("Пожаловаться?", color = pal.ink) },
            text = { Text("Если тут оскорбления или что-то плохое — админ получит жалобу и удалит. После трёх жалоб скрывается само.", color = pal.mut) },
            confirmButton = { TextButton(onClick = { Club.api(ctx, "report", JSONObject().put("kind", d.kind).put("id", d.id), Club.after(ctx, "Жалоба отправлена")); dlg = Dlg.None }) { Text("Пожаловаться", color = pal.pink) } },
            dismissButton = { TextButton(onClick = { dlg = Dlg.None }) { Text("Отмена", color = pal.mut) } },
        )
        is Dlg.Ach -> AlertDialog(
            onDismissRequest = { dlg = Dlg.None }, containerColor = pal.card2,
            text = { Text(d.text, color = pal.ink, fontSize = 15.sp) },
            confirmButton = { TextButton(onClick = { dlg = Dlg.None }) { Text("Ок", color = pal.pink) } },
        )
        else -> {}
    }
}

private fun notifState(c: Context): String {
    if (!ChatJob.enabled(c)) return if (ChatJob.prefs(c).getBoolean("asked", false)) "off" else "new"
    return if (ChatJob.permitted(c)) "on" else "denied"
}

@Composable
private fun Tile(pal: Pal, emoji: String?, title: String, sub: String, orb: Boolean = false, badge: String? = null, onClick: () -> Unit) {
    CardBox(pal, Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (orb) Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.radialGradient(listOf(Color(0xFF2A1240), Color.Black))),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(30.dp).clip(CircleShape).background(Brush.sweepGradient(listOf(Color(0xFFFF4FA3), Color(0xFF8B5CF6), Color(0xFF38BDF8), Color(0xFF5FE0C0), Color(0xFFFF4FA3))))) }
            else Text(emoji ?: "", fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = pal.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(sub, color = pal.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (badge != null) Box(Modifier.clip(RoundedCornerShape(8.dp)).background(pal.pink).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text(badge, color = pal.on, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            } else if (orb) Box(Modifier.size(40.dp).clip(CircleShape).background(pal.ink), contentAlignment = Alignment.Center) {
                Text("↑", color = pal.bg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            } else Text("›", color = pal.mut, fontSize = 24.sp)
        }
    }
}

@Composable
private fun Sec(pal: Pal, t: String, btn: String? = null, onBtn: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t.uppercase(), color = pal.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (btn != null) SmallBtn(pal, btn, onBtn)
    }
}

@Composable
private fun SmallBtn(pal: Pal, t: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(pal.card2).border(1.dp, pal.line, RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) { Text(t, color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Msg(pal: Pal, t: String, btn: String?, onBtn: () -> Unit) {
    CardBox(pal) {
        Column {
            Text(t, color = pal.mut, fontSize = 14.sp)
            if (btn != null) Box(Modifier.padding(top = 10.dp)) { SmallBtn(pal, btn, onBtn) }
        }
    }
}

@Composable
private fun DateBox(pal: Pal, d: Calendar?) {
    Column(Modifier.width(46.dp).clip(RoundedCornerShape(12.dp)).background(pal.card2).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${d?.get(Calendar.DAY_OF_MONTH) ?: ""}", color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text(if (d != null) MONS[d.get(Calendar.MONTH)] else "", color = pal.mut, fontSize = 11.sp)
    }
}

@Composable
private fun Row2(pal: Pal, d: Calendar?, t: String, m: String, onClick: () -> Unit) {
    CardBox(pal, Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DateBox(pal, d)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t, color = pal.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(m, color = pal.mut, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Диалог с одним полем ввода. done(r) — ответ сервера (ошибка показывается под полем). */
@Composable
private fun TextDialog(pal: Pal, title: String, init: String, max: Int, hint: String, onClose: () -> Unit, onOk: (String, (JSONObject) -> Unit) -> Unit) {
    var v by remember { mutableStateOf(init) }
    var e by remember { mutableStateOf("") }
    var wait by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = pal.card2,
        title = { Text(title, color = pal.ink) },
        text = {
            Column {
                OutlinedTextField(v, { if (it.length <= max) v = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(hint, color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                if (e.isNotEmpty()) Text(e, color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(enabled = !wait, onClick = { wait = true; onOk(v) { r -> wait = false; if (!r.optBoolean("ok")) e = r.optString("error", "Не получилось") } }) { Text(if (wait) "…" else "Готово", color = pal.pink) } },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена", color = pal.mut) } },
    )
}

@Composable
private fun PollDialog(pal: Pal, ctx: Context, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val opts = remember { mutableStateListOf("", "", "") }
    var days by remember { mutableIntStateOf(3) }
    var e by remember { mutableStateOf("") }
    var wait by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = pal.card2,
        title = { Text("Новый опрос", color = pal.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(q, { if (it.length <= 140) q = it }, placeholder = { Text("Вопрос, например: Куда идём классом?") }, modifier = Modifier.fillMaxWidth())
                for (i in opts.indices) OutlinedTextField(opts[i], { if (it.length <= 50) opts[i] = it }, singleLine = true,
                    placeholder = { Text("Вариант ${i + 1}" + if (i >= 2) " (можно пусто)" else "") }, modifier = Modifier.fillMaxWidth())
                if (opts.size < 6) SmallBtn(pal, "＋ Вариант") { opts.add("") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Открыт", color = pal.mut, fontSize = 13.sp)
                    for (n in listOf(1, 3, 7)) SmallBtn(pal, (if (days == n) "✓ " else "") + plural(n, "день", "дня", "дней")) { days = n }
                }
                if (e.isNotEmpty()) Text(e, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !wait, onClick = {
                wait = true
                Club.api(ctx, "poll/new", JSONObject().put("q", q).put("opts", JSONArray(opts.toList())).put("days", days)) { r ->
                    wait = false
                    if (r.optBoolean("ok")) { Club.load(ctx, true); onClose() } else e = r.optString("error", "Не получилось")
                }
            }) { Text(if (wait) "…" else "Готово", color = pal.pink) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена", color = pal.mut) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventDialog(pal: Pal, ctx: Context, onClose: () -> Unit) {
    var kind by remember { mutableStateOf("sor") }
    var t by remember { mutableStateOf("СОР по ") }
    var date by remember { mutableStateOf(Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1) }) }
    var e by remember { mutableStateOf("") }
    var wait by remember { mutableStateOf(false) }
    val pre = mapOf("sor" to "СОР по ", "soch" to "СОЧ по ", "kr" to "Контрольная по ", "event" to "")
    AlertDialog(
        onDismissRequest = onClose, containerColor = pal.card2,
        title = { Text("Событие в календарь", color = pal.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((k, n) in listOf("sor" to "СОР", "soch" to "СОЧ", "kr" to "Контрольная", "event" to "Другое")) SmallBtn(pal, (if (kind == k) "✓ " else "") + n) {
                        if (t.isEmpty() || pre.values.any { it.isNotEmpty() && t == it }) t = pre[k] ?: ""
                        kind = k
                    }
                }
                OutlinedTextField(t, { if (it.length <= 80) t = it }, singleLine = true, placeholder = { Text("Например: СОР по алгебре") }, modifier = Modifier.fillMaxWidth())
                SmallBtn(pal, "📅 ${date.get(Calendar.DAY_OF_MONTH)} ${MON[date.get(Calendar.MONTH)]} ${date.get(Calendar.YEAR)} — изменить") {
                    android.app.DatePickerDialog(ctx, { _, y, m, dd -> date = Calendar.getInstance().apply { set(y, m, dd) } },
                        date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate = System.currentTimeMillis() - 1000 }.show()
                }
                if (e.isNotEmpty()) Text(e, color = Color(0xFFFF6B6B), fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !wait, onClick = {
                wait = true
                Club.api(ctx, "event/new", JSONObject().put("kind", kind).put("title", t).put("date", NData.iso(date))) { r ->
                    wait = false
                    if (r.optBoolean("ok")) { Club.load(ctx, true); onClose() } else e = r.optString("error", "Не получилось")
                }
            }) { Text(if (wait) "…" else "Готово", color = pal.pink) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена", color = pal.mut) } },
    )
}
