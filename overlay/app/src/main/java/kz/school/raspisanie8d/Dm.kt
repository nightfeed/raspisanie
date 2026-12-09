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

/** Личные сообщения: список диалогов и число непрочитанных (для значка на плитке «Класс»). */
object DmStore {
    var unread by mutableIntStateOf(0)
    val list = mutableStateListOf<JSONObject>()
    var loaded by mutableStateOf(false)

    suspend fun refresh(ctx: Context) {
        val r = api(ctx, "dm/list")
        if (!r.optBoolean("ok")) return
        unread = r.optInt("total")
        val a = r.optJSONArray("list") ?: JSONArray()
        val fresh = ArrayList<JSONObject>()
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { fresh.add(it) }
        list.clear()
        list.addAll(fresh)
        loaded = true
    }
}

private fun dmTime(t: Long): String = if (t <= 0) "" else if (daysTo(t) == 0) hm(t) else dayLbl(t)

@Composable
private fun DmRow(pal: Pal, nick: String, ava: String, sub: String, time: String, unread: Int, onClick: () -> Unit) {
    CardBox(pal, Modifier.bounceClick(scale = .98f) { onClick() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(nick, ava, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(nick, color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, color = pal.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (time.isNotEmpty()) Text(time, color = pal.mut, fontSize = 12.sp)
            if (unread > 0) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.clip(CircleShape).background(pal.pink).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("$unread", color = pal.on, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Список диалогов + все люди класса, кому можно написать. */
@Composable
fun DmListScreen(pal: Pal, ctx: Context) {
    var members by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            DmStore.refresh(ctx)
            delay(8000)
        }
    }
    LaunchedEffect(Unit) {
        val r = api(ctx, "chat/members")
        if (r.optBoolean("ok")) {
            val a = r.optJSONArray("list") ?: JSONArray()
            val out = ArrayList<JSONObject>()
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (!it.optBoolean("me")) out.add(it) }
            members = out
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(pal, "✉️ Личные сообщения", "видите только вы двое", { NativeHost.close(Ov.DmList) })
        val key = q.trim().lowercase()
        val people = members.filter { key.isEmpty() || it.optString("nick").lowercase().contains(key) || it.optString("uname").lowercase().contains(key) }
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (DmStore.list.isNotEmpty()) {
                item { Sec(pal, "Диалоги") }
                items(DmStore.list.toList()) { x ->
                    DmRow(pal, x.optString("nick"), x.optString("ava"), (if (x.optBoolean("mine")) "Ты: " else "") + x.optString("text").replace('\n', ' '), dmTime(x.optLong("at")), x.optInt("unread")) {
                        NativeHost.open(Ov.Dm(x.optString("pid"), x.optString("nick"), x.optString("ava")))
                    }
                }
            } else if (DmStore.loaded) {
                item { Msg(pal, "Пока нет переписок. Выбери человека ниже — или нажми на его аватарку в беседе класса.") }
            }
            item { Sec(pal, "Весь класс") }
            item { Field(pal, q, { q = it }, "Найти по нику или @юзернейму", caps = false, max = 40) }
            if (members.isEmpty()) item { Msg(pal, "Загружаю список…") }
            items(people) { p ->
                DmRow(pal, p.optString("nick"), p.optString("ava"), if (p.optString("uname").isNotEmpty()) "@" + p.optString("uname") else "", "", 0) {
                    NativeHost.open(Ov.Dm(p.optString("pid"), p.optString("nick"), p.optString("ava")))
                }
            }
        }
    }
}

@Composable
private fun Bubble(pal: Pal, m: JSONObject, readMax: Long) {
    val mine = m.optBoolean("mine")
    if (m.optBoolean("call")) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(pal.card2).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(m.optString("text") + " · " + hm(m.optLong("at")), color = pal.mut, fontSize = 12.sp)
            }
        }
        return
    }
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 300.dp).clip(shape).background(if (mine) pal.pink else pal.card)
                .then(if (mine) Modifier else Modifier.border(1.dp, pal.line, shape)).padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(m.optString("text"), color = if (mine) pal.on else pal.ink, fontSize = 16.sp)
            val tick = if (!mine) "" else if (m.optLong("id") <= readMax) " ✓✓" else " ✓"
            Text(hm(m.optLong("at")) + tick, color = (if (mine) pal.on else pal.mut).copy(alpha = .7f), fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
        }
    }
}

/** Переписка с одним человеком. */
@Composable
fun DmScreen(pal: Pal, ctx: Context, o: Ov.Dm) {
    val msgs = remember { mutableStateListOf<JSONObject>() }
    var rd by remember { mutableLongStateOf(0L) }
    var peer by remember { mutableStateOf<JSONObject?>(null) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(o.pid) {
        var last = 0L
        var first = true
        while (true) {
            val r = api(ctx, "dm/chat?with=" + enc(o.pid) + if (last > 0) "&after=$last" else "")
            if (r.optBoolean("ok")) {
                err = ""
                loaded = true
                peer = r.optJSONObject("peer")
                rd = r.optLong("rd")
                val a = r.optJSONArray("msgs") ?: JSONArray()
                for (i in 0 until a.length()) {
                    val m = a.optJSONObject(i) ?: continue
                    last = maxOf(last, m.optLong("id"))
                    if (msgs.none { it.optLong("id") == m.optLong("id") }) msgs.add(m)
                }
                val d = r.optJSONArray("del")
                if (d != null) for (i in 0 until d.length()) { val id = d.optLong(i); msgs.removeAll { it.optLong("id") == id } }
                msgs.sortBy { it.optLong("id") }
                if (first) { first = false; DmStore.refresh(ctx) }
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
            val r = api(ctx, "dm/send", JSONObject().put("pid", o.pid).put("text", t))
            sending = false
            if (r.optBoolean("ok")) {
                text = ""
                val id = r.optLong("id")
                if (msgs.none { it.optLong("id") == id }) msgs.add(JSONObject().put("id", id).put("mine", true).put("text", t).put("at", r.optLong("at")))
                msgs.sortBy { it.optLong("id") }
            } else NativeHost.toast(r.optString("error", "Не отправилось"))
        }
    }

    val nick = peer?.optString("nick")?.ifEmpty { null } ?: o.nick.ifEmpty { "Личные сообщения" }
    val ava = peer?.optString("ava")?.ifEmpty { null } ?: o.ava
    val un = peer?.optString("uname") ?: ""
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(pal, nick, if (un.isNotEmpty()) "@$un" else null, { NativeHost.close(o) }) {
            Box(Modifier.size(44.dp).bounceClick { Calls.start(ctx, o.pid, nick, ava) }.clip(CircleShape), contentAlignment = Alignment.Center) {
                Text("📞", fontSize = 22.sp)
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = state,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (msgs.isEmpty()) {
                if (err.isNotEmpty()) item { Msg(pal, "😕 $err") }
                else if (loaded) item { Msg(pal, "Пока пусто. Напиши первым 👋") }
            }
            items(msgs.toList(), key = { it.optLong("id") }) { m -> Bubble(pal, m, rd) }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
            Field(pal, text, { text = it }, "Сообщение…", Modifier.weight(1f), single = false, max = 1000)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(48.dp).bounceClick(enabled = text.isNotBlank() && !sending) { send() }.clip(CircleShape)
                    .background(if (text.isNotBlank()) pal.pink else pal.card2),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Отправить", tint = if (text.isNotBlank()) pal.on else pal.mut) }
        }
    }
}
