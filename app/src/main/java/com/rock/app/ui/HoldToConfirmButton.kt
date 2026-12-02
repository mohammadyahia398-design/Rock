package com.rock.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Hold to confirm, adapted from UI Moments (MIT): fill grows from the left over
 * [holdMillis] (default 1100ms, ease .45/0/.6/1), the button presses in to .965,
 * and releasing early springs the fill back. Screen-reader users get a plain
 * click action, since a long press is not possible with TalkBack.
 */
@Composable
fun HoldToConfirmButton(
    label: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdMillis: Int = 1100
) {
    val progress = remember { Animatable(0f) }
    var pressed by remember { mutableStateOf(false) }
    val uiScope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val motion = rememberMotionEnabled()
    val currentOnConfirmed by rememberUpdatedState(onConfirmed)
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "hold-scale"
    )
    val shape = RoundedCornerShape(28.dp)
    val fill = MaterialTheme.colorScheme.primaryContainer
    val borderColor = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val textColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                drawRect(fill, size = Size(size.width * progress.value, size.height))
            }
            .border(2.dp, borderColor, shape)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) disabled()
                onClick(label = label) {
                    if (enabled) {
                        currentOnConfirmed()
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        pressed = true
                        var done = false
                        val job = uiScope.launch {
                            progress.animateTo(
                                1f,
                                tween(holdMillis, easing = CubicBezierEasing(0.45f, 0f, 0.6f, 1f))
                            )
                            done = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnConfirmed()
                            progress.animateTo(0f, tween(300))
                        }
                        tryAwaitRelease()
                        pressed = false
                        if (!done) {
                            job.cancel()
                            uiScope.launch {
                                progress.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
        )
    }
}
