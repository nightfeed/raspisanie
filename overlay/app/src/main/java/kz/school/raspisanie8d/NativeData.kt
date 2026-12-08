package kz.school.raspisanie8d

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/** Урок дня: время и кабинет — из бумажного расписания, оценки и задание — из BilimClass. */
data class NLesson(
    val start: String, val end: String, val subject: String, val room: String,
    val mark: String?, val credit: Boolean, val max: Double?,
    val sor: Double?, val soch: Double?, val hw: String,
)

/** Одна отметка: k = fo (за урок) | sor | soch | cr (зачёт). */
data class NMark(val d: String, val s: String, val k: String, val v: Double, val max: Double, val pass: Boolean)

data class NQuarter(val n: Int, val start: String, val end: String)

/** Данные BilimClass для нативных экранов (то же, что страница получала через getSynced). */
class NData(val connected: Boolean, val status: String, val fetchedAt: Long, private val data: JSONObject?) {

    private val days: JSONObject? = data?.optJSONObject("days")
    private val cache = HashMap<String, List<NLesson>>()

    val hasDays: Boolean get() = days != null && days.length() > 0

    fun lessonsFor(c: Calendar): List<NLesson> {
        val key = iso(c)
        cache[key]?.let { return it }
        val di = Schedule.dayIndex(c)
        val out = ArrayList<NLesson>()
        if (di >= 0) {
            val pool = ArrayList<JSONObject?>()
            days?.optJSONObject(key)?.optJSONArray("lessons")?.let { a -> for (i in 0 until a.length()) pool.add(a.optJSONObject(i)) }
            val row = Schedule.LESSONS[di]
            for (i in row.indices) {
                if (i >= Schedule.TIMES.size) break
                val subj = row[i][0]
                val k = Schedule.subjKey(subj)
                var src: JSONObject? = null
                for (j in pool.indices) {
                    val x = pool[j] ?: continue
                    if (Schedule.subjKey(x.optString("subject")) == k) { src = x; pool[j] = null; break }
                }
                out.add(
                    NLesson(
                        Schedule.TIMES[i][0], Schedule.TIMES[i][1], subj, row[i][1],
                        src?.let { markStr(it) }, src?.let { isCredit(it) } ?: false,
                        src?.optDouble("max")?.takeIf { !it.isNaN() },
                        num(src, "sor"), num(src, "soch"), src?.optString("hw", "") ?: "",
                    )
                )
            }
        }
        cache[key] = out
        return out
    }

    /** Все отметки по порядку дат. */
    val allMarks: List<NMark> by lazy {
        val out = ArrayList<NMark>()
        val d = days ?: return@lazy out
        val keys = d.keys().asSequence().toList().sorted()
        for (k in keys) {
            val a = d.optJSONObject(k)?.optJSONArray("lessons") ?: continue
            for (i in 0 until a.length()) {
                val l = a.optJSONObject(i) ?: continue
                val s = l.optString("subject")
                val m = markStr(l)
                if (m != null) {
                    if (isCredit(l)) out.add(NMark(k, s, "cr", 0.0, 0.0, creditPass(m)))
                    else m.toDoubleOrNull()?.let { v ->
                        val mx = l.optDouble("max").let { if (it.isNaN() || it <= 0) 10.0 else it }
                        out.add(NMark(k, s, "fo", v, mx, true))
                    }
                }
                num(l, "sor")?.let { v ->
                    val mx = l.optDouble("sorMax").let { if (it.isNaN() || it <= 0) maxOf(10.0, v) else it }
                    out.add(NMark(k, s, "sor", v, mx, true))
                }
                num(l, "soch")?.let { v ->
                    val mx = l.optDouble("sochMax").let { if (it.isNaN() || it <= 0) maxOf(10.0, v) else it }
                    out.add(NMark(k, s, "soch", v, mx, true))
                }
            }
        }
        out
    }

    fun subjectsIn(from: String, to: String): Set<String> {
        val set = HashSet<String>()
        val d = days ?: return set
        for (k in d.keys()) if (k >= from && k <= to) {
            val a = d.optJSONObject(k)?.optJSONArray("lessons") ?: continue
            for (i in 0 until a.length()) a.optJSONObject(i)?.optString("subject")?.let { if (it.isNotEmpty()) set.add(it) }
        }
        return set
    }

    val quarters: List<NQuarter> by lazy {
        val p = data?.optJSONArray("periods")
        val out = ArrayList<NQuarter>()
        if (p != null) for (i in 0 until p.length()) {
            val x = p.optJSONObject(i) ?: continue
            val t = x.optString("type", "")
            if (x.optString("start").isEmpty() || x.optString("end").isEmpty()) continue
            if (t.isNotEmpty() && t != "quarter") continue
            out.add(NQuarter(x.optInt("n"), x.optString("start"), x.optString("end")))
        }
        (if (out.isEmpty()) Q_FALLBACK else out).sortedBy { it.n }
    }

    fun curQuarter(): NQuarter {
        val t = iso(Calendar.getInstance())
        var q = quarters.first()
        for (x in quarters) if (x.start <= t) q = x
        return q
    }

    companion object {
        val Q_FALLBACK = listOf(
            NQuarter(1, "2026-09-01", "2026-10-25"), NQuarter(2, "2026-11-02", "2026-12-27"),
            NQuarter(3, "2027-01-11", "2027-03-20"), NQuarter(4, "2027-03-29", "2027-05-25"),
        )

        fun load(c: Context): NData = try {
            val o = JSONObject(SyncStore.forPage(c))
            NData(o.optBoolean("connected"), o.optString("status"), o.optLong("fetchedAt"), o.optJSONObject("data"))
        } catch (e: Exception) {
            NData(false, "", 0, null)
        }

        fun iso(c: Calendar): String = String.format(
            Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
        )

        private fun num(o: JSONObject?, k: String): Double? {
            if (o == null || !o.has(k) || o.isNull(k)) return null
            val v = o.opt(k)
            return when (v) {
                is Number -> v.toDouble()
                is String -> v.trim().toDoubleOrNull()
                else -> null
            }
        }

        private fun markStr(o: JSONObject): String? {
            if (!o.has("mark") || o.isNull("mark")) return null
            val v = o.opt("mark")
            val s = when (v) {
                is Number -> { val d = v.toDouble(); if (d == d.roundToInt().toDouble()) d.roundToInt().toString() else d.toString() }
                else -> v.toString().trim()
            }
            return s.ifEmpty { null }
        }

        private fun isCredit(o: JSONObject): Boolean {
            if (o.optString("mt").contains("credit", true)) return true
            val m = markStr(o) ?: return false
            return m.toDoubleOrNull() == null
        }

        fun creditPass(m: String): Boolean {
            val v = m.trim().lowercase(Locale("ru"))
            val n = v.toDoubleOrNull()
            return if (n == null) !(v.startsWith("н")) else n > 0
        }

        /** 10-балльная → пятибалльная: 9–10 → 5, 6–8 → 4, 5 → 3, ниже → 2 */
        fun g10(v: Double) = if (v >= 9) 5 else if (v >= 6) 4 else if (v >= 5) 3 else 2
        /** СОР/СОЧ по проценту */
        fun gPct(v: Double, max: Double): Int { val p = (v / max * 100).roundToInt(); return if (p >= 85) 5 else if (p >= 65) 4 else if (p >= 40) 3 else 2 }
        fun grade(p: Int) = if (p >= 85) 5 else if (p >= 65) 4 else if (p >= 40) 3 else 2
    }
}

/** Итог за четверть по предмету (формула BilimClass): ФО 50% + (СОР и СОЧ) 50%. */
class QCalc(xs: List<NMark>) {
    val fo = xs.filter { it.k == "fo" }
    val sor = xs.filter { it.k == "sor" }
    val soch = xs.filter { it.k == "soch" }
    val cr = xs.filter { it.k == "cr" }
    val pf: Double? = if (fo.isEmpty()) null else fo.sumOf { it.v / it.max } / fo.size * 100
    val ps: Double? = if (sor.isEmpty()) null else sor.sumOf { it.v } / sor.sumOf { it.max } * 100
    val pc: Double? = if (soch.isEmpty()) null else soch.sumOf { it.v } / soch.sumOf { it.max } * 100
    val total: Int? = run {
        val sum = if (ps != null && pc != null) (ps + pc) / 2 else ps ?: pc
        val t = if (pf != null && sum != null) pf * .5 + sum * .5 else pf ?: sum
        t?.roundToInt()
    }
}

fun plural(n: Int, a: String, b: String, c: String): String {
    val m10 = n % 10; val m100 = n % 100
    return "$n " + if (m10 == 1 && m100 != 11) a else if (m10 in 2..4 && (m100 < 10 || m100 >= 20)) b else c
}

fun nMarks(n: Int) = plural(n, "оценка", "оценки", "оценок")
fun ddmm(k: String) = k.substring(8, 10) + "." + k.substring(5, 7)

@Suppress("unused")
private fun JSONArray.isEmptyArr() = length() == 0
