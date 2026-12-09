package kz.school.raspisanie8d

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import kotlin.coroutines.resume

/** Математика решателя — библиотека nerdamer (JS) в невидимом движке; весь экран — Compose. */
private object SolverEngine {
    @SuppressLint("StaticFieldLeak")
    private var web: WebView? = null
    private var ready = false
    private val wait = ArrayList<() -> Unit>()

    @SuppressLint("SetJavaScriptEnabled")
    private fun init(ctx: Context) {
        if (web != null) return
        val w = WebView(ctx.applicationContext)
        w.settings.javaScriptEnabled = true
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) { ready = true; wait.forEach { it() }; wait.clear() }
        }
        w.loadDataWithBaseURL("file:///android_asset/", "<!doctype html><script src=\"nerdamer.min.js\"></script><script src=\"solver.js\"></script>", "text/html", "utf-8", null)
        web = w
    }

    suspend fun solve(ctx: Context, q: String): JSONObject = suspendCancellableCoroutine { c ->
        init(ctx)
        val run = {
            web?.evaluateJavascript("(function(){try{return JSON.stringify(Solver.solve(${JSONObject.quote(q)}))}catch(e){return JSON.stringify({ok:false,error:'Решатель не загрузился'})}})()") { v ->
                val r = try { JSONObject(JSONObject("{\"v\":$v}").optString("v")) } catch (_: Exception) { JSONObject().put("ok", false).put("error", "Не получилось") }
                if (c.isActive) c.resume(r)
            }
            Unit
        }
        if (ready) run() else wait.add(run)
    }
}

/** «Решатель»: примеры, уравнения, системы — с шагами. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SolverScreen(pal: Pal, ctx: Context) {
    val scope = rememberCoroutineScope()
    var v by remember { mutableStateOf(TextFieldValue("")) }
    var res by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun go(q0: String? = null) {
        val q = (q0 ?: v.text).trim(); if (q.isEmpty()) return
        if (q0 != null) v = TextFieldValue(q0, TextRange(q0.length))
        busy = true
        scope.launch { res = SolverEngine.solve(ctx, q); busy = false; NativeHost.haptic() }
    }
    fun ins(k: String) {
        val t = v.text; val a = v.selection.min; val z = v.selection.max
        v = if (k == "del") {
            if (a == z && a > 0) TextFieldValue(t.substring(0, a - 1) + t.substring(z), TextRange(a - 1)) else TextFieldValue(t.substring(0, a) + t.substring(z), TextRange(a))
        } else TextFieldValue(t.substring(0, a) + k + t.substring(z), TextRange(a + k.length))
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(pal, "🧮 Решатель", "уравнения, примеры, системы — с решением по шагам", { NativeHost.close(Ov.Solver) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    v, { v = it }, singleLine = true, textStyle = TextStyle(color = pal.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(pal.pink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { go() }),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(18.dp)).padding(16.dp),
                    decorationBox = { inner -> Box { if (v.text.isEmpty()) Text("2x²−5x+3=0", color = pal.mut, fontSize = 22.sp); inner() } },
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(58.dp).bounceClick(scale = .85f) { go() }.clip(RoundedCornerShape(18.dp)).background(pal.pink), contentAlignment = Alignment.Center) {
                    Text("=", color = pal.on, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((k, l) in listOf("x" to "x", "y" to "y", "²" to "x²", "^" to "xⁿ", "√(" to "√", "(" to "(", ")" to ")", "/" to "÷", "·" to "×", "=" to "=", "; " to ";", "π" to "π", "del" to "⌫"))
                    Box(Modifier.size(width = 48.dp, height = 42.dp).bounceClick(scale = .85f) { ins(k) }.clip(RoundedCornerShape(12.dp)).background(pal.card2), contentAlignment = Alignment.Center) {
                        Text(l, color = pal.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    }
            }
            Spacer(Modifier.height(14.dp))
            AnimatedContent(busy to res, transitionSpec = { (fadeIn() + slideInVertically { it / 6 }) togetherWith fadeOut() }, label = "sol") { (b, r) ->
                Column {
                    if (b) HeroBox(pal) { Text("Решаю…", color = heroInk(pal), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    else if (r != null) {
                        val ok = r.optBoolean("ok")
                        HeroBox(pal) {
                            Column {
                                Text(if (ok) r.optString("kind", "Ответ") else "Не получилось", color = heroInk(pal).copy(alpha = .8f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(if (ok) r.optString("answer") else r.optString("error"), color = heroInk(pal), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                        val steps = r.optJSONArray("steps")
                        if (ok && steps != null) for (i in 0 until steps.length()) {
                            val s = steps.optJSONObject(i) ?: continue
                            CardBox(pal, Modifier.padding(top = 8.dp).appear(i)) {
                                Column {
                                    Text("${i + 1}. ${s.optString("t")}", color = pal.mut, fontSize = 13.sp)
                                    if (s.optString("m").isNotEmpty()) Box(Modifier.horizontalScroll(rememberScrollState())) {
                                        Text(s.optString("m"), color = pal.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text("Примеры:", color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (e in listOf("2x²−5x+3=0", "x⁴−5x²+4=0", "(3/4+1/6)·12", "√72", "2x+3y=7; x−y=1", "(x+2)²")) SmallBtn(pal, e) { go(e) }
            }
            Text("Сложная задача текстом? Сфоткай её и отправь в ИИ-приложение:", color = pal.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(pal, "📷 Сфоткать", Modifier.weight(1f)) { NativeHost.act?.photoAI(true) }
                Btn(pal, "🖼 Из галереи", Modifier.weight(1f)) { NativeHost.act?.photoAI(false) }
            }
            Spacer(Modifier.navigationBarsPadding().height(20.dp))
        }
    }
    @Suppress("UNUSED_VARIABLE") val c = Color.Transparent
}
