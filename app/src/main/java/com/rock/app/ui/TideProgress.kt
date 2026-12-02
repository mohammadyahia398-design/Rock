package com.rock.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Tide progress, adapted from UI Moments (MIT): a circle whose water level is
 * [fraction] (1 = full) with a gently moving wave surface. With system animations
 * off the surface stays flat.
 */
@Composable
fun TideProgress(
    fraction: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val motion = rememberMotionEnabled()
    val level by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(900),
        label = "tide-level"
    )
    val transition = rememberInfiniteTransition(label = "tide")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "tide-phase"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    val water = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val rim = MaterialTheme.colorScheme.primary

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val circle = Path().apply { addOval(Rect(0f, 0f, s, s)) }
            clipPath(circle) {
                drawRect(track)
                val surfaceY = s * (1f - level)
                val amplitude = if (motion && level > 0.02f && level < 0.98f) s * 0.025f else 0f
                val phase = if (motion) wave else 0f
                val path = Path().apply {
                    moveTo(0f, s)
                    lineTo(0f, surfaceY)
                    var x = 0f
                    while (x <= s) {
                        val y = surfaceY + amplitude * sin(phase + x / s * (3f * PI.toFloat()))
                        lineTo(x, y)
                        x += 6f
                    }
                    lineTo(s, surfaceY)
                    lineTo(s, s)
                    close()
                }
                drawPath(path, water)
            }
            drawCircle(rim, radius = s / 2f - 1.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
        }
        content()
    }
}
