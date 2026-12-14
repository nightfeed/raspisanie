package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.snapshots.SnapshotStateList

/* ---------------- закрытые группы (11.2) ----------------
 * Группу создаёт любой: даёт название и добавляет людей через поиск по нику или @юзернейму.
 * Сервер отдаёт группу только её участникам — у остальных её нет ни в списке, ни по номеру. */

/** Мои группы и число непрочитанных в них (для значка на плитке «Класс»). */
object GrpStore {
    var unread by mutableIntStateOf(0)
    val list = mutableStateListOf<JSONObject>()
    var loaded by mutableStateOf(false)

    suspend fun refresh(ctx: Context) {
        val r = api(ctx, "grp/list")
        if (!r.optBoolean("ok")) return
        unread = r.optInt("total")
        val a = r.optJSONArray("list") ?: JSONArray()
        val fresh = ArrayList<JSONObject>()
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { fresh.add(it) }
        list.clear()
        list.addAll(fresh)
        loaded = true
    }

    fun name(id: Long): String = list.firstOrNull { it.optLong("id") == id }?.optString("name") ?: ""
}

private fun grpTime(t: Long): String = if (t <= 0) "" else if (daysTo(t) == 0) hm(t) else dayLbl(t)

/** Значок группы: кружок с первой буквой названия. */
@Composable
private fun GrpBadge(name: String) = Avatar(name, "", 44.dp)

/** Раздел «Группы» в списке личных сообщений. */
@Composable
fun GrpSection(pal: Pal, ctx: Context) {
    LaunchedEffect(Unit) {
        while (true) {
            GrpStore.refresh(ctx)
            delay(8000)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Sec(pal, "Группы", "＋ Создать") { NativeHost.open(Ov.GrpNew) }
        if (GrpStore.list.isEmpty()) {
            if (GrpStore.loaded) Msg(pal, "Создай группу и добавь, кого хочешь. Её увидят только те, кого ты добавил.")
        } else for (g in GrpStore.list.toList()) GrpRow(pal, g)
    }
}

@Composable
private fun GrpRow(pal: Pal, g: JSONObject) {
    val name = g.optString("name")
    val text = g.optString("text").replace('\n', ' ')
    val sub = if (g.optBoolean("sys") || g.optString("nick").isEmpty()) text else g.optString("nick") + ": " + text
    val unread = g.optInt("unread")
    CardBox(pal, Modifier.bounceClick(scale = .98f) { NativeHost.open(Ov.Grp(g.optLong("id"))) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GrpBadge(name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("👥 $name", color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, color = pal.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(grpTime(g.optLong("at")), color = pal.mut, fontSize = 12.sp)
            if (unread > 0) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.clip(CircleShape).background(pal.pink).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("$unread", color = pal.on, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Люди класса для поиска (как в личных сообщениях: список целиком не показываем, только совпадения). */
@Composable
private fun rememberMembers(ctx: Context): List<JSONObject> {
    var members by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(Unit) {
        val r = api(ctx, "chat/members")
        if (r.optBoolean("ok")) {
            val a = r.optJSONArray("list") ?: JSONArray()
            val out = ArrayList<JSONObject>()
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (!it.optBoolean("me")) out.add(it) }
            members = out
        }
    }
    return members
}

private fun matches(members: List<JSONObject>, q: String, skip: Set<String>): List<JSONObject> {
    val key = q.trim().lowercase().removePrefix("@")
    if (key.length < 2) return emptyList()
    return members.filter {
        it.optString("pid") !in skip && (it.optString("nick").lowercase().contains(key) || it.optString("uname").lowercase().contains(key))
    }.take(20)
}

@Composable
private fun PersonRow(pal: Pal, p: JSONObject, action: String, onClick: () -> Unit) {
    CardBox(pal, Modifier.bounceClick(scale = .98f) { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.optString("nick"), p.optString("ava"), 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.optString("nick"), color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val u = p.optString("uname")
                if (u.isNotEmpty()) Text("@$u", color = pal.mut, fontSize = 13.sp, maxLines = 1)
            }
            Text(action, color = pal.pink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Выбор людей: поиск по нику или @юзернейму, выбранные — сверху. */
private fun LazyListScopePicker(
    scope: androidx.compose.foundation.lazy.LazyListScope, pal: Pal, members: List<JSONObject>, q: String, onQ: (String) -> Unit,
    picked: SnapshotStateList<JSONObject>, skip: Set<String>,
) = with(scope) {
    if (picked.isNotEmpty()) {
        item { Sec(pal, "Добавлю (${picked.size})") }
        items(picked.toList(), key = { "p" + it.optString("pid") }) { p ->
            PersonRow(pal, p, "✕") { picked.removeAll { it.optString("pid") == p.optString("pid") } }
        }
    }
    item { Sec(pal, "Найти человека") }
    item { Field(pal, q, onQ, "Ник или @юзернейм", caps = false, max = 40) }
    val found = matches(members, q, skip + picked.map { it.optString("pid") }.toSet())
    val key = q.trim().removePrefix("@")
    if (key.length >= 2 && found.isEmpty()) item { Msg(pal, if (members.isEmpty()) "Ищу…" else "Никого не нашёл. Проверь ник или @юзернейм.") }
    items(found, key = { "f" + it.optString("pid") }) { p -> PersonRow(pal, p, "＋") { picked.add(p) } }
}

/** Новая группа: название и участники. */
@Composable
fun GrpNewScreen(pal: Pal, ctx: Context) {
    val members = rememberMembers(ctx)
    val picked = remember { mutableStateListOf<JSONObject>() }
    var name by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(pal, "👥 Новая группа", "увидят только те, кого добавишь", { NativeHost.close(Ov.GrpNew) })
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Sec(pal, "Название") }
            item { Field(pal, name, { name = it }, "Например: Друзья", max = 40) }
            LazyListScopePicker(this, pal, members, q, { q = it }, picked, emptySet())
        }
        Btn(
            pal, if (busy) "Создаю…" else "Создать группу" + if (picked.isNotEmpty()) " (${picked.size + 1})" else "",
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), kind = 0,
            enabled = !busy && name.isNotBlank() && picked.isNotEmpty(),
        ) {
            busy = true
            scope.launch {
                val pids = JSONArray(); picked.forEach { pids.put(it.optString("pid")) }
                val r = api(ctx, "grp/new", JSONObject().put("name", name.trim()).put("pids", pids))
                busy = false
                if (r.optBoolean("ok")) {
                    GrpStore.refresh(ctx)
                    NativeHost.close(Ov.GrpNew)
                    NativeHost.open(Ov.Grp(r.optLong("id")))
                } else NativeHost.toast(r.optString("error", "Не получилось создать"))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GrpBubble(pal: Pal, m: JSONObject, prevSrc: String, canDel: Boolean, onDel: () -> Unit) {
    if (m.optBoolean("sys")) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(pal.card2).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(m.optString("text") + " · " + hm(m.optLong("at")), color = pal.mut, fontSize = 12.sp)
            }
        }
        return
    }
    val mine = m.optBoolean("mine")
    val shape = RoundedCornerShape(18.dp)
    val showWho = !mine && prevSrc != m.optString("pid")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Top) {
        if (!mine) {
            if (showWho) Box(Modifier.bounceClick { NativeHost.open(Ov.Card("?pid=" + m.optString("pid"))) }) { Avatar(m.optString("nick"), m.optString("ava"), 32.dp) }
            else Spacer(Modifier.size(32.dp))
            Spacer(Modifier.width(6.dp))
        }
        Column(
            Modifier.widthIn(max = 290.dp).clip(shape).background(if (mine) pal.pink else pal.card)
                .then(if (mine) Modifier else Modifier.border(1.dp, pal.line, shape))
                .then(if (canDel) Modifier.combinedClickable(onClick = {}, onLongClick = { NativeHost.haptic(); onDel() }) else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (showWho) Text(m.optString("nick"), color = Pal.nickCol(m.optString("nick")), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(m.optString("text"), color = if (mine) pal.on else pal.ink, fontSize = 16.sp)
            Text(hm(m.optLong("at")), color = (if (mine) pal.on else pal.mut).copy(alpha = .7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
        }
    }
}

/** Переписка в группе. */
@Composable
fun GrpScreen(pal: Pal, ctx: Context, o: Ov.Grp) {
    val msgs = remember { mutableStateListOf<JSONObject>() }
    var name by remember { mutableStateOf(GrpStore.name(o.id)) }
    var n by remember { mutableIntStateOf(0) }
    var own by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var gone by remember { mutableStateOf(false) }
    var delMsg by remember { mutableStateOf<JSONObject?>(null) }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(o.id) {
        var last = 0L
        var first = true
        while (true) {
            val r = api(ctx, "grp/chat?id=${o.id}" + if (last > 0) "&after=$last" else "")
            if (r.optBoolean("ok")) {
                err = ""; gone = false; loaded = true
                name = r.optString("name"); n = r.optInt("n"); own = r.optBoolean("own")
                val a = r.optJSONArray("msgs") ?: JSONArray()
                for (i in 0 until a.length()) {
                    val m = a.optJSONObject(i) ?: continue
                    last = maxOf(last, m.optLong("id"))
                    if (msgs.none { it.optLong("id") == m.optLong("id") }) msgs.add(m)
                }
                val d = r.optJSONArray("del")
                if (d != null) for (i in 0 until d.length()) { val id = d.optLong(i); msgs.removeAll { it.optLong("id") == id } }
                msgs.sortBy { it.optLong("id") }
                if (first) { first = false; GrpStore.refresh(ctx) }
            } else if (r.optBoolean("gone")) {
                gone = true; err = r.optString("error")
            } else if (msgs.isEmpty()) {
                err = r.optString("error", "Нет связи")
            }
            delay(2500)
        }
    }
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) state.scrollToItem(msgs.size - 1) }

    fun send() {
        val t = text.trim()
        if (t.isEmpty() || sending) return
        sending = true
        scope.launch {
            val r = api(ctx, "grp/send", JSONObject().put("id", o.id).put("text", t))
            sending = false
            if (r.optBoolean("ok")) {
                text = ""
                val id = r.optLong("id")
                if (msgs.none { it.optLong("id") == id }) msgs.add(JSONObject().put("id", id).put("mine", true).put("text", t).put("at", r.optLong("at")))
                msgs.sortBy { it.optLong("id") }
            } else NativeHost.toast(r.optString("error", "Не отправилось"))
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(pal, "👥 " + name.ifEmpty { "Группа" }, if (n > 0) plural(n, "участник", "участника", "участников") else null, { NativeHost.close(o) }) {
            if (!gone) Box(Modifier.size(44.dp).bounceClick { NativeHost.open(Ov.GrpInfo(o.id)) }.clip(CircleShape), contentAlignment = Alignment.Center) {
                Text("⋯", color = pal.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = state,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (gone) item { Msg(pal, "😕 " + err.ifEmpty { "Тебя нет в этой группе" }) }
            else if (msgs.isEmpty()) {
                if (err.isNotEmpty()) item { Msg(pal, "😕 $err") }
                else if (loaded) item { Msg(pal, "Пока пусто. Напиши первым 👋") }
            }
            val list = msgs.toList()
            items(list.size, key = { list[it].optLong("id") }) { i ->
                val m = list[i]
                val prev = if (i > 0 && !list[i - 1].optBoolean("sys")) list[i - 1].optString("pid") else ""
                GrpBubble(pal, m, prev, !m.optBoolean("sys") && (m.optBoolean("mine") || own)) { delMsg = m }
            }
        }
        if (!gone) Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
            Field(pal, text, { text = it }, "Сообщение в группу…", Modifier.weight(1f), single = false, max = 1000)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(48.dp).bounceClick(enabled = text.isNotBlank() && !sending) { send() }.clip(CircleShape)
                    .background(if (text.isNotBlank()) pal.pink else pal.card2),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Отправить", tint = if (text.isNotBlank()) pal.on else pal.mut) }
        }
    }
    delMsg?.let { m ->
        Modal(pal, { delMsg = null }) {
            Text("Удалить сообщение?", color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Оно пропадёт у всех в группе.", color = pal.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(pal, "Отмена", Modifier.weight(1f)) { delMsg = null }
                Btn(pal, "Удалить", Modifier.weight(1f), kind = 2) {
                    delMsg = null
                    scope.launch {
                        val r = api(ctx, "grp/del", JSONObject().put("id", o.id).put("msg", m.optLong("id")))
                        if (r.optBoolean("ok")) msgs.removeAll { it.optLong("id") == m.optLong("id") }
                        else NativeHost.toast(r.optString("error", "Не удалилось"))
                    }
                }
            }
        }
    }
}

/** Участники группы. Создатель добавляет и убирает людей, переименовывает и удаляет группу; любой может выйти. */
@Composable
fun GrpInfoScreen(pal: Pal, ctx: Context, o: Ov.GrpInfo) {
    var info by remember { mutableStateOf<JSONObject?>(null) }
    var err by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf("") } // "leave", "close", "kick:<pid>", "rename"
    var newName by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<JSONObject>() }
    val members = rememberMembers(ctx)
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload) {
        val r = api(ctx, "grp/info?id=${o.id}")
        if (r.optBoolean("ok")) { info = r; err = "" } else err = r.optString("error", "Нет связи")
    }
    fun act(path: String, body: JSONObject, after: () -> Unit) {
        scope.launch {
            val r = api(ctx, path, body.put("id", o.id))
            if (r.optBoolean("ok")) { after(); GrpStore.refresh(ctx) } else NativeHost.toast(r.optString("error", "Не получилось"))
        }
    }
    val I = info
    val own = I?.optBoolean("own") == true
    val list = ArrayList<JSONObject>()
    I?.optJSONArray("members")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { list.add(it) } }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(pal, "👥 " + (I?.optString("name") ?: "Группа"), if (list.isNotEmpty()) plural(list.size, "участник", "участника", "участников") else null, { NativeHost.close(o) })
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (I == null) { item { Msg(pal, if (err.isEmpty()) "Загружаю…" else "😕 $err") }; return@LazyColumn }
            if (adding) {
                LazyListScopePicker(this, pal, members, q, { q = it }, picked, list.map { it.optString("pid") }.toSet())
                return@LazyColumn
            }
            item { Msg(pal, "🔒 Эту группу видят только её участники. Добавлять и убирать людей может только создатель.") }
            if (own) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn(pal, "＋ Добавить людей", Modifier.weight(1f), kind = 0) { adding = true; q = ""; picked.clear() }
                    Btn(pal, "✏️ Название", Modifier.weight(1f)) { newName = I?.optString("name") ?: ""; ask = "rename" }
                }
            }
            item { Sec(pal, "Участники") }
            items(list, key = { it.optString("pid") }) { p ->
                CardBox(pal, Modifier.bounceClick(scale = .98f) { if (!p.optBoolean("me")) NativeHost.open(Ov.Card("?pid=" + p.optString("pid"))) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.optString("nick"), p.optString("ava"), 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.optString("nick") + if (p.optBoolean("me")) " (ты)" else "", color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (p.optBoolean("own")) "создатель" else p.optString("uname").let { if (it.isEmpty()) "" else "@$it" }, color = pal.mut, fontSize = 13.sp, maxLines = 1)
                        }
                        if (own && !p.optBoolean("me")) Box(Modifier.size(40.dp).bounceClick { ask = "kick:" + p.optString("pid") }.clip(CircleShape), contentAlignment = Alignment.Center) {
                            Text("✕", color = pal.mut, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item { Spacer(Modifier.size(8.dp)) }
            item { Btn(pal, "Выйти из группы", Modifier.fillMaxWidth(), kind = 2) { ask = "leave" } }
            if (own) item { Btn(pal, "Удалить группу у всех", Modifier.fillMaxWidth(), kind = 2) { ask = "close" } }
        }
        if (adding) Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(pal, "Отмена", Modifier.weight(1f)) { adding = false }
            Btn(pal, "Добавить" + if (picked.isNotEmpty()) " (${picked.size})" else "", Modifier.weight(1f), kind = 0, enabled = picked.isNotEmpty()) {
                val pids = JSONArray(); picked.forEach { pids.put(it.optString("pid")) }
                act("grp/add", JSONObject().put("pids", pids)) { adding = false; picked.clear(); reload++ }
            }
        }
    }
    if (ask.isNotEmpty()) {
        val kickPid = ask.removePrefix("kick:").takeIf { ask.startsWith("kick:") }
        val kickNick = kickPid?.let { k -> list.firstOrNull { it.optString("pid") == k }?.optString("nick") } ?: ""
        Modal(pal, { ask = "" }) {
            val title = when {
                ask == "rename" -> "Название группы"
                ask == "leave" -> "Выйти из группы?"
                ask == "close" -> "Удалить группу у всех?"
                else -> "Убрать $kickNick из группы?"
            }
            Text(title, color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            val sub = when {
                ask == "rename" -> ""
                ask == "leave" -> if (own) "Группа перейдёт к тому, кто в ней дольше всех." else "Вернуть тебя сможет только создатель."
                ask == "close" -> "Группа пропадёт у всех участников."
                else -> "Он(а) больше не увидит эту группу."
            }
            if (sub.isNotEmpty()) Text(sub, color = pal.mut, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            if (ask == "rename") Box(Modifier.padding(top = 10.dp)) { Field(pal, newName, { newName = it }, "Название", max = 40) }
            Spacer(Modifier.size(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(pal, "Отмена", Modifier.weight(1f)) { ask = "" }
                val a = ask
                Btn(pal, if (a == "rename") "Сохранить" else if (a == "leave") "Выйти" else if (a == "close") "Удалить" else "Убрать", Modifier.weight(1f), kind = if (a == "rename") 0 else 2) {
                    ask = ""
                    when {
                        a == "rename" -> act("grp/rename", JSONObject().put("name", newName.trim())) { reload++ }
                        a == "leave" || a == "close" -> act("grp/" + a, JSONObject()) {
                            NativeHost.close(o)
                            NativeHost.stack.filterIsInstance<Ov.Grp>().filter { it.id == o.id }.forEach { NativeHost.close(it) }
                        }
                        kickPid != null -> act("grp/kick", JSONObject().put("pid", kickPid)) { reload++ }
                    }
                }
            }
        }
    }
}
