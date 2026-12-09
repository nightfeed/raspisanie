package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject

/** Регистрация через Telegram-бота, ожидание одобрения, бан и техработы — экран поверх всего. */
@Composable
fun GateLayer(pal: Pal, ctx: Context) {
    if (!Gate.enabled(ctx)) return
    val info = remember { Gate.info(ctx) }
    val res by NativeHost.gate
    var status by remember { mutableStateOf(info.optString("status")) }
    var maint by remember { mutableStateOf("") }
    var isMaint by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    LaunchedEffect(res) {
        val r = res ?: return@LaunchedEffect
        if (r.optString("status") == "error") { msg = r.optString("msg"); if (status != "pending") status = "none"; return@LaunchedEffect }
        var st = r.optString("status")
        // база Cloudflare до минуты может отдавать старый ответ: если заявку уже отправили — ждём
        if (status == "pending" && (st == "none" || st == "new")) st = "pending"
        val off = r.optBoolean("offline")
        val m = r.optJSONObject("maint")
        isMaint = m != null && st == "approved"
        maint = m?.optString("text") ?: ""
        status = st
        msg = if (off && (st != "approved" || isMaint)) "Нет интернета — проверю, когда появится" else ""
    }
    val locked = status != "approved" || isMaint
    // пока закрыто — проверяем сами время от времени
    LaunchedEffect(locked, status, isMaint) {
        if (!locked) return@LaunchedEffect
        val every = when { isMaint -> 20000L; status == "banned" -> 30000L; status == "pending" -> 5000L; else -> 8000L }
        while (true) { delay(every); NativeHost.act?.gateCheck() }
    }
    AnimatedVisibility(locked, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().background(pal.bg).clickable(remember { MutableInteractionSource() }, null) {}.statusBarsPadding().imePadding()) {
            FxLayer(pal, "aurora", true)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val bob = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { while (true) { bob.animateTo(1f, androidx.compose.animation.core.tween(1600)); bob.animateTo(0f, androidx.compose.animation.core.tween(1600)) } }
                Text(
                    when { isMaint -> "🛠"; status == "banned" -> "⛔"; status == "pending" -> "⏳"; else -> "👋" }, fontSize = 64.sp,
                    modifier = Modifier.padding(bottom = 12.dp).graphicsLayer { translationY = -10f * bob.value * density },
                )
                val (title, text) = when {
                    isMaint -> "🛠 Технические работы" to "Приложение временно закрыто. Как только закончат, всё откроется само."
                    status == "banned" -> "Доступ закрыт" to "Это устройство заблокировано. Если это ошибка — напиши админу и назови HWID ниже."
                    status == "pending" -> "Ждём одобрения" to "В Telegram нажми «Start» у бота. Как только админ одобрит заявку — приложение откроется само."
                    else -> "Регистрация" to "Придумай ник и подтверди вход через Telegram-бота."
                }
                Text(title, color = pal.ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Text(text, color = pal.mut, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                if (isMaint && maint.isNotEmpty()) CardBox(pal, Modifier.padding(top = 14.dp)) { Text(maint, color = pal.ink, fontSize = 15.sp) }
                Spacer(Modifier.height(20.dp))
                var nick by remember { mutableStateOf(info.optString("nick")) }
                if (!isMaint && status != "banned" && status != "pending") {
                    Field(pal, nick, { nick = it }, "Твой ник", max = 20, caps = false)
                    Spacer(Modifier.height(10.dp))
                }
                if (!isMaint && status != "banned") Btn(pal, if (status == "pending") "Открыть бота ещё раз" else "Зарегистрироваться в Telegram", Modifier.fillMaxWidth(), kind = 0) {
                    if (status != "pending" && nick.trim().length < 2) { msg = "Ник — хотя бы 2 символа"; return@Btn }
                    msg = "Открываю Telegram…"
                    NativeHost.act?.gateRegister(nick.trim().ifEmpty { info.optString("nick") })
                }
                Spacer(Modifier.height(8.dp))
                Btn(pal, "Проверить", Modifier.fillMaxWidth()) { msg = "Проверяю…"; NativeHost.act?.gateCheck() }
                if (msg.isNotEmpty()) Text(msg, color = pal.mint, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
                Text("HWID: ${info.optString("hwid")}", color = pal.mut, fontSize = 11.sp, modifier = Modifier.padding(top = 24.dp))
            }
        }
    }
}


/** Есть новая версия: описание, кнопка «Обновить» с прогрессом скачивания. */
@Composable
fun UpdateSheet(pal: Pal) {
    val m by NativeHost.update
    var info by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var line by remember { mutableStateOf("") }
    var bar by remember { mutableStateOf(-1) }
    var page by remember { mutableStateOf("") }
    LaunchedEffect(m) {
        val x = m ?: return@LaunchedEffect
        when (x.optString("state")) {
            "available" -> { info = x; busy = false; val sz = x.optLong("size"); line = "Скачается прямо в приложении" + (if (sz > 0) " · %.1f МБ".format(sz / 1048576.0).replace('.', ',') else "") + ", потом откроется установка." }
            "progress" -> { bar = x.optInt("pct"); line = "Скачиваю… ${x.optInt("pct")}%" }
            "perm" -> { busy = false; line = "Разреши «Установку неизвестных приложений» для Расписания, вернись и нажми «Обновить» ещё раз." }
            "installing" -> { busy = false; bar = 100; line = "Открылась установка — нажми «Обновить» в окне Android." }
            "error" -> { busy = false; line = x.optString("msg"); page = x.optString("page") }
        }
    }
    val p by animateFloatAsState((bar.coerceAtLeast(0)) / 100f, spring(stiffness = 120f), label = "bar")
    SheetBody {
        AnimatedVisibility(true, enter = scaleIn(spring(dampingRatio = .5f)) + fadeIn()) { Text("🚀", fontSize = 48.sp) }
        SheetTitle(pal, "Новая версия ${info?.optString("ver") ?: ""}", "У тебя ${info?.optString("cur") ?: NativeHost.version()}")
        val notes = info?.optString("notes") ?: ""
        if (notes.isNotEmpty()) CardBox(pal, Modifier.padding(vertical = 8.dp)) { Text(notes, color = pal.ink, fontSize = 14.sp) }
        Text(line, color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
        if (bar >= 0) Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(pal.line)) {
            Box(Modifier.fillMaxWidth(p).height(8.dp).clip(RoundedCornerShape(4.dp)).background(pal.pink))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(pal, "Позже", Modifier.weight(1f)) { info?.let { if (!busy) NativeHost.act?.updateLater(it.optString("ver")) }; NativeHost.close(Ov.Update) }
            Btn(pal, if (busy) "Скачиваю…" else "Обновить", Modifier.weight(1f), kind = 0, enabled = !busy && info != null) {
                busy = true; bar = 0; line = "Подключаюсь…"; NativeHost.act?.updateNow()
            }
        }
        if (page.isNotEmpty()) Text("Открыть страницу загрузки", color = pal.mint, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp).bounceClick { NativeHost.act?.openReleases(page) })
    }
}
