package kz.school.raspisanie8d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val SAY = listOf("Не пропусти урок! 🦉", "С наступающим! 🎄", "Ху-ху ❄️", "Домашку сделал? 📚", "Ещё чуть-чуть — и каникулы ⛄")

/** Совёнок-талисман в новогодней шапке: тихонько покачивается, по нажатию подпрыгивает. */
@Composable
fun Mascot(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val hop = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }
    val busy = remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val bob = if (Perf.lite) null else rememberInfiniteTransition(label = "owl").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "bob")
    Image(
        painterResource(R.drawable.mascot), "Совёнок",
        modifier.size(size, size * 1.1f)
            .graphicsLayer {
                val b = bob?.value ?: 0f
                translationY = -hop.value * size.toPx() * .9f - b * 1.5.dp.toPx()
                val s = squash.value
                scaleX = 1f + .18f * s; scaleY = 1f - .16f * s
                rotationZ = (b - .5f) * 4f
                transformOrigin = TransformOrigin(.5f, 1f)
            }
            .clickable(remember { MutableInteractionSource() }, null) {
                if (busy.value) return@clickable
                busy.value = true
                NativeHost.haptic()
                scope.launch {
                    // присел — прыжок по дуге — приземлился с пружинкой
                    squash.animateTo(1f, tween(90))
                    launch { squash.animateTo(-.6f, tween(120)) }
                    hop.animateTo(1f, tween(260, easing = LinearOutSlowInEasing))
                    hop.animateTo(0f, tween(240, easing = FastOutLinearInEasing))
                    squash.snapTo(.8f)
                    squash.animateTo(0f, spring(dampingRatio = .35f, stiffness = 500f))
                    NativeHost.toast(SAY.random())
                    busy.value = false
                }
            },
    )
}
