package kz.school.raspisanie8d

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Collator
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val RU: Collator = Collator.getInstance(Locale("ru"))
private val CREDIT_SUBJ = Regex("физкульт|физическ|труд", RegexOption.IGNORE_CASE)

/** Выбор четверти (и «Год» на общих оценках). */
@Composable
private fun QSeg(pal: Pal, data: NData, sel: Int, withYear: Boolean, onSel: (Int) -> Unit) {
    val t = NData.iso(Calendar.getInstance())
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val opts = (if (withYear) listOf(0 to "Год") else emptyList()) + data.quarters.map { it.n to "${it.n} четв." }
        for ((n, label) in opts) {
            val q = data.quarters.firstOrNull { it.n == n }
            val dis = q != null && q.start > t
            val on = n == sel
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) pal.pink else pal.card).border(1.dp, if (on) pal.pink else pal.line, RoundedCornerShape(12.dp))
                    .alpha(if (dis) .4f else 1f).clickable(enabled = !dis) { onSel(n) },
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (on) pal.on else pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Сколько пятёрок, четвёрок, троек, двоек. */
@Composable
private fun GradeDist(marks: List<NMark>) {
    val c = intArrayOf(0, 0, 0, 0, 0, 0)
    for (x in marks) { if (x.k == "cr") continue; c[if (x.k == "fo") NData.g10(x.v * 10 / x.max) else NData.gPct(x.v, x.max)]++ }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
        for (g in intArrayOf(5, 4, 3, 2)) Column(
            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Pal.gradeColor(g)).padding(vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("«$g»", color = Color.White.copy(alpha = .8f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("${c[g]}", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private fun countLine(L: List<NMark>): String {
    val cr = L.count { it.k == "cr" }
    return (listOf("за уроки ${L.count { it.k == "fo" }}", "СОР ${L.count { it.k == "sor" }}", "СОЧ ${L.count { it.k == "soch" }}") +
        (if (cr > 0) listOf("зачёт $cr") else emptyList())).joinToString(" · ")
}

@Composable
private fun Chip(x: NMark) {
    when (x.k) {
        "cr" -> MarkChip(if (x.pass) "зачёт" else "незачёт", if (x.pass) Pal.markColor(10.0) else Pal.markColor(2.0), wide = true)
        "fo" -> MarkChip(fmtNum(x.v), Pal.markColor(x.v * 10 / x.max))
        else -> MarkChip("${if (x.k == "sor") "СОР" else "СОЧ"} ${fmtNum(x.v)}/${fmtNum(x.max)}", Pal.gradeColor(NData.gPct(x.v, x.max)), wide = true)
    }
}

private fun fmtNum(v: Double) = if (v == v.roundToInt().toDouble()) v.roundToInt().toString() else v.toString()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipsWithDates(xs: List<NMark>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
        for (x in xs) Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Chip(x)
            Text(ddmm(x.d), color = Color(0x99FFFFFF), fontSize = 10.sp)
        }
    }
}

/** Нет оценок: подключить BilimClass или обновить. */
@Composable
private fun NoData(pal: Pal, data: NData) {
    val ink = heroInk(pal)
    HeroBox(pal) {
        Column {
            if (data.connected) {
                Text("BilimClass подключён", color = ink.copy(alpha = .78f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Оценки ещё не загрузились", color = ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
                Text("Нажми «Обновить». Если не появятся — «Войти заново», открой в BilimClass раздел «Оценки» и подожди пару секунд.", color = ink.copy(alpha = .85f), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                Cta("Обновить", ink) { NativeHost.sync() }
                Cta("Войти заново", ink) { NativeHost.bilim() }
            } else {
                Text("Нет оценок", color = ink.copy(alpha = .78f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Подключи BilimClass", color = ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
                Text("Оценки, СОР и СОЧ подтянутся сами и будут обновляться в фоне.", color = ink.copy(alpha = .85f), fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                Cta("Войти в BilimClass", ink) { NativeHost.bilim() }
            }
        }
    }
}

@Composable
private fun Cta(t: String, ink: Color, onClick: () -> Unit) {
    Box(
        Modifier.padding(top = 10.dp).fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(ink.copy(alpha = .16f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(t, color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Summary(pal: Pal, lab: String, L: List<NMark>) {
    val ink = heroInk(pal)
    HeroBox(pal) {
        Column {
            Text(lab, color = ink.copy(alpha = .78f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(nMarks(L.size), color = ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 2.dp))
            GradeDist(L)
            Text(countLine(L), color = ink.copy(alpha = .85f), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun H3(pal: Pal, t: String) = Text(t.uppercase(), color = pal.mut, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))

/** «Общие оценки»: все отметки по предметам, сначала новые. */
@Composable
fun GradesScreen(pal: Pal, data: NData) {
    var gQ by rememberSaveable { mutableIntStateOf(0) }
    val all = data.allMarks
    var from = "0000"; var to = "9999"
    if (gQ != 0) data.quarters.firstOrNull { it.n == gQ }?.let { from = it.start; to = it.end }
    val L = all.filter { it.d in from..to }
    val subs = L.groupBy { it.s }.toSortedMap(RU)
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Header(pal, "Общие оценки") }
        if (all.isEmpty()) { item { NoData(pal, data) }; return@LazyColumn }
        item { QSeg(pal, data, gQ, true) { gQ = it } }
        item { Summary(pal, if (gQ != 0) "$gQ четверть" else "Весь год", L) }
        if (L.isEmpty()) { item { Text("За этот период оценок пока нет", color = pal.mut, modifier = Modifier.padding(20.dp)) }; return@LazyColumn }
        item { H3(pal, "По предметам · сначала новые") }
        items(subs.keys.toList()) { s ->
            val xs = subs[s]!!.reversed()
            CardBox(pal) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s, color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(nMarks(xs.size), color = pal.mut, fontSize = 12.sp)
                    }
                    ChipsWithDates(xs)
                }
            }
        }
    }
}

/** «Оценки за четверть»: итог по предмету по формуле BilimClass. */
@Composable
fun QuarterScreen(pal: Pal, data: NData) {
    var qQ by rememberSaveable { mutableIntStateOf(0) }
    val all = data.allMarks
    val q = data.quarters.firstOrNull { it.n == qQ } ?: data.curQuarter()
    val L = all.filter { it.d in q.start..q.end }
    val by = LinkedHashMap<String, MutableList<NMark>>()
    for (x in L) by.getOrPut(x.s) { ArrayList() }.add(x)
    val inQ = data.subjectsIn(q.start, q.end)
    for (s in inQ) if (CREDIT_SUBJ.containsMatchIn(s) && !by.containsKey(s)) by[s] = ArrayList()
    val rows = by.map { (s, xs) -> s to QCalc(xs) }
        .filter { (s, r) -> r.total != null || r.cr.isNotEmpty() || CREDIT_SUBJ.containsMatchIn(s) }
        .sortedWith { a, b -> RU.compare(a.first, b.first) }
    val none = inQ.filter { !by.containsKey(it) && !Regex("классн", RegexOption.IGNORE_CASE).containsMatchIn(it) }.sortedWith(RU)
    val t = NData.iso(Calendar.getInstance())
    val going = t >= q.start && t <= q.end
    fun pct(v: Double?) = if (v == null) "—" else "${v.roundToInt()}%"

    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Header(pal, "Оценки за четверть") }
        if (all.isEmpty()) { item { NoData(pal, data) }; return@LazyColumn }
        item { QSeg(pal, data, q.n, false) { qQ = it } }
        item { Summary(pal, "${q.n} четверть · ${ddmm(q.start)}–${ddmm(q.end)}" + if (going) " · идёт сейчас" else "", L) }
        if (rows.isEmpty()) { item { Text("За эту четверть оценок пока нет", color = pal.mut, modifier = Modifier.padding(20.dp)) }; return@LazyColumn }
        item { H3(pal, "По предметам") }
        items(rows) { (s, r) ->
            CardBox(pal) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s, color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (r.total == null) {
                            Text(
                                if (r.cr.isNotEmpty()) "Зачёт/незачёт · ${plural(r.cr.size, "отметка", "отметки", "отметок")}" else "Оценивается зачётом · отметок пока нет",
                                color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp),
                            )
                            if (r.cr.isNotEmpty()) ChipsWithDates(r.cr.reversed())
                        } else {
                            val det = "ФО ${pct(r.pf)}" + (if (r.fo.isNotEmpty()) " (${r.fo.size} оц.)" else "") + " · " +
                                (if (r.sor.isNotEmpty()) "СОР: ${r.sor.size}" else "СОР пока нет") + " · " +
                                (if (r.soch.isNotEmpty()) "СОЧ есть" else if (going) "СОЧ ещё нет" else "СОЧ не было")
                            Text(det, color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                            if (r.sor.isNotEmpty() || r.soch.isNotEmpty()) ChipsWithDates((r.soch + r.sor).sortedByDescending { it.d })
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    if (r.total == null) {
                        val fail = r.cr.any { !it.pass }
                        Pill(if (fail) "незачёт" else "зачёт", if (fail) Pal.gradeColor(2) else if (r.cr.isNotEmpty()) Pal.gradeColor(5) else Pal.gradeColor(0))
                    } else {
                        val g = NData.grade(r.total)
                        Pill("${r.total}%($g)", Pal.gradeColor(g))
                    }
                }
            }
        }
        if (none.isNotEmpty()) item { Text("Пока без оценок: ${none.joinToString(", ")}", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun Pill(t: String, c: Color) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(c).padding(horizontal = 11.dp, vertical = 9.dp)) {
        Text(t, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
}
