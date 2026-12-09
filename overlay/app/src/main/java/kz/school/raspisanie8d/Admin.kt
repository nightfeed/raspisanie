package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val ST = mapOf("approved" to ("✅" to "одобрен"), "pending" to ("⏳" to "ждёт"), "banned" to ("⛔" to "бан"), "new" to ("🆕" to "не дошёл до бота"))
private fun ago(t: Long): String { if (t <= 0) return "давно"; val m = Math.round((System.currentTimeMillis() - t) / 60000.0)
    return if (m < 2) "сейчас" else if (m < 60) "$m мин назад" else if (m < 1440) "${Math.round(m / 60.0)} ч назад" else "${Math.round(m / 1440.0)} дн назад" }
private fun roleOf(u: JSONObject) = u.optString("role").ifEmpty { if (u.optBoolean("owner")) "owner" else if (u.optBoolean("admin")) "admin" else if (u.optBoolean("mod")) "mod" else "" }
private fun roleB(u: JSONObject) = when (roleOf(u)) { "owner" -> " 👑"; "coowner" -> " 💎"; "admin" -> " ⭐"; "mod" -> " 🛡"; else -> "" }
private fun arr(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }
private fun ddot(iso: String) = iso.split("-").reversed().joinToString(".")

/** Кто я в классе: 4 — владелец, 3 — совладелец, 2 — админ, 1 — модер. */
fun myRank(): Int {
    val f = Club.feed.value ?: return 0
    val r = f.optString("role").ifEmpty { if (f.optBoolean("admin")) "admin" else if (f.optBoolean("mod")) "mod" else "" }
    return RK[r] ?: 0
}

/** Админ-панель (или модерка). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminScreen(pal: Pal, ctx: Context) {
    val scope = rememberCoroutineScope()
    val f = Club.feed.value
    val md = f != null && f.optBoolean("mod") && !f.optBoolean("admin")
    val owner = f?.optBoolean("owner") == true
    var tab by remember { mutableStateOf(if (md) "ppl" else "sum") }
    var stats by remember { mutableStateOf<JSONObject?>(null) }
    var users by remember { mutableStateOf<List<JSONObject>?>(null) }
    var content by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var flt by remember { mutableStateOf("all") }
    var q by remember { mutableStateOf("") }
    var ct by remember { mutableStateOf("msgs") }
    var sel by remember { mutableStateOf<JSONObject?>(null) }
    val roles = remember { mutableStateListOf<JSONObject>() }
    LaunchedEffect(tab, reload) {
        err = ""
        val path = when (tab) { "ppl" -> "admin/users"; "cnt" -> "admin/content"; else -> "admin/stats" }
        val r = api(ctx, path)
        if (!r.optBoolean("ok")) { err = r.optString("error", "Ошибка"); return@LaunchedEffect }
        when (tab) { "ppl" -> users = arr(r.optJSONArray("users")); "cnt" -> content = r; else -> stats = r }
        if (tab == "sum" && users == null) { val u = api(ctx, "admin/users"); if (u.optBoolean("ok")) users = arr(u.optJSONArray("users")) }
    }
    LaunchedEffect(Unit) {
        if (md) return@LaunchedEffect
        val r = api(ctx, "admin/roles")
        if (r.optBoolean("ok")) { People.setTags(r.optJSONArray("list"), r.optInt("v")); roles.clear(); roles.addAll(arr(r.optJSONArray("list")).map { JSONObject(it.toString()) }) }
    }
    fun done(r: JSONObject, msg: String) {
        if (!r.optBoolean("ok")) { NativeHost.toast(r.optString("error", "Не получилось")); return }
        NativeHost.toast(msg); reload++
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(pal, if (md) "🛡 Модерка" else if (owner) "👑 Панель владельца" else "⭐ Админ-панель", if (md) "мут и удаление чужого" else "видишь только ты", { NativeHost.close(Ov.Admin) })
        val tabs = (if (md) listOf("ppl" to "👥 Люди", "cnt" to "🗂 Контент") else listOf("sum" to "📊 Сводка", "ppl" to "👥 Люди", "cnt" to "🗂 Контент", "set" to "⚙️ Опции"))
        Row(Modifier.padding(horizontal = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((k, n) in tabs) SmallBtn(pal, n, on = tab == k) { tab = k }
        }
        AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "adm", modifier = Modifier.weight(1f)) { t ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (err.isNotEmpty()) { item { Msg(pal, "😕 $err", "Повторить") { reload++ } }; return@LazyColumn }
                when (t) {
                    "sum" -> {
                        val s = stats
                        if (s == null) { item { Shimmer(pal, Modifier.fillMaxWidth().height(160.dp)) }; return@LazyColumn }
                        val mt = s.optJSONObject("maint") ?: JSONObject()
                        item {
                            var txt by remember(s) { mutableStateOf(mt.optString("text")) }
                            var sure by remember(s) { mutableStateOf(false) }
                            val on = mt.optBoolean("on")
                            CardBox(pal) {
                                Column {
                                    Text(if (on) "🛠 Приложение закрыто на техработы" else "🟢 Приложение работает для всех", color = pal.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                    Text(if (on) "Сейчас оно открывается только у админов. Остальные видят экран «Технические работы»." else "Можно закрыть его для всех, кроме тебя, пока что-то чинишь.", color = pal.mut, fontSize = 13.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Field(pal, txt, { txt = it }, "Причина — её увидят все. Например: «Чиню беседу, вернусь через час»", single = false, max = 300)
                                    Spacer(Modifier.height(8.dp))
                                    if (on) { Btn(pal, "💾 Обновить причину", Modifier.fillMaxWidth()) { scope.launch { done(api(ctx, "admin/maint", JSONObject().put("on", true).put("text", txt)), "💾 Причина обновлена") } }; Spacer(Modifier.height(8.dp)) }
                                    Btn(pal, if (on) "✅ Открыть приложение для всех" else if (sure) "Точно закрыть для всех? Нажми ещё раз" else "🛠 Закрыть на техработы", Modifier.fillMaxWidth(), kind = if (on) 0 else 2) {
                                        if (!on && !sure) { sure = true; return@Btn }
                                        scope.launch { done(api(ctx, "admin/maint", JSONObject().put("on", !on).put("text", txt)), if (!on) "🛠 Приложение закрыто для всех, кроме тебя" else "✅ Приложение снова открыто") }
                                    }
                                    Text("Если приложение не откроется даже у тебя: в боте /maint off.", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                                }
                            }
                        }
                        item {
                            val mb = "%.1f".format(s.optLong("mediaBytes") / 1e6)
                            val cells = listOf(Triple("👥", s.optInt("activeDay"), "заходили за сутки"), Triple("💬", s.optInt("msgsDay"), "сообщений за сутки"), Triple("🗂", s.optInt("msgs"), "сообщений всего"),
                                Triple("🗳", s.optInt("polls"), "опросов"), Triple("📅", s.optInt("events"), "событий"), Triple("📎", s.optInt("media"), "файлов · $mb МБ"))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (row in cells.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for ((i, c) in row.withIndex()) Column(Modifier.weight(1f).appear(i).clip(RoundedCornerShape(14.dp)).background(pal.card).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(c.first, fontSize = 20.sp); CountUp(c.second, pal); Text(c.third, color = pal.mut, fontSize = 11.sp, maxLines = 2)
                                    }
                                }
                            }
                        }
                        val pend = (users ?: emptyList()).count { it.optString("status") == "pending" }
                        if (pend > 0) item { Btn(pal, "⏳ Ждут одобрения: $pend — открыть список", Modifier.fillMaxWidth(), kind = 0) { flt = "pending"; tab = "ppl" } }
                    }
                    "ppl" -> {
                        val us = users
                        if (us == null) { item { Shimmer(pal, Modifier.fillMaxWidth().height(160.dp)) }; return@LazyColumn }
                        val now = System.currentTimeMillis()
                        item {
                            Column {
                                Field(pal, q, { q = it }, if (md) "Поиск по нику" else "Поиск по нику или модели", caps = false)
                                val cnt = mapOf("all" to us.size, "pending" to us.count { it.optString("status") == "pending" }, "muted" to us.count { it.optLong("mute") > now }, "banned" to us.count { it.optString("status") == "banned" })
                                Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for ((k, n) in (if (md) listOf("all" to "Все", "muted" to "В муте") else listOf("all" to "Все", "pending" to "Ждут", "muted" to "В муте", "banned" to "Бан")))
                                        SmallBtn(pal, "$n ${cnt[k]}", on = flt == k) { flt = k }
                                }
                            }
                        }
                        val ql = q.lowercase()
                        val list = us.filter { u -> (flt == "all" || (if (flt == "muted") u.optLong("mute") > now else u.optString("status") == flt)) &&
                            (ql.isEmpty() || u.optString("nick").lowercase().contains(ql) || u.optString("model").lowercase().contains(ql)) }
                        if (list.isEmpty()) item { Msg(pal, "Никого не нашлось") }
                        for ((i, u) in list.withIndex()) item {
                            Row(Modifier.fillMaxWidth().appear(i).bounceClick(scale = .97f) { sel = u }.clip(RoundedCornerShape(14.dp)).background(pal.card).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(u.optString("nick"), null, 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(u.optString("nick").ifEmpty { "—" } + roleB(u), color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                                    val st = ST[u.optString("status")] ?: ("" to u.optString("status"))
                                    Text("${st.first} ${st.second}${if (u.optLong("mute") > now) " · 🔇 мут" else ""} · ${if (u.optLong("seen") > 0) "был " + ago(u.optLong("seen")) else "не заходил в «Класс»"} · 💬${u.optInt("msgs")}",
                                        color = pal.mut, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("›", color = pal.mut, fontSize = 22.sp)
                            }
                        }
                    }
                    "cnt" -> {
                        val c = content
                        if (c == null) { item { Shimmer(pal, Modifier.fillMaxWidth().height(160.dp)) }; return@LazyColumn }
                        item {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for ((k, n) in listOf("msgs" to "💬 Сообщения ${arr(c.optJSONArray("msgs")).size}", "hw" to "📚 ДЗ ${arr(c.optJSONArray("hw")).size}",
                                    "polls" to "🗳 Опросы ${arr(c.optJSONArray("polls")).size}", "events" to "📅 События ${arr(c.optJSONArray("events")).size}")) SmallBtn(pal, n, on = ct == k) { ct = k }
                            }
                        }
                        val rows: List<Triple<Pair<String, Int>, Pair<String, String>, Pair<Int, Boolean>>> = when (ct) {
                            "msgs" -> arr(c.optJSONArray("msgs")).map { m -> Triple("msg" to m.optInt("id"), m.optString("text").ifEmpty { "—" } to "${m.optString("nick")} · ${dayLbl(m.optLong("at"))} ${hm(m.optLong("at"))}", m.optInt("rep") to m.optBoolean("lock")) }
                            "hw" -> arr(c.optJSONArray("hw")).map { x -> Triple("hw" to x.optInt("id"), "📚 ${x.optString("subj")}${if (x.optString("text").isNotEmpty()) " — " + x.optString("text") else ""}" to "${x.optString("nick")} · на ${ddot(x.optString("date"))} · 📷 ${x.optInt("photos")}", x.optInt("rep") to x.optBoolean("lock")) }
                            "polls" -> arr(c.optJSONArray("polls")).map { p -> Triple("poll" to p.optInt("id"), p.optString("q") to "от ${p.optString("by")} · голосов ${p.optInt("votes")} · ${if (p.optLong("ends") < System.currentTimeMillis()) "закрыт" else "идёт"}", p.optInt("rep") to p.optBoolean("lock")) }
                            else -> arr(c.optJSONArray("events")).map { e -> Triple("event" to e.optInt("id"), e.optString("title") to "${ddot(e.optString("date"))} · от ${e.optString("by")}", e.optInt("rep") to e.optBoolean("lock")) }
                        }
                        if (rows.isEmpty()) item { Msg(pal, "Пусто") }
                        for ((i, r) in rows.withIndex()) item {
                            var sure by remember { mutableStateOf(false) }
                            Row(Modifier.fillMaxWidth().appear(i).clip(RoundedCornerShape(14.dp)).background(pal.card).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.second.first, color = pal.ink, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    Text(r.second.second, color = pal.mut, fontSize = 12.sp, maxLines = 1)
                                }
                                if (r.third.first > 0) Text("🚩${r.third.first}", color = Color(0xFFFF6B6B), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
                                if (r.third.second) Text("🔒", fontSize = 16.sp) else SmallBtn(pal, if (sure) "Да?" else "🗑") {
                                    if (!sure) { sure = true; return@SmallBtn }
                                    scope.launch { val x = api(ctx, "admin/del", JSONObject().put("kind", r.first.first).put("id", r.first.second)); if (x.optBoolean("ok")) { NativeHost.toast("Удалено"); reload++ } else NativeHost.toast(x.optString("error", "Не получилось")) }
                                }
                            }
                        }
                    }
                    "set" -> {
                        val s = stats ?: JSONObject()
                        if (owner || f?.optString("role") == "coowner") {
                            item { Sec(pal, "🏷 Свои роли") }
                            item {
                                CardBox(pal) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Плашка у ника в беседе — придумай любые. Выдают ты и админы: беседа → шапка → выбери человека.", color = pal.mut, fontSize = 13.sp)
                                        if (roles.isEmpty()) Text("Пока ни одной роли.", color = pal.mut, fontSize = 13.sp)
                                        for ((i, rl) in roles.toList().withIndex()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            var e by remember(rl) { mutableStateOf(rl.optString("emoji")) }
                                            var n by remember(rl) { mutableStateOf(rl.optString("name")) }
                                            Field(pal, e, { e = it; rl.put("emoji", it) }, "😎", Modifier.width(64.dp), max = 8)
                                            Field(pal, n, { n = it; rl.put("name", it) }, "Название", Modifier.weight(1f), max = 24)
                                            Box(Modifier.size(30.dp).bounceClick {
                                                val C = listOf("#ff5c8a", "#ffb340", "#3ddc84", "#6ea8ff", "#b38cff", "#00d1c1", "#9b8cff")
                                                val cur = C.indexOf(rl.optString("color")); rl.put("color", C[(cur + 1) % C.size]); roles[i] = JSONObject(rl.toString())
                                            }.clip(CircleShape).background(People.col(rl.optString("color"))))
                                            SmallBtn(pal, "✕") { roles.removeAt(i); NativeHost.toast("Не забудь сохранить") }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Btn(pal, "＋ Роль", Modifier.weight(1f)) { val C = listOf("#ff5c8a", "#ffb340", "#3ddc84", "#6ea8ff", "#b38cff", "#00d1c1"); roles.add(JSONObject().put("id", "").put("emoji", "").put("name", "").put("color", C[roles.size % C.size])) }
                                            Btn(pal, "💾 Сохранить", Modifier.weight(1f), kind = 0) {
                                                scope.launch {
                                                    val r = api(ctx, "admin/roles", JSONObject().put("list", JSONArray(roles.filter { it.optString("name").isNotBlank() })))
                                                    if (r.optBoolean("ok")) { roles.clear(); roles.addAll(arr(r.optJSONArray("list"))); People.setTags(r.optJSONArray("list"), r.optInt("v")); NativeHost.toast("🏷 Роли сохранены") } else NativeHost.toast(r.optString("error", "Не получилось"))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Sec(pal, "Четверти и каникулы") }
                        item {
                            val qs = s.optJSONArray("quarters")
                            val src = if (qs != null) arr(qs).map { NQuarter(0, it.optString("start"), it.optString("end")) } else NData.load(ctx).quarters
                            val starts = remember(s) { mutableStateListOf<String>().apply { for (i in 0..3) add(src.getOrNull(i)?.start ?: "") } }
                            val ends = remember(s) { mutableStateListOf<String>().apply { for (i in 0..3) add(src.getOrNull(i)?.end ?: "") } }
                            CardBox(pal) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text((if (qs != null) "Сейчас у всех стоят даты, которые задал ты." else "Сейчас даты берутся из BilimClass. Поменяешь их здесь — поменяются у всего класса.") + " Формат: ГГГГ-ММ-ДД.", color = pal.mut, fontSize = 13.sp)
                                    for (i in 0..3) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${i + 1} ч.", color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.width(34.dp))
                                        Field(pal, starts[i], { starts[i] = it }, "начало", Modifier.weight(1f), max = 10, caps = false)
                                        Field(pal, ends[i], { ends[i] = it }, "конец", Modifier.weight(1f), max = 10, caps = false)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (qs != null) Btn(pal, "Как в BilimClass", Modifier.weight(1f)) { scope.launch { done(api(ctx, "admin/quarters", JSONObject().put("quarters", JSONObject.NULL)), "Даты снова из BilimClass") } }
                                        Btn(pal, "Сохранить", Modifier.weight(1f), kind = 0) {
                                            val a = JSONArray(); for (i in 0..3) a.put(JSONObject().put("start", starts[i].trim()).put("end", ends[i].trim()))
                                            scope.launch { done(api(ctx, "admin/quarters", JSONObject().put("quarters", a)), "✅ Даты сохранены для всего класса") }
                                        }
                                    }
                                }
                            }
                        }
                        item { Sec(pal, "Закреп и объявление") }
                        item {
                            val pin = s.optJSONObject("pin") ?: JSONObject()
                            var txt by remember(s) { mutableStateOf(pin.optString("text")) }
                            var tg by remember(s) { mutableStateOf(false) }
                            CardBox(pal) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val pm = s.optString("pinmode").ifEmpty { "admins" }
                                    if (owner) {
                                        Text("Кто может закреплять", color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            for ((k, l) in listOf("owner" to "👑 Только я", "admins" to "⭐ Я и админы", "all" to "👥 Все")) SmallBtn(pal, l, on = pm == k) {
                                                scope.launch { val r = api(ctx, "admin/pinmode", JSONObject().put("mode", k)); done(r, mapOf("owner" to "👑 Закреплять можешь только ты", "admins" to "⭐ Закреплять можете ты и админы", "all" to "👥 Закреплять могут все")[r.optString("pinmode")] ?: "Готово") }
                                            }
                                        }
                                    } else if (pm == "owner") Text("🔒 Владелец закрыл закреп и объявления — сейчас их может делать только он.", color = pal.mut, fontSize = 13.sp)
                                    Field(pal, txt, { txt = it }, "Текст закрепа вверху беседы", single = false, max = 400, minLines = 3)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Разослать всем в Telegram", color = pal.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                        Checkbox(tg, { tg = it }, colors = CheckboxDefaults.colors(checkedColor = pal.pink))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (pin.optString("text").isNotEmpty()) Btn(pal, "Открепить", Modifier.weight(1f)) { scope.launch { done(api(ctx, "admin/pin", JSONObject().put("text", "").put("tg", false)), "Откреплено") } }
                                        Btn(pal, "📌 Закрепить", Modifier.weight(1f), kind = 0) {
                                            scope.launch { val r = api(ctx, "admin/pin", JSONObject().put("text", txt).put("tg", tg))
                                                if (r.optBoolean("ok") || r.optString("error").contains("закреп сохранён")) { NativeHost.toast(if (r.optInt("sent") > 0) "📌 Закреплено и отправлено ${r.optInt("sent")} в Telegram" else "📌 Закреплено"); reload++ } else NativeHost.toast(r.optString("error", "Не получилось")) }
                                        }
                                    }
                                }
                            }
                        }
                        item { Sec(pal, "Файлы беседы · ${"%.1f".format(s.optLong("mediaBytes") / 1e6)} МБ") }
                        item {
                            var sure by remember { mutableStateOf(0) }
                            CardBox(pal) {
                                Column {
                                    val kr = mapOf("photo" to "📷 фото", "gif" to "🎞 gif", "voice" to "🎤 голосовые", "video" to "🎬 видео")
                                    Text("Бесплатно в базе Cloudflare D1 помещается 5 ГБ. " + arr(s.optJSONArray("byKind")).joinToString(" · ") { (kr[it.optString("kind")] ?: it.optString("kind")) + ": " + it.optInt("n") }, color = pal.mut, fontSize = 13.sp)
                                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        for (d in listOf(90, 30)) Btn(pal, if (sure == d) "Точно? Ещё раз" else "Старше $d дн.", Modifier.weight(1f)) {
                                            if (sure != d) { sure = d; return@Btn }
                                            scope.launch { val r = api(ctx, "admin/cleanup", JSONObject().put("days", d)); NativeHost.toast(r.optString("info").ifEmpty { r.optString("error", "Готово") }); sure = 0; reload++ }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            val ps = s.optJSONObject("push") ?: JSONObject()
                            Msg(pal, "Мгновенные пуши: " + if (ps.optBoolean("sa") && ps.optBoolean("app")) "✅ подключены. Телефонов с пушами: ${ps.optInt("n")}." else "${if (ps.optBoolean("app")) "✅" else "❌"} google-services.json · ${if (ps.optBoolean("sa")) "✅" else "❌"} ключ сервисного аккаунта. Пришли недостающий файл из Firebase боту в Telegram.")
                        }
                        item { Msg(pal, "GIF-поиск: " + if (s.optBoolean("giphy")) "✅ подключён." else "❌ не подключён. Возьми бесплатный ключ на developers.giphy.com и добавь в Cloudflare переменную GIPHY_KEY.") }
                    }
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding())
    }
    sel?.let { u -> UserModal(pal, ctx, u, md, { sel = null }) { sel = null; reload++ } }
}

/** Человек в админке/модерке (или из беседы): мут, роли, звания, бан… */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserModal(pal: Pal, ctx: Context, u: JSONObject, md: Boolean, onClose: () -> Unit, after: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(if (u.optBoolean("muteNow")) "mute" else "") }
    var reason by remember { mutableStateOf("") }
    var nick by remember { mutableStateOf(u.optString("nick")) }
    var sure by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val muted = u.optLong("mute") > now
    val self = u.optBoolean("me")
    val rk = RK[roleOf(u)] ?: 0
    val mine = myRank()
    fun body(act: String) = JSONObject().put("hwid", u.optString("hwid")).put("msg", u.optInt("msg")).put("act", act)
    fun run(path: String, b: JSONObject, ok: String) {
        scope.launch {
            val r = api(ctx, path, b)
            if (!r.optBoolean("ok")) { err = r.optString("error", "Не получилось"); return@launch }
            NativeHost.toast(r.optString("info").ifEmpty { ok }); NativeHost.haptic(); after()
        }
    }
    Modal(pal, onClose) {
        SheetTitle(pal, u.optString("nick") + roleB(u))
        val st = ST[u.optString("status")]
        val lines = ArrayList<String>()
        if (!md && st != null) lines.add("${st.first} ${st.second}")
        if (muted) lines.add("🔇 мут до ${hm(u.optLong("mute"))}")
        if (!md && u.optString("model").isNotEmpty()) lines.add("📱 ${u.optString("model")}")
        u.optJSONObject("tg")?.let { tg -> if (!md) lines.add("✈️ " + (tg.optString("user").takeIf { it.isNotEmpty() }?.let { "@$it" } ?: tg.optString("name"))) }
        if (u.has("msgs")) lines.add("💬 ${u.optString("msgs")} сообщ. · 🗳 ${u.optString("polls")} опрос. · ${if (u.optLong("seen") > 0) "был " + ago(u.optLong("seen")) else "давно не заходил"}")
        Text(lines.joinToString("\n"), color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        if (err.isNotEmpty()) Text(err, color = Color(0xFFFF6B6B), fontSize = 13.sp)
        // роли (плашки) — админам и выше
        if (!md && mine >= 2 && (self || rk < mine) && People.tags.isNotEmpty()) {
            Text("🏷 Роль", color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((id, t) in People.tags) SmallBtn(pal, "${t.optString("emoji")} ${t.optString("name")}", on = u.opt("tag") == id) { run("admin/tag", JSONObject().put("hwid", u.optString("hwid")).put("msg", u.optInt("msg")).put("tag", id), "🏷 Роль выдана") }
                SmallBtn(pal, "✕ Убрать роль") { run("admin/tag", JSONObject().put("hwid", u.optString("hwid")).put("msg", u.optInt("msg")).put("tag", ""), "Роль снята") }
            }
        }
        Spacer(Modifier.height(10.dp))
        when (mode) {
            "mute" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Field(pal, reason, { reason = it }, "Причина (необязательно)", max = 80)
                for ((n, l) in listOf(15 to "15 минут", 60 to "1 час", 1440 to "1 день", 10080 to "7 дней", 5256000 to "Навсегда"))
                    Btn(pal, l, Modifier.fillMaxWidth()) { run("admin/user", body("mute").put("mins", n).put("reason", reason), "🔇 Замучен") }
            }
            "nick" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Field(pal, nick, { nick = it }, "Ник", max = 20, caps = false)
                Btn(pal, "Сохранить ник", Modifier.fillMaxWidth(), kind = 0) { run("admin/user", body("nick").put("nick", nick), "Ник изменён") }
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (u.optString("hwid").isNotEmpty()) Btn(pal, "👤 Профиль", Modifier.fillMaxWidth()) { onClose(); NativeHost.open(Ov.Card("?pid=" + enc(u.optString("hwid")))) }
                if (self) Text("Это ты 🙂", color = pal.mut, fontSize = 13.sp)
                else if (md) {
                    if (rk > 0) Text("Это ${if (rk == 4) "владелец" else if (rk == 3) "совладелец" else if (rk == 2) "админ" else "тоже модер"} — мутить нельзя", color = pal.mut, fontSize = 13.sp)
                    else if (muted) Btn(pal, "🔊 Снять мут", Modifier.fillMaxWidth()) { run("admin/user", body("unmute"), "🔊 Мут снят") }
                    else Btn(pal, "🔇 Замутить в беседе", Modifier.fillMaxWidth()) { mode = "mute" }
                } else if (rk >= mine) Text(if (rk == 4) "Это владелец 👑 — им управлять нельзя" else if (rk == 3) "Это совладелец 💎 — трогать его может только владелец" else "Это тоже админ ⭐ — трогать его могут совладельцы и владелец", color = pal.mut, fontSize = 13.sp)
                else {
                    val stt = u.optString("status")
                    if (stt == "pending" || stt == "new") Btn(pal, "✅ Одобрить", Modifier.fillMaxWidth(), kind = 0) { run("admin/user", body("approve"), "✅ Одобрен") }
                    if (u.optString("hwid").isNotEmpty()) Btn(pal, "✏️ Поменять ник", Modifier.fillMaxWidth()) { mode = "nick" }
                    if (stt == "approved") Btn(pal, if (u.optBoolean("tagBan")) "✅ Разрешить ставить роли" else "🚫 Запретить ставить роли", Modifier.fillMaxWidth()) {
                        val on = !u.optBoolean("tagBan"); run("admin/tagban", JSONObject().put("hwid", u.optString("hwid")).put("msg", u.optInt("msg")).put("on", on), if (on) "🚫 Ставить роли запрещено" else "✅ Снова может ставить роли")
                    }
                    if (mine == 4 && stt == "approved") Btn(pal, if (rk == 3) "💎 Снять совладельца" else "💎 Сделать совладельцем", Modifier.fillMaxWidth()) { run("admin/user", body(if (rk == 3) "uncoown" else "coown"), "Готово") }
                    if (mine >= 3 && rk < 3 && stt == "approved") Btn(pal, if (rk == 2) "⭐ Снять админку" else "⭐ Сделать админом", Modifier.fillMaxWidth()) { run("admin/user", body(if (rk == 2) "unadm" else "adm"), if (rk == 2) "Админка снята" else "⭐ Теперь админ") }
                    if (rk < 2 && stt == "approved") Btn(pal, if (rk == 1) "🛡 Снять модерку" else "🛡 Дать модерку (мут + удаление)", Modifier.fillMaxWidth()) { run("admin/user", body(if (rk == 1) "unmod" else "mod"), if (rk == 1) "Модерка снята" else "🛡 Модерка выдана") }
                    if (muted) Btn(pal, "🔊 Снять мут", Modifier.fillMaxWidth()) { run("admin/user", body("unmute"), "🔊 Мут снят") } else Btn(pal, "🔇 Замутить в беседе", Modifier.fillMaxWidth()) { mode = "mute" }
                    if (u.optString("hwid").isNotEmpty()) {
                        if (stt == "banned") Btn(pal, "♻️ Разбанить", Modifier.fillMaxWidth()) { run("admin/user", body("unban"), "♻️ Разбанен") }
                        else Btn(pal, if (sure == "ban") "Точно заблокировать? Нажми ещё раз" else "⛔ Заблокировать в приложении", Modifier.fillMaxWidth(), kind = 2) { if (sure != "ban") sure = "ban" else run("admin/user", body("ban"), "⛔ Заблокирован") }
                        Btn(pal, if (sure == "wipe") "Удалить всё, что он создал? Нажми ещё раз" else "🧹 Удалить всё, что он создал", Modifier.fillMaxWidth(), kind = 2) { if (sure != "wipe") sure = "wipe" else run("admin/user", body("wipe"), "🧹 Удалено") }
                        Btn(pal, if (sure == "delete") "Удалить телефон? Ему придётся заново зарегистрироваться. Ещё раз" else "🗑 Удалить телефон (снова экран входа)", Modifier.fillMaxWidth(), kind = 2) { if (sure != "delete") sure = "delete" else run("admin/user", body("delete"), "🗑 Телефон удалён") }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Btn(pal, "Закрыть", Modifier.fillMaxWidth()) { onClose() }
        @Suppress("UNUSED_VARIABLE") val x = Modifier.border(0.dp, Color.Transparent)
    }
}
