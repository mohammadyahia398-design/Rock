package com.rock.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Ink switch, adapted from UI Moments (MIT): the knob springs across while the
 * accent ink spreads from where the knob started.
 * Pass onCheckedChange = null when a parent row owns the toggle (decorative switch).
 */
@Composable
fun InkSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val motion = rememberMotionEnabled()
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (motion) {
            spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)
        } else {
            snap()
        },
        label = "ink-switch"
    )
    val offTrack = MaterialTheme.colorScheme.outline
    val onTrack = MaterialTheme.colorScheme.primary
    val knob = MaterialTheme.colorScheme.surface

    val interactive = if (onCheckedChange != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(interactive).alpha(if (enabled) 1f else 0.7f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(width = 56.dp, height = 32.dp)) {
            val w = size.width
            val h = size.height
            val r = h / 2f
            val pad = 4.dp.toPx()
            val spread = progress.coerceIn(0f, 1f)
            val knobX = r + (w - h) * progress
            val clip = Path().apply {
                addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(r, r)))
            }
            clipPath(clip) {
                drawRect(offTrack)
                if (spread > 0f) {
                    drawCircle(onTrack, radius = w * 1.1f * spread, center = Offset(r, r))
                }
            }
            drawCircle(knob, radius = r - pad, center = Offset(knobX, r))
        }
    }
}
