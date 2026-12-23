package com.ivankovalskyi.tarai.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * How a main screen arrives (Ivan, 19.12): a soft fade-in out of a light blur (Android 12+), a burst
 * of stardust and a quiet chime. Only on the way in, never when coming back to the screen.
 */
@Composable
fun MagicEntrance(content: @Composable () -> Unit) {
    val app = LocalContainer.current
    val still = reduceMotion()
    var hasArrived by rememberSaveable { mutableStateOf(false) }
    val arriving = remember { !hasArrived }
    val arrival = remember { Animatable(if (hasArrived) 1f else 0f) }
    val dust = remember { Animatable(if (hasArrived || still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!arriving) return@LaunchedEffect
        hasArrived = true
        app.sounds.playChime(app.appState.soundEnabled)
        launch { arrival.animateTo(1f, tween(350, easing = LinearOutSlowInEasing)) }
        launch { dust.animateTo(1f, tween(800, easing = LinearEasing)) }
    }
    Box(Modifier.fillMaxSize()) {
        val blur = if (still) 0f else 6f * (1f - arrival.value)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 0.4f + 0.6f * arrival.value }
                .then(if (blur > 0f) Modifier.blur(blur.dp) else Modifier),
        ) { content() }
        if (dust.value < 1f) StardustBurst { dust.value }
    }
}

/** Golden stardust that bursts from the main button and drifts up, fading out. */
@Composable
private fun StardustBurst(progress: () -> Float) {
    val specks = remember { List(46) { Speck() } }
    Canvas(Modifier.fillMaxSize()) {
        val fraction = progress()
        val eased = 1f - (1f - fraction).pow(3)
        val center = Offset(size.width * 0.5f, size.height * 0.82f)
        for (speck in specks) {
            val distance = speck.reach * eased * size.minDimension * 0.55f
            val at = Offset(
                center.x + cos(speck.angle) * distance,
                center.y + sin(speck.angle) * distance - eased * speck.rise.dp.toPx(),
            )
            val alpha = (1f - fraction) * speck.brightness
            val radius = speck.radius.dp.toPx() * (1f - 0.5f * fraction)
            drawCircle(if (speck.pale) Theme.paleGold else Theme.gold, radius, at, alpha)
            if (speck.twinkle) {
                val ray = radius * 3
                drawLine(Theme.paleGold, at - Offset(ray, 0f), at + Offset(ray, 0f), 0.8.dp.toPx(), alpha = alpha)
                drawLine(Theme.paleGold, at - Offset(0f, ray), at + Offset(0f, ray), 0.8.dp.toPx(), alpha = alpha)
            }
        }
    }
}

private class Speck {
    /** Mostly upwards, spread wide. */
    val angle = -(PI * Random.nextDouble(0.05, 0.95)).toFloat()
    val reach = Random.nextDouble(0.25, 1.0).toFloat()
    val rise = Random.nextDouble(20.0, 90.0).toFloat()
    val radius = Random.nextDouble(1.2, 3.0).toFloat()
    val brightness = Random.nextDouble(0.6, 1.0).toFloat()
    val pale = Random.nextBoolean()
    val twinkle = Random.nextDouble() < 0.25
}
