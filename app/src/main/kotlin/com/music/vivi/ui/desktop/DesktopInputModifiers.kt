/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Enables horizontal mouse wheel / trackpad scrolling for horizontal containers:
 * - Consumes native horizontal scroll delta (`scrollDelta.x`)
 * - Consumes `Shift + vertical wheel` (`scrollDelta.y` when Shift is held)
 * - Leaves unmodified vertical wheel events unconsumed so the outer page scrolls naturally.
 */
fun Modifier.desktopHorizontalWheelScroll(
    scrollableState: ScrollableState,
): Modifier = composed {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val stepPx = with(density) { 64.dp.toPx() }

    pointerInput(scrollableState, stepPx) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Scroll) {
                    val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                    val horizontalUnits = when {
                        abs(delta.x) > 0.01f -> delta.x
                        event.keyboardModifiers.isShiftPressed && abs(delta.y) > 0.01f -> delta.y
                        else -> 0f
                    }
                    if (horizontalUnits != 0f) {
                        val deltaPx = horizontalUnits * stepPx
                        event.changes.forEach { it.consume() }
                        scope.launch {
                            scrollableState.scrollBy(deltaPx)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Intercepts mouse secondary click (right-click) to trigger desktop context menus.
 */
fun Modifier.desktopContextMenu(
    enabled: Boolean = true,
    onContextMenu: () -> Unit,
): Modifier = if (!enabled) {
    this
} else {
    pointerInput(onContextMenu) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                    event.changes.forEach { it.consume() }
                    onContextMenu()
                }
            }
        }
    }
}

/**
 * Shows a crisp keyboard focus ring during Tab / Arrow key navigation.
 */
fun Modifier.desktopFocusRing(
    shape: Shape = RoundedCornerShape(8.dp),
    color: Color? = null,
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    val ringColor = color ?: MaterialTheme.colorScheme.primary
    this
        .onFocusChanged { isFocused = it.isFocused }
        .then(
            if (isFocused) {
                Modifier.border(width = 2.dp, color = ringColor, shape = shape)
            } else {
                Modifier
            }
        )
}

/**
 * Allows adjusting volume via mouse wheel over the desktop volume bar.
 * Scroll up (negative y delta) -> +1 step; Scroll down -> -1 step.
 */
fun Modifier.desktopVolumeWheelScroll(
    onStep: (Int) -> Unit,
): Modifier = pointerInput(onStep) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Scroll) {
                val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (abs(deltaY) > 0.01f) {
                    event.changes.forEach { it.consume() }
                    onStep(if (deltaY < 0f) 1 else -1)
                }
            }
        }
    }
}

fun Modifier.desktopHandCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)
