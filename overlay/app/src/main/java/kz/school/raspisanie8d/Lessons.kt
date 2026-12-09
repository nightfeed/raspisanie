package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Правки расписания для всего класса (меняют владелец, совладельцы и админы).
 * Сервер хранит { v, perm: {"день|урок": правка}, date: {"ГГГГ-ММ-ДД|урок": правка} },
 * правка = { s: предмет, r: кабинет, off: 1 если урока нет, by: кто поменял }. Пустое поле — как в бумажном расписании.
 * Правка на дату важнее постоянной. Копия лежит в настройках — работает без сети и в виджете.
 */
object LessonOvr {
    private const val KEY = "lesson_ovr"
    @Volatile private var cur: JSONObject? = null
    /** Может ли этот телефон менять расписание (приходит с сервера). */
    val can = mutableStateOf(false)

    private fun prefs(c: Context) = c.getSharedPreferences(ScheduleWidget.PREFS, Context.MODE_PRIVATE)

    private fun data(c: Context?): JSONObject {
        cur?.let { return it }
        val j = try { JSONObject(c?.let { prefs(it).getString(KEY, "") } ?: "") } catch (e: Exception) { JSONObject() }
        if (c != null) { cur = j; can.value = j.optBoolean("can") }
        return j
    }

    /** Прочитать сохранённые правки заранее (до первого экрана). */
    fun warm(c: Context) { data(c) }

    /** Правка для урока i дня di (0..4) на дату iso, или null. */
    @JvmStatic fun of(c: Context?, iso: String, di: Int, i: Int): JSONObject? {
        val d = data(c)
        return d.optJSONObject("date")?.optJSONObject("$iso|$i") ?: d.optJSONObject("perm")?.optJSONObject("$di|$i")
    }

    /** Есть ли постоянная правка (на каждую неделю). */
    fun perm(c: Context?, di: Int, i: Int): JSONObject? = data(c).optJSONObject("perm")?.optJSONObject("$di|$i")
    fun dated(c: Context?, iso: String, i: Int): JSONObject? = data(c).optJSONObject("date")?.optJSONObject("$iso|$i")

    /** Сохранить ответ сервера. true — правки поменялись и экран надо перерисовать. */
    fun save(c: Context, r: JSONObject): Boolean {
        val j = JSONObject().put("v", r.optLong("v")).put("can", r.optBoolean("can"))
            .put("perm", r.optJSONObject("perm") ?: JSONObject()).put("date", r.optJSONObject("date") ?: JSONObject())
        val old = data(c)
        can.value = j.optBoolean("can")
        if (old.optLong("v", -1) == j.optLong("v") && old.optBoolean("can") == j.optBoolean("can") && old.has("perm")) return false
        prefs(c).edit().putString(KEY, j.toString()).apply()
        cur = j
        try { ScheduleWidget.updateAll(c) } catch (e: Throwable) {}
        return old.optLong("v", -1) != j.optLong("v")
    }

    /** Подтянуть правки с сервера; при изменении — перерисовать всё. */
    suspend fun sync(c: Context) {
        if (!Gate.enabled(c)) return
        val r = api(c, "lessons")
        if (r.optBoolean("ok") && save(c, r)) NativeHost.refresh()
    }
}

/** Карточка в листе урока (только владелец, совладельцы и админы): поменять предмет/кабинет или отменить урок для всех. */
@androidx.compose.runtime.Composable
fun LessonEdit(pal: Pal, ctx: Context, o: Ov.Hw) {
    val p = o.date.split("-")
    val cal = java.util.Calendar.getInstance().apply { clear(); set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
    val di = Schedule.dayIndex(cal)
    if (di < 0 || o.i !in Schedule.LESSONS[di].indices) return
    val orig = Schedule.LESSONS[di][o.i]
    var open by androidx.compose.runtime.remember { mutableStateOf(false) }
    val dated = LessonOvr.dated(ctx, o.date, o.i)
    val perm = LessonOvr.perm(ctx, di, o.i)
    val curO = dated ?: perm
    var every by androidx.compose.runtime.remember { mutableStateOf(dated == null && perm != null) }
    var subj by androidx.compose.runtime.remember { mutableStateOf(curO?.optString("s")?.takeIf { it.isNotEmpty() } ?: orig[0]) }
    var room by androidx.compose.runtime.remember { mutableStateOf(curO?.optString("r")?.takeIf { it.isNotEmpty() } ?: orig[1]) }
    var off by androidx.compose.runtime.remember { mutableStateOf(curO?.optInt("off") == 1) }
    var busy by androidx.compose.runtime.remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val wd = arrayOf("понедельник", "вторник", "среду", "четверг", "пятницу")[di]
    fun send(reset: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val b = JSONObject().put("date", o.date).put("i", o.i).put("wd", di).put("every", every).put("reset", reset)
                .put("s", if (subj.trim() == orig[0]) "" else subj.trim()).put("r", if (room.trim() == orig[1]) "" else room.trim()).put("off", if (off) 1 else 0)
            val r = api(ctx, "lessons/set", b)
            busy = false
            if (!r.optBoolean("ok")) { NativeHost.toast(r.optString("error", "Не получилось")); return@launch }
            LessonOvr.save(ctx, r); NativeHost.haptic()
            NativeHost.toast(if (reset) "Вернул как в расписании" else "✅ Расписание поменялось у всего класса")
            NativeHost.close(o); NativeHost.refresh()
        }
    }
    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(top = 8.dp)) {
        if (!open) {
            Btn(pal, if (curO != null) "✏️ Урок изменён — поправить" else "✏️ Изменить урок для всего класса", androidx.compose.ui.Modifier.fillMaxWidth()) { open = true }
            return@Column
        }
        CardBox(pal) {
            androidx.compose.foundation.layout.Column {
                Text("Изменить для всего класса", color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("${o.i + 1} урок · по бумажному: ${orig[0]}, каб. ${orig[1]}", color = pal.mut, fontSize = 12.sp, modifier = androidx.compose.ui.Modifier.padding(bottom = 8.dp))
                Field(pal, subj, { subj = it }, "Предмет", max = 40)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
                Field(pal, room, { room = it }, "Кабинет (например 305 или с/з)", max = 20)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    SmallBtn(pal, "Только ${o.date.substring(8)}.${o.date.substring(5, 7)}", on = !every) { every = false }
                    SmallBtn(pal, "Каждый $wd".replace("Каждый среду", "Каждую среду").replace("Каждый пятницу", "Каждую пятницу"), on = every) { every = true }
                }
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
                SmallBtn(pal, if (off) "❌ Урока не будет" else "Урок будет", on = off) { off = !off }
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(10.dp))
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    if (curO != null) Btn(pal, "↩ Как было", androidx.compose.ui.Modifier.weight(1f), kind = 2, enabled = !busy) { send(true) }
                    Btn(pal, if (busy) "Сохраняю…" else "💾 Сохранить", androidx.compose.ui.Modifier.weight(1f), kind = 0, enabled = !busy && subj.isNotBlank()) { send(false) }
                }
                val by = curO?.optString("by").orEmpty()
                Text("Увидят все в приложении и в виджете." + if (by.isNotEmpty()) " Последним менял(а): $by" else "", color = pal.mut, fontSize = 11.sp, modifier = androidx.compose.ui.Modifier.padding(top = 6.dp))
            }
        }
    }
}
