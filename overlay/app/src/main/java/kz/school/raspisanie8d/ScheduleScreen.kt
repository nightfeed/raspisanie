package kz.school.raspisanie8d

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar

private val WD = arrayOf("Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота")

private fun mins(s: String): Int { val p = s.split(":"); return p[0].trim().toInt() * 60 + p[1].trim().toInt() }
private fun dayStart(c: Calendar): Calendar = (c.clone() as Calendar).apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}
private fun addDays(c: Calendar, n: Int): Calendar = (c.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, n) }
private fun sameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

/** Неделя на экране: текущая, а в выходные — следующая. */
private fun weekStart(): Calendar {
    val t = dayStart(Calendar.getInstance()); val wd = t.get(Calendar.DAY_OF_WEEK)
    return addDays(t, when (wd) { Calendar.SUNDAY -> 1; Calendar.SATURDAY -> 2; else -> Calendar.MONDAY - wd })
}

private fun fmt(sec: Int): String { val m = sec / 60; val s = sec % 60; return "%d:%02d".format(m, s) }
private fun roomTxt(r: String) = Schedule.room(r)

/** Что сейчас: урок, перемена, ещё рано, всё. */
private class NowState(val type: String, val i: Int, val list: List<NLesson>, val left: Int, val prog: Float)

private fun nowState(data: NData, nowMs: Long): NowState {
    val c = Calendar.getInstance().apply { timeInMillis = nowMs }
    val list = data.lessonsFor(c)
    val t = c.get(Calendar.HOUR_OF_DAY) * 3600 + c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND)
    for (i in list.indices) {
        val a = mins(list[i].start) * 60; val b = mins(list[i].end) * 60
        if (t in a until b) return NowState("les", i, list, b - t, (t - a).toFloat() / (b - a))
        if (i < list.size - 1) {
            val n = mins(list[i + 1].start) * 60
            if (t in b until n) return NowState("brk", i + 1, list, n - t, (t - b).toFloat() / (n - b))
        }
    }
    if (list.isNotEmpty() && t < mins(list[0].start) * 60) return NowState("before", 0, list, mins(list[0].start) * 60 - t, 0f)
    return NowState(if (list.isEmpty()) "off" else "done", -1, list, 0, 0f)
}

@Composable
fun ScheduleScreen(pal: Pal, data: NData) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000L - System.currentTimeMillis() % 1000L); nowMs = System.currentTimeMillis() } }
    val today = dayStart(Calendar.getInstance().apply { timeInMillis = nowMs })
    var weekOff by remember { mutableIntStateOf(0) }
    var sel by remember {
        val wd = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        mutableIntStateOf(if (wd in Calendar.MONDAY..Calendar.FRIDAY) wd - Calendar.MONDAY else 0)
    }
    val week = addDays(weekStart(), weekOff * 7)
    val day = addDays(week, sel)
    val list = data.lessonsFor(day)
    val st = nowState(data, nowMs)
    val isToday = sameDay(day, today)
    fun go(d: Int) {
        var s = sel + d
        if (s > 4) { s = 0; weekOff++ } else if (s < 0) { s = 4; weekOff-- }
        sel = s
    }

    LazyColumn(
        Modifier.fillMaxSize().pointerInput(Unit) {
            var acc = 0f
            detectHorizontalDragGestures(onDragStart = { acc = 0f }, onDragEnd = {
                if (acc < -120f) go(1) else if (acc > 120f) go(-1)
            }) { _, dx -> acc += dx }
        },
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Header(pal, "Расписание уроков") }
        item { NowCard(pal, data, st, today) }
        item {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundBtn(pal, "‹") { go(-1) }
                Column(Modifier.weight(1f).clickable(enabled = weekOff != 0) {
                    weekOff = 0; val wd = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
                    sel = if (wd in Calendar.MONDAY..Calendar.FRIDAY) wd - Calendar.MONDAY else 0
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${WD[day.get(Calendar.DAY_OF_WEEK) - 1]}, ${day.get(Calendar.DAY_OF_MONTH)} ${MON[day.get(Calendar.MONTH)]}",
                        color = pal.mint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (weekOff != 0) Text("↩ вернуться к сегодня", color = pal.mut, fontSize = 12.sp)
                }
                RoundBtn(pal, "›") { go(1) }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт").forEachIndexed { i, n ->
                    val x = addDays(week, i); val on = i == sel; val isT = sameDay(x, today)
                    Column(
                        Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) pal.pink else pal.card)
                            .border(1.dp, if (on) pal.pink else if (isT) pal.mint else pal.line, RoundedCornerShape(12.dp))
                            .clickable { sel = i },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text(n, color = if (on) pal.on else pal.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("${x.get(Calendar.DAY_OF_MONTH)}", color = if (on) pal.on.copy(alpha = .8f) else pal.mut, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        if (list.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { Text("Уроков нет", color = pal.mut) } }
        itemsIndexed(list) { i, l ->
            val cur = isToday && st.type == "les" && st.i == i
            val past = (isToday && (st.type == "done" || ((st.type == "les" || st.type == "brk") && i < st.i))) || (!isToday && day.before(today))
            LessonRow(pal, i, l, cur, past)
            if (i < list.size - 1) {
                val len = mins(list[i + 1].start) - mins(l.end)
                val brkNow = isToday && st.type == "brk" && st.i == i + 1
                if (len > 0) Text(
                    "Перемена $len мин" + if (brkNow) " · сейчас" else "",
                    color = if (brkNow) pal.mint else pal.mut, fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        item {
            Text(
                if (data.hasDays) "Уроки и кабинеты — по бумажному расписанию, оценки и задания — из BilimClass"
                else "Бумажное расписание 2026–2027 (с правками ручкой). Подключи BilimClass в ⚙️ — будут оценки и задания.",
                color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun RoundBtn(pal: Pal, t: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(pal.card2).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(t, color = pal.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun NowCard(pal: Pal, data: NData, st: NowState, today: Calendar) {
    val ink = heroInk(pal)
    HeroBox(pal) {
        Column {
            val l = st.list
            when (st.type) {
                "les" -> {
                    val x = l[st.i]; val n = l.getOrNull(st.i + 1)
                    Lab("Сейчас · ${st.i + 1} урок · ${x.start}–${x.end}", ink)
                    Big(x.subject, ink); Sub(roomTxt(x.room), ink)
                    Timer(fmt(st.left), "до звонка", st.prog, ink)
                    Next(if (n != null) "Дальше: ${n.subject} · ${roomTxt(n.room)}" else "Это последний урок", ink)
                }
                "brk" -> {
                    val x = l[st.i]
                    Lab("Перемена", ink); Big("Следующий: ${x.subject}", ink); Sub("${st.i + 1} урок · ${roomTxt(x.room)} · ${x.start}", ink)
                    Timer(fmt(st.left), "до урока", st.prog, ink)
                }
                "before" -> {
                    val x = l[0]
                    Lab("Уроки ещё не начались", ink); Big("Первый: ${x.subject}", ink); Sub("${roomTxt(x.room)} · ${x.start}", ink)
                    Timer(fmt(st.left), "до начала", null, ink)
                }
                else -> {
                    Lab(if (st.type == "off") "Выходной" else "Уроки закончились", ink); Big("Хорошего дня!", ink)
                    for (k in 1 until 15) {
                        val d = addDays(today, k); val L = data.lessonsFor(d)
                        if (L.isNotEmpty()) {
                            val w = if (k == 1) "Завтра" else WD[d.get(Calendar.DAY_OF_WEEK) - 1]
                            Next("$w, первый урок: ${L[0].subject} · ${roomTxt(L[0].room)} · ${L[0].start}", ink); break
                        }
                    }
                }
            }
            val got = l.filter { it.mark != null || it.sor != null || it.soch != null }
            if (got.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (x in got) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(x.subject, color = ink.copy(alpha = .85f), fontSize = 13.sp); Spacer(Modifier.width(6.dp)); LessonMarks(x)
                    }
                }
            }
        }
    }
}

@Composable private fun Lab(t: String, c: Color) = Text(t, color = c.copy(alpha = .78f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
@Composable private fun Big(t: String, c: Color) = Text(t, color = c, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
@Composable private fun Sub(t: String, c: Color) = Text(t, color = c.copy(alpha = .85f), fontSize = 14.sp)
@Composable private fun Next(t: String, c: Color) = Text(t, color = c.copy(alpha = .9f), fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))

@Composable
private fun Timer(t: String, under: String, prog: Float?, c: Color) {
    Text(t, color = c, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 10.dp))
    Text(under, color = c.copy(alpha = .8f), fontSize = 13.sp)
    if (prog != null) {
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.copy(alpha = .25f))) {
            Box(Modifier.fillMaxWidth(prog.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c))
        }
    }
}

@Composable
fun LessonMarks(l: NLesson) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val m = l.mark
        if (m != null) {
            if (l.credit) {
                val ok = NData.creditPass(m)
                MarkChip(if (ok) "зачёт" else "незачёт", if (ok) Pal.markColor(10.0) else Pal.markColor(2.0), wide = true)
            } else {
                val v = m.toDoubleOrNull() ?: 0.0
                val mx = l.max ?: 10.0
                MarkChip(m, Pal.markColor(if (mx != 10.0 && mx > 0) v * 10 / mx else v))
            }
        }
        l.sor?.let { MarkChip("СОР ${it.toInt()}", Pal.markColor(it), wide = true) }
        l.soch?.let { MarkChip("СОЧ ${it.toInt()}", Pal.markColor(it), wide = true) }
    }
}

@Composable
private fun LessonRow(pal: Pal, i: Int, l: NLesson, cur: Boolean, past: Boolean) {
    val shape = RoundedCornerShape(if (pal.style == "minimal") 4.dp else 16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (cur) pal.tonal else if (pal.style == "material") pal.card2 else pal.card)
            .border(if (cur) 2.dp else 1.dp, if (cur) pal.pink else pal.line, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(60.dp).alpha(if (past) .5f else 1f)) {
            Text(l.start, color = pal.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(l.end, color = pal.mut, fontSize = 12.sp)
        }
        Column(Modifier.weight(1f).alpha(if (past) .5f else 1f)) {
            Text("${i + 1} урок", color = pal.mut, fontSize = 12.sp)
            Text(l.subject, color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (l.hw.isNotEmpty()) Text(l.hw, color = pal.mut, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (l.room.isNotEmpty()) Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(pal.card2).padding(horizontal = 10.dp, vertical = 6.dp).alpha(if (past) .5f else 1f)
            ) { Text(if (l.room == "Спортзал" || l.room == "с/з") "с/з" else l.room, color = pal.mint, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            LessonMarks(l)
        }
    }
}
