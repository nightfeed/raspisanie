package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private class HwUp(val tag: String) {
    var thumb by mutableStateOf("")
    var p by mutableIntStateOf(0)
    var id by mutableStateOf("")
    var err by mutableStateOf("")
}

private var hwN = 0

private fun hwDateLbl(iso: String): String {
    val p = iso.split("-")
    val d = Calendar.getInstance().apply { clear(); set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
    val n = daysTo(d.timeInMillis)
    val wd = arrayOf("воскресенье", "понедельник", "вторник", "среда", "четверг", "пятница", "суббота")[d.get(Calendar.DAY_OF_WEEK) - 1]
    return (if (n == 0) "сегодня" else if (n == 1) "завтра" else if (n == -1) "вчера" else wd) + ", ${d.get(Calendar.DAY_OF_MONTH)} ${MONS[d.get(Calendar.MONTH)]}"
}

/** Домашка класса к уроку: кто что выложил + «Я сделал — выложить фото». */
@Composable
fun HwSheet(pal: Pal, ctx: Context, o: Ov.Hw) {
    var list by remember { mutableStateOf<List<JSONObject>?>(null) }
    var err by remember { mutableStateOf("") }
    var admin by remember { mutableStateOf(false) }
    var upMode by remember { mutableStateOf(false) }
    val ups = remember { mutableStateListOf<HwUp>() }
    var text by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(-1) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(reload) {
        val r = api(ctx, "hw?from=${o.date}&to=${o.date}&s=${enc(o.subj)}")
        if (r.optBoolean("ok")) {
            val a = r.optJSONArray("hw") ?: JSONArray(); list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            admin = r.optBoolean("admin") || r.optBoolean("mod"); err = ""
            HwCount.map["${o.date}|${skey(o.subj)}"] = list!!.size
        } else { list = emptyList(); err = r.optString("error", "Нет связи") }
    }
    LaunchedEffect(Unit) {
        NativeHost.media.collect { m ->
            val u = ups.firstOrNull { it.tag == m.optString("tag") } ?: return@collect
            when (m.optString("stage")) {
                "prep" -> if (m.optString("kind") != "photo") { u.err = "Только фото"; NativeHost.toast("Для ДЗ можно только фото") } else { u.thumb = m.optString("thumb"); u.p = 0 }
                "up" -> u.p = m.optInt("p")
                "done" -> if (m.optString("kind") == "photo") u.id = m.optString("id")
                "error" -> { u.err = m.optString("error", "Не загрузилось"); NativeHost.toast(u.err) }
            }
        }
    }
    SheetBody {
        SheetTitle(pal, "📚 ${o.subj}", "ДЗ на ${hwDateLbl(o.date)}")
        if (o.given.isNotEmpty()) CardBox(pal, Modifier.padding(top = 6.dp)) {
            Column { Text("Задано в BilimClass", color = pal.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold); Text(o.given, color = pal.ink, fontSize = 15.sp) }
        }
        Spacer(Modifier.height(10.dp))
        AnimatedContent(upMode, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "hw") { up ->
            if (up) Column {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (u in ups.toList()) Box(Modifier.size(84.dp).appear().clip(RoundedCornerShape(14.dp)).background(pal.card)) {
                        if (u.thumb.isNotEmpty()) DataImage(u.thumb, Modifier.fillMaxSize())
                        if (u.id.isEmpty()) Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                            Text(if (u.err.isNotEmpty()) "⚠️" else "${u.p}%", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(Color(0xAA000000)).bounceClick { ups.remove(u) },
                            contentAlignment = Alignment.Center) { Text("✕", color = Color.White, fontSize = 12.sp) }
                    }
                    if (ups.size < 8) Box(
                        Modifier.size(84.dp).bounceClick {
                            val tag = "h" + (++hwN); ups.add(HwUp(tag)); NativeHost.pickMedia(tag)
                        }.clip(RoundedCornerShape(14.dp)).background(pal.card), contentAlignment = Alignment.Center,
                    ) { Text("＋\nФото", color = pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                }
                Spacer(Modifier.height(10.dp))
                Field(pal, text, { text = it }, "Комментарий (необязательно): номера, страница, «вариант 2»…", single = false, max = 500, minLines = 2)
                Text("Увидит весь класс. До 8 фото. Можно удалить потом.", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                val busy = ups.any { it.id.isEmpty() && it.err.isEmpty() }
                val ok = ups.count { it.id.isNotEmpty() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(pal, "Отмена", Modifier.weight(1f)) { upMode = false; ups.clear() }
                    Btn(pal, if (posting) "Публикую…" else if (busy) "Загружаю…" else "Опубликовать", Modifier.weight(1f), kind = 0, enabled = ok > 0 && !busy && !posting) {
                        posting = true
                        scope.launch {
                            val r = api(ctx, "hw/new", JSONObject().put("subj", o.subj).put("date", o.date).put("text", text)
                                .put("media", JSONArray(ups.filter { it.id.isNotEmpty() }.map { it.id })))
                            posting = false
                            if (!r.optBoolean("ok")) { NativeHost.toast(r.optString("error", "Не получилось")); return@launch }
                            NativeHost.toast("📚 Выложено! Класс скажет спасибо"); NativeHost.haptic()
                            upMode = false; ups.clear(); text = ""; reload++
                        }
                    }
                }
            } else Column {
                Btn(pal, "📤 Я сделал — выложить фото", Modifier.fillMaxWidth(), kind = 0) { upMode = true; ups.clear() }
                Spacer(Modifier.height(12.dp))
                val L = list
                when {
                    L == null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { repeat(2) { Shimmer(pal, Modifier.fillMaxWidth().height(90.dp)) } }
                    err.isNotEmpty() -> Msg(pal, "😕 $err", "Повторить") { reload++ }
                    L.isEmpty() -> Msg(pal, "Пока никто не выложил. Будь первым — класс скажет спасибо 🙏")
                    else -> for ((i, p) in L.withIndex()) CardBox(pal, Modifier.padding(bottom = 8.dp).appear(i)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(p.optString("nick"), null, 30.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(p.optString("nick"), color = pal.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text("${dayLbl(p.optLong("at"))} ${hm(p.optLong("at"))}", color = pal.mut, fontSize = 12.sp)
                                Spacer(Modifier.width(6.dp))
                                val mine = p.optBoolean("mine") || admin
                                SmallBtn(pal, if (mine) (if (sure == i) "Да?" else "🗑") else "⋯") {
                                    scope.launch {
                                        if (mine) {
                                            if (sure != i) { sure = i; return@launch }
                                            val r = api(ctx, "hw/del", JSONObject().put("id", p.optInt("id")))
                                            NativeHost.toast(if (r.optBoolean("ok")) "Удалено" else r.optString("error", "Не получилось")); sure = -1; reload++
                                        } else {
                                            val r = api(ctx, "report", JSONObject().put("kind", "hw").put("id", p.optInt("id")))
                                            NativeHost.toast(if (r.optBoolean("ok")) "Жалоба отправлена админу" else r.optString("error", "Не получилось"))
                                        }
                                    }
                                }
                            }
                            if (p.optString("text").isNotEmpty()) Text(p.optString("text"), color = pal.ink, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                            val ph = p.optJSONArray("photos") ?: JSONArray()
                            Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (k in 0 until ph.length()) {
                                    val u = ph.optString(k)
                                    NetImage(u, Modifier.size(110.dp).clip(RoundedCornerShape(12.dp)).bounceClick { NativeHost.open(Ov.Media(u, false)) })
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Btn(pal, "Закрыть", Modifier.fillMaxWidth()) { NativeHost.close(o) }
    }
}

/** Фото или видео на весь экран. */
@Composable
fun MediaViewer(o: Ov.Media) {
    Box(Modifier.fillMaxSize().bounceClick(scale = 1f) { NativeHost.close(o) }, contentAlignment = Alignment.Center) {
        if (o.video) androidx.compose.ui.viewinterop.AndroidView(factory = { c ->
            android.widget.VideoView(c).apply {
                setVideoPath(o.url); setMediaController(android.widget.MediaController(c).also { it.setAnchorView(this) }); setOnPreparedListener { start() }
            }
        }, modifier = Modifier.fillMaxWidth())
        else NetImage(o.url, Modifier.fillMaxSize(), androidx.compose.ui.layout.ContentScale.Fit)
        Box(Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 16.dp).size(44.dp).clip(CircleShape).background(Color(0x88000000)), contentAlignment = Alignment.Center) {
            Text("✕", color = Color.White, fontSize = 18.sp)
        }
    }
}
