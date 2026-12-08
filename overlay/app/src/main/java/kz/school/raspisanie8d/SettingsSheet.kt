package kz.school.raspisanie8d

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.util.Calendar

private val COLORS = listOf(
    "#e0388f", "#ff5c8a", "#f9a8d4", "#ff6f61", "#ef4444", "#ff7a1a", "#ffab91", "#f5c518", "#a3e635", "#22c55e",
    "#3ddc97", "#14b8a6", "#22c3ee", "#7dd3fc", "#3b82f6", "#6366f1", "#9b5cff", "#c4b5fd", "#e5e5e5",
)
private val FX = listOf(
    "stars" to "Звёзды", "fireflies" to "Светлячки", "meteors" to "Метеоры", "aurora" to "Сияние", "lava" to "Лава-лампа",
    "bubbles" to "Пузыри", "rain" to "Дождь", "snow" to "Снег", "petals" to "Лепестки", "waves" to "Волны",
    "matrix" to "Матрица", "net" to "Созвездие", "neon" to "Неон", "off" to "Без фона",
)
private val STYLES = listOf("grad" to "Градиент", "material" to "Material 3", "glass" to "Liquid Glass", "minimal" to "Минимализм")

/** Тема хранится там же и в том же виде, что раньше сохраняла страница, — виджет и страница её понимают. */
object ThemeStore {
    private fun prefs(c: Context) = c.getSharedPreferences(ScheduleWidget.PREFS, Context.MODE_PRIVATE)

    fun json(c: Context): JSONObject = try { JSONObject(prefs(c).getString("json", "") ?: "") } catch (e: Exception) {
        JSONObject().put("accent", "#e0388f").put("fx", "stars").put("sec", "auto").put("style", "grad").put("wanim", "off").put("wv", 2)
    }

    fun get(c: Context, k: String, def: String): String = json(c).optString(k, def)

    /** Поменять одно поле темы и пересчитать цвет фона (для полос телефона и виджета). */
    fun set(c: Context, k: String, v: String) {
        val j = json(c).put(k, v)
        if (!j.has("wv")) j.put("wv", 2)
        val e = prefs(c).edit().putString("fx", j.optString("fx", "stars")).putString("style", j.optString("style", "grad"))
            .putString("sec", j.optString("sec", "auto"))
        try { e.putInt("accent", android.graphics.Color.parseColor(j.optString("accent", "#e0388f"))) } catch (_: Exception) {}
        e.commit()
        val bg = Pal.from(c).bg.toArgb()
        j.put("bg", String.format("#%06x", bg and 0xFFFFFF))
        prefs(c).edit().putString("json", j.toString()).putInt("bg", bg).apply()
    }
}

/** Настройки — нативный лист снизу (вместо старого окна страницы, которое тормозило). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(pal: Pal, data: NData, open: Boolean, ctx: Context) {
    AnimatedVisibility(open, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
        Box(
            Modifier.fillMaxSize().background(Color(0x99000000))
                .clickable(remember { MutableInteractionSource() }, null) { NativeHost.closeSettings() }
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            open,
            enter = slideInVertically(tween(260)) { it },
            exit = slideOutVertically(tween(200)) { it },
        ) {
            val style = ThemeStore.get(ctx, "style", "grad")
            val accent = ThemeStore.get(ctx, "accent", "#e0388f")
            val fx = ThemeStore.get(ctx, "fx", "stars")
            Column(
                Modifier.fillMaxWidth().heightIn(max = 640.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(pal.card2).clickable(remember { MutableInteractionSource() }, null) {}
                    .verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 22.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(pal.line))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(pal, "🧮 Решатель", Modifier.weight(1f)) { NativeHost.closeSettings(); NativeHost.goWeb(3) }
                    Btn(pal, "🌐 Браузер", Modifier.weight(1f)) { NativeHost.closeSettings(); NativeHost.goWeb(5) }
                }
                Text("Оформление", color = pal.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 18.dp, bottom = 4.dp))

                H(pal, "Стиль")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((k, n) in STYLES) {
                        val on = k == style
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(pal.card)
                                .border(if (on) 2.dp else 1.dp, if (on) pal.pink else pal.line, RoundedCornerShape(14.dp))
                                .clickable { ThemeStore.set(ctx, "style", k); NativeHost.themeChanged() }.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            StylePreview(pal, k)
                            Text(n, color = pal.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }

                H(pal, "Цвет")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (c in COLORS) {
                        val on = c.equals(accent, true)
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(c)))
                                .border(if (on) 3.dp else 0.dp, if (on) pal.ink else Color.Transparent, CircleShape)
                                .clickable { ThemeStore.set(ctx, "accent", c); NativeHost.themeChanged() }
                        )
                    }
                }

                H(pal, "Эффект фона")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((k, n) in FX) {
                        val on = k == fx
                        Box(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) pal.pink else pal.card)
                                .border(1.dp, if (on) pal.pink else pal.line, RoundedCornerShape(12.dp))
                                .clickable { ThemeStore.set(ctx, "fx", k); NativeHost.themeChanged() }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) { Text(n, color = if (on) pal.on else pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    }
                }
                Text("Эффект виден на разделах «Класс» и «Профиль» и на виджете.", color = pal.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))

                H(pal, "Свой фон")
                Btn(pal, "🎨 Нарисовать или 🖼 выбрать из галереи", Modifier.fillMaxWidth()) { NativeHost.closeSettings(); NativeHost.webBg() }

                H(pal, "BilimClass")
                val t = if (data.fetchedAt > 0) Calendar.getInstance().apply { timeInMillis = data.fetchedAt } else null
                val now = Calendar.getInstance()
                val whenTxt = t?.let {
                    (if (it.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) && it.get(Calendar.YEAR) == now.get(Calendar.YEAR)) "сегодня"
                    else "${it.get(Calendar.DAY_OF_MONTH)} ${MON[it.get(Calendar.MONTH)]}") + " в %02d:%02d".format(it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE))
                } ?: ""
                val st = when {
                    !data.connected -> "Не подключено. Нажми «Войти», войди своим логином и паролем BilimClass — оценки и задания будут обновляться сами (в фоне примерно раз в 30 минут)."
                    data.status == "login" -> "Вход в BilimClass истёк — нажми «Войти заново»." + if (whenTxt.isNotEmpty()) " Последние данные: $whenTxt." else ""
                    data.status == "fail" -> "Не получилось обновить (нет интернета?)." + if (whenTxt.isNotEmpty()) " Последние данные: $whenTxt." else ""
                    data.status == "running" -> "Обновляю…"
                    else -> "Подключено ✓ · обновлено $whenTxt"
                }
                Text(st, color = pal.mut, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (data.connected) Btn(pal, "Обновить сейчас", Modifier.weight(1f)) { NativeHost.sync() }
                    Btn(pal, if (data.connected) "Войти заново" else "Войти в BilimClass", Modifier.weight(1f)) { NativeHost.bilim() }
                }
                if (data.connected) Text(
                    "Отключить BilimClass", color = Color(0xFFFF8F7A), fontSize = 13.sp,
                    modifier = Modifier.padding(top = 12.dp).clickable { NativeHost.disconnect() },
                )

                H(pal, "Приложение")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Версия ${NativeHost.version()}", color = pal.mut, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Btn(pal, "Проверить обновления") { NativeHost.checkUpdates() }
                }

                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp)).background(pal.pink).clickable { NativeHost.closeSettings() },
                    contentAlignment = Alignment.Center,
                ) { Text("Готово", color = pal.on, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

@Composable
private fun H(pal: Pal, t: String) = Text(t, color = pal.mut, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))

@Composable
private fun Btn(pal: Pal, t: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) { Text(t, color = pal.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

/** Мини-картинка стиля. */
@Composable
private fun StylePreview(pal: Pal, k: String) {
    Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).background(pal.bg).padding(6.dp)) {
        when (k) {
            "grad" -> Column {
                Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(7.dp)).background(Brush.linearGradient(listOf(pal.pink, pal.pink2))))
                Spacer(Modifier.height(4.dp)); Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(pal.card2))
            }
            "material" -> Column {
                Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(10.dp)).background(pal.tonal).padding(5.dp)) {
                    Box(Modifier.width(26.dp).fillMaxSize().clip(CircleShape).background(pal.pink))
                }
                Spacer(Modifier.height(4.dp)); Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(pal.card2))
            }
            "glass" -> Column {
                Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(pal.pink.copy(alpha = .6f), Color(0x55FFFFFF)))).border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp)))
                Spacer(Modifier.height(4.dp)); Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0x22FFFFFF)))
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                Box(Modifier.width(20.dp).height(6.dp).background(pal.ink))
            }
        }
    }
}
