package kz.school.raspisanie8d

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TT_MAX = 10
private val TT_DAYS = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт")
private val TT_DAYS_FULL = arrayOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница")

/** Фото расписания: до 1600 px по большей стороне, поворот по EXIF, JPEG → base64. */
private fun ttPic(c: Context, uri: android.net.Uri): String? = try {
    val cr = c.contentResolver
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
    var ss = 1; while (maxOf(o.outWidth, o.outHeight) / (ss * 2) >= 1600) ss *= 2
    var bm = cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = ss }) }!!
    val rot = try { cr.openInputStream(uri)?.use { android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) } ?: 1 } catch (_: Exception) { 1 }
    val deg = when (rot) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
    val k = minOf(1f, 1600f / maxOf(bm.width, bm.height))
    if (deg != 0f || k < 1f) {
        val mx = android.graphics.Matrix().apply { postScale(k, k); postRotate(deg) }
        bm = android.graphics.Bitmap.createBitmap(bm, 0, 0, bm.width, bm.height, mx, true)
    }
    val out = java.io.ByteArrayOutputStream(); bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
    android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
} catch (_: Throwable) { null }

/** «8.00», «8:0», «08:00» → «08:00»; не время — "". */
private fun ttTime(s: String): String {
    val m = Regex("^\\s*(\\d{1,2})\\s*[:.\\-]\\s*(\\d{1,2})\\s*$").find(s) ?: return ""
    val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
    if (h > 23 || mi > 59) return ""
    return "%02d:%02d".format(h, mi)
}

/** Поля экрана: звонки и уроки по дням (TT_MAX строк, видно n). */
private class TtForm {
    val n = mutableIntStateOf(7)
    val t = Array(TT_MAX) { arrayOf(mutableStateOf(""), mutableStateOf("")) }
    val d = Array(5) { Array(TT_MAX) { arrayOf(mutableStateOf(""), mutableStateOf("")) } }

    /** Заполнить из того, что сейчас показывает приложение. */
    fun fromCurrent() {
        val times = Schedule.TIMES
        var cnt = 0
        for (row in Schedule.LESSONS) cnt = maxOf(cnt, row.size)
        n.intValue = if (Schedule.empty()) minOf(maxOf(times.size, 1), TT_MAX) else cnt.coerceIn(1, TT_MAX)
        for (i in 0 until TT_MAX) {
            t[i][0].value = times.getOrNull(i)?.get(0) ?: ""; t[i][1].value = times.getOrNull(i)?.get(1) ?: ""
        }
        for (k in 0 until 5) for (i in 0 until TT_MAX) {
            val l = Schedule.LESSONS.getOrNull(k)?.getOrNull(i)
            val s = l?.get(0) ?: ""
            d[k][i][0].value = if (s == "Окно") "" else s
            d[k][i][1].value = if (s == "Окно" || l?.get(1) == "—") "" else l?.get(1) ?: ""
        }
    }

    /** Заполнить из ответа ИИ по фото. Звонки, которых на фото нет, остаются прежними. */
    fun fromJson(o: JSONObject) {
        val ta = o.optJSONArray("times") ?: JSONArray()
        val da = o.optJSONArray("days") ?: JSONArray()
        var cnt = minOf(ta.length(), TT_MAX)
        for (k in 0 until minOf(5, da.length())) cnt = maxOf(cnt, minOf(da.optJSONArray(k)?.length() ?: 0, TT_MAX))
        if (cnt > 0) n.intValue = cnt
        for (i in 0 until minOf(ta.length(), TT_MAX)) {
            val a = ta.optJSONArray(i) ?: continue
            val s = ttTime(a.optString(0)); val e = ttTime(a.optString(1))
            if (s.isNotEmpty()) t[i][0].value = s
            if (e.isNotEmpty()) t[i][1].value = e
        }
        for (k in 0 until 5) {
            val a = da.optJSONArray(k)
            for (i in 0 until TT_MAX) {
                val l = a?.optJSONArray(i)
                d[k][i][0].value = l?.optString(0)?.trim()?.take(40) ?: ""
                d[k][i][1].value = l?.optString(1)?.trim()?.take(20) ?: ""
            }
        }
    }

    /** Что не так (или "" — можно сохранять). */
    fun problem(): String {
        for (i in 0 until n.intValue) {
            val s = ttTime(t[i][0].value); val e = ttTime(t[i][1].value)
            if (s.isEmpty() || e.isEmpty()) return "Заполни время ${i + 1} урока, например 08:00 и 08:45"
            if (e <= s) return "У ${i + 1} урока конец раньше начала"
            if (i > 0 && s < ttTime(t[i - 1][1].value)) return "${i + 1} урок начинается раньше, чем кончается ${i}"
        }
        var any = false
        for (k in 0 until 5) for (i in 0 until n.intValue) if (d[k][i][0].value.isNotBlank()) any = true
        if (!any) return "Впиши хотя бы один урок"
        return ""
    }

    fun toJson(): JSONObject {
        val ta = JSONArray(); val da = JSONArray()
        for (i in 0 until n.intValue) ta.put(JSONArray().put(ttTime(t[i][0].value)).put(ttTime(t[i][1].value)))
        for (k in 0 until 5) {
            val a = JSONArray()
            for (i in 0 until n.intValue) a.put(JSONArray().put(d[k][i][0].value.trim()).put(d[k][i][1].value.trim()))
            da.put(a)
        }
        return JSONObject().put("times", ta).put("days", da)
    }
}

@Composable
private fun TtCell(pal: Pal, st: MutableState<String>, hint: String, modifier: Modifier, max: Int) {
    Field(pal, st.value, { st.value = it }, hint, modifier, max = max)
}

/** Экран «Расписание класса»: владелец, совладельцы и админы заполняют уроки, кабинеты и звонки — вручную или по фото. */
@Composable
fun TtEditScreen(pal: Pal, ctx: Context) {
    val scope = rememberCoroutineScope()
    val f = remember { TtForm().apply { fromCurrent() } }
    var day by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var sure by remember { mutableStateOf(false) }
    val can by LessonOvr.can
    val ok by LessonOvr.baseOk
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "photo"; err = ""
        scope.launch {
            val img = withContext(Dispatchers.IO) { ttPic(ctx, uri) }
            if (img == null) { busy = ""; err = "Не получилось открыть фото"; return@launch }
            val r = api(ctx, "lessons/photo", JSONObject().put("img", img))
            busy = ""
            val b = r.optJSONObject("base")
            if (!r.optBoolean("ok") || b == null) { err = r.optString("error", "Не получилось прочитать расписание с фото"); return@launch }
            f.fromJson(b); day = 0; sure = false
            NativeHost.haptic()
            NativeHost.toast("📷 Прочитал фото. Проверь каждый день и сохрани")
        }
    }
    fun save() {
        val p = f.problem()
        if (p.isNotEmpty()) { err = p; return }
        if (!sure) { sure = true; err = ""; return }
        busy = "save"; err = ""
        scope.launch {
            val r = api(ctx, "lessons/base", JSONObject().put("base", f.toJson()))
            busy = ""; sure = false
            if (!r.optBoolean("ok")) { err = r.optString("error", "Не получилось сохранить"); return@launch }
            LessonOvr.save(ctx, r)
            NativeHost.haptic()
            NativeHost.toast("✅ Расписание сохранено для всего класса")
            NativeHost.close(Ov.TtEdit); NativeHost.refresh()
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(pal, "📅 Расписание класса", "увидят все одноклассники", { NativeHost.close(Ov.TtEdit) })
        if (!can || !ok) {
            Column(Modifier.padding(14.dp)) {
                Msg(pal, if (!can) "Менять расписание могут только владелец, совладельцы и админы." else "Сервер класса пока не умеет хранить расписание. Владельцу нужно обновить сервер.", null) {}
            }
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                CardBox(pal) {
                    Column {
                        Text("📷 Заполнить по фото", color = pal.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Сфотографируй бумажное расписание ровно и при свете. ИИ впишет уроки, кабинеты и звонки, а ты проверишь.", color = pal.mut, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Btn(pal, if (busy == "photo") "Читаю фото… до минуты" else "Выбрать фото", Modifier.fillMaxWidth(), kind = 0, enabled = busy.isEmpty()) {
                            try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } catch (_: Exception) { NativeHost.toast("Галерея не открылась") }
                        }
                    }
                }
            }
            item { Sec(pal, "🔔 Звонки") }
            for (i in 0 until f.n.intValue) item(key = "t$i") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${i + 1}", color = pal.mut, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                    TtCell(pal, f.t[i][0], "08:00", Modifier.weight(1f), 5)
                    Text("–", color = pal.mut, fontSize = 15.sp)
                    TtCell(pal, f.t[i][1], "08:45", Modifier.weight(1f), 5)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (f.n.intValue < TT_MAX) SmallBtn(pal, "＋ Урок") { f.n.intValue++; sure = false }
                    if (f.n.intValue > 1) SmallBtn(pal, "－ Последний урок") { f.n.intValue--; sure = false }
                }
            }
            item { Sec(pal, "📚 Уроки") }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (k in 0 until 5) SmallBtn(pal, TT_DAYS[k], on = day == k) { day = k }
                }
            }
            item { Text(TT_DAYS_FULL[day] + ". Пустой предмет — окно или урока нет.", color = pal.mut, fontSize = 12.sp) }
            for (i in 0 until f.n.intValue) item(key = "d$day-$i") {
                Column {
                    Text("${i + 1} урок · ${ttTime(f.t[i][0].value).ifEmpty { "—" }}–${ttTime(f.t[i][1].value).ifEmpty { "—" }}", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TtCell(pal, f.d[day][i][0], "Предмет", Modifier.weight(1.7f), 40)
                        TtCell(pal, f.d[day][i][1], "Каб.", Modifier.weight(1f), 20)
                    }
                }
            }
            item {
                Column {
                    if (err.isNotEmpty()) Text("😕 $err", color = pal.pink, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
                    Btn(pal, if (busy == "save") "Сохраняю…" else if (sure) "Точно сохранить? Нажми ещё раз" else "💾 Сохранить для всего класса", Modifier.fillMaxWidth(), kind = 0, enabled = busy.isEmpty()) { save() }
                    Text("Все отдельные правки уроков («только на дату» и «каждую неделю») при сохранении сбросятся, потому что расписание заменится целиком.", color = pal.mut, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}
