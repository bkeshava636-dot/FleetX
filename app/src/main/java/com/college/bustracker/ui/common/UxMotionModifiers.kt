package com.college.bustracker.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * UX Motion & UI Principles helpers for FleetX Compose UI:
 * - Snappy 100ms press scale (Principle #1, #8, #17 interruptible)
 * - Damped follow-through spring (Principle #4: damping ~0.8)
 * - 48dp minimum touch target (Principle #12: Fitts's law)
 * - Tabular numerals ("tnum") to prevent digit jitter (UI Principles #3, #6)
 */
object FleetXMotion {
    val TabularTextStyle = TextStyle(fontFeatureSettings = "tnum")

    fun <T> followThroughSpring() = spring<T>(
        dampingRatio = 0.8f,
        stiffness = Spring.StiffnessMediumLow
    )

    val CardSizeSpring = spring<IntSize>(
        dampingRatio = 0.8f,
        stiffness = Spring.StiffnessMediumLow
    )
}

fun Modifier.fleetXCardMotion(): Modifier =
    this.animateContentSize(animationSpec = FleetXMotion.CardSizeSpring)

fun Modifier.fleetXTouchTarget(): Modifier =
    this.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)

fun Modifier.fleetXPressFeedback(pressedScale: Float = 0.97f): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    isPressed = true
                    tryAwaitRelease()
                    isPressed = false
                }
            )
        }
}
