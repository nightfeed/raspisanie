package kz.school.raspisanie8d

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Круглая кнопка звонка: эмодзи и подпись под ней. */
@Composable
private fun RoundBtn(pal: Pal, emoji: String, label: String, bg: Color, big: Boolean = false, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(if (big) 76.dp else 64.dp).bounceClick { onClick() }.clip(CircleShape).background(bg),
            contentAlignment = Alignment.Center,
        ) { Text(emoji, fontSize = if (big) 32.sp else 26.sp) }
        Text(label, color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Экран звонка: входящий (взять/отклонить), исходящий и разговор. */
@Composable
fun CallScreen(pal: Pal, ctx: Context) {
    val st = Calls.state
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(st) {
        while (st == "active") { now = SystemClock.elapsedRealtime(); delay(500) }
    }
    val green = Color(0xFF2FBF71)
    val red = Color(0xFFE5484D)
    val status = when (st) {
        "in" -> "Входящий звонок…"
        "out" -> Calls.note.ifEmpty { "Звоним…" }
        "connecting" -> Calls.note.ifEmpty { "Соединяем…" }
        "active" -> if (Calls.note.isNotEmpty()) Calls.note else mmss(now - Calls.startedAt)
        else -> Calls.note
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.size(44.dp).bounceClick { NativeHost.close(Ov.Call) }.clip(CircleShape), contentAlignment = Alignment.Center) {
                Text("⌄", color = pal.ink, fontSize = 28.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Avatar(Calls.peerNick, Calls.peerAva, 150.dp)
        Spacer(Modifier.height(20.dp))
        Text(Calls.peerNick, color = pal.ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(status, color = pal.mut, fontSize = 16.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1.3f))
        when (st) {
            "in" -> Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                RoundBtn(pal, "✖", "Отклонить", red, big = true) { Calls.hangup() }
                RoundBtn(pal, "📞", "Ответить", green, big = true) { Calls.accept(ctx) }
            }
            "ended" -> Spacer(Modifier.height(100.dp))
            else -> Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                RoundBtn(pal, if (Calls.muted) "🔇" else "🎤", if (Calls.muted) "Включить" else "Микрофон", if (Calls.muted) pal.pink else pal.card2) { Calls.toggleMute() }
                RoundBtn(pal, "☎", "Отбой", red, big = true) { Calls.hangup() }
                RoundBtn(pal, if (Calls.speaker) "🔊" else "🔈", "Динамик", if (Calls.speaker) pal.pink else pal.card2) { Calls.toggleSpeaker() }
            }
        }
    }
}

/** Зелёная плашка сверху, если ты в звонке, а экран звонка свёрнут. */
@Composable
fun CallBar(pal: Pal) {
    if (!Calls.busy || NativeHost.isOpen(Ov.Call)) return
    val label = when (Calls.state) {
        "in" -> "📞 Звонит ${Calls.peerNick} — нажми, чтобы ответить"
        "active" -> "📞 Идёт звонок · ${Calls.peerNick} — вернуться"
        else -> "📞 Звонок · ${Calls.peerNick} — вернуться"
    }
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp)) {
        Box(
            Modifier.fillMaxWidth().bounceClick(scale = .98f) { NativeHost.open(Ov.Call) }.clip(RoundedCornerShape(14.dp)).background(Color(0xFF2FBF71)).padding(horizontal = 14.dp, vertical = 10.dp),
        ) { Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
    }
}

/** Пока приложение открыто, а пушей нет, раз в несколько секунд спрашиваем сервер, не звонят ли нам. */
@Composable
fun CallWatcher(ctx: Context) {
    LaunchedEffect(Unit) {
        while (true) {
            if (ChatJob.appVisible && Gate.enabled(ctx) && !Calls.busy && !Push.active(ctx)) {
                val r = api(ctx, "call/incoming")
                val c = r.optJSONObject("call")
                if (c != null) Calls.incoming(ctx, c.optString("id"), c.optString("pid"), c.optString("nick"), c.optString("ava"))
            }
            delay(6000)
        }
    }
}
