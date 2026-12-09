/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlin.math.abs

/**
 * Enables smooth synchronous horizontal mouse-wheel / trackpad scrolling for horizontal containers:
 * - Consumes native horizontal scroll delta (`scrollDelta.x`)
 * - Consumes `Shift + vertical wheel` (`scrollDelta.y` when Shift is held)
 * - Leaves unmodified vertical wheel events unconsumed so outer page scrolling stays unobstructed.
 */
fun Modifier.desktopHorizontalWheelScroll(
    scrollableState: ScrollableState,
): Modifier = this then HorizontalWheelScrollElement(scrollableState)

private data class HorizontalWheelScrollElement(
    val scrollableState: ScrollableState,
) : ModifierNodeElement<HorizontalWheelScrollNode>() {
    override fun create(): HorizontalWheelScrollNode = HorizontalWheelScrollNode(scrollableState)
    override fun update(node: HorizontalWheelScrollNode) {
        node.scrollableState = scrollableState
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "desktopHorizontalWheelScroll"
    }
}

private class HorizontalWheelScrollNode(
    var scrollableState: ScrollableState,
) : Modifier.Node(), PointerInputModifierNode, CompositionLocalConsumerModifierNode {
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Initial || pointerEvent.type != PointerEventType.Scroll) return
        val delta = pointerEvent.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
        val horizontalUnits = when {
            abs(delta.x) > 0.01f -> delta.x
            pointerEvent.keyboardModifiers.isShiftPressed && abs(delta.y) > 0.01f -> delta.y
            else -> 0f
        }
        if (horizontalUnits != 0f) {
            val stepPx = with(currentValueOf(LocalDensity)) { 64.dp.toPx() }
            pointerEvent.changes.forEach { it.consume() }
            scrollableState.dispatchRawDelta(horizontalUnits * stepPx)
        }
    }

    override fun onCancelPointerInput() = Unit
}

/**
 * Intercepts mouse secondary click (right-click) via a zero-allocation PointerInputModifierNode.
 */
fun Modifier.desktopContextMenu(
    enabled: Boolean = true,
    onContextMenu: () -> Unit,
): Modifier = if (!enabled) this else this then DesktopContextMenuElement(onContextMenu)

private data class DesktopContextMenuElement(
    val onContextMenu: () -> Unit,
) : ModifierNodeElement<DesktopContextMenuNode>() {
    override fun create(): DesktopContextMenuNode = DesktopContextMenuNode(onContextMenu)
    override fun update(node: DesktopContextMenuNode) {
        node.onContextMenu = onContextMenu
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "desktopContextMenu"
    }
}

private class DesktopContextMenuNode(
    var onContextMenu: () -> Unit,
) : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass == PointerEventPass.Initial &&
            pointerEvent.type == PointerEventType.Press &&
            pointerEvent.buttons.isSecondaryPressed
        ) {
            pointerEvent.changes.forEach { it.consume() }
            onContextMenu()
        }
    }

    override fun onCancelPointerInput() = Unit
}

/**
 * Draws a crisp focus ring during Tab / Arrow key navigation with zero `composed {}` allocation.
 */
@Composable
fun Modifier.desktopFocusRing(
    shape: Shape = RoundedCornerShape(8.dp),
    color: Color? = null,
): Modifier {
    val resolvedColor = color ?: MaterialTheme.colorScheme.primary
    return this then DesktopFocusRingElement(shape, resolvedColor)
}

private data class DesktopFocusRingElement(
    val shape: Shape,
    val color: Color,
) : ModifierNodeElement<DesktopFocusRingNode>() {
    override fun create(): DesktopFocusRingNode = DesktopFocusRingNode(shape, color)
    override fun update(node: DesktopFocusRingNode) {
        if (node.shape != shape || node.color != color) {
            node.shape = shape
            node.color = color
            node.invalidateDraw()
        }
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "desktopFocusRing"
    }
}

private class DesktopFocusRingNode(
    var shape: Shape,
    var color: Color,
) : Modifier.Node(), FocusEventModifierNode, DrawModifierNode {
    private var isFocused = false

    override fun onFocusEvent(focusState: FocusState) {
        val next = focusState.isFocused
        if (isFocused != next) {
            isFocused = next
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!isFocused) return
        val strokeWidthPx = 2.dp.toPx()
        val halfStroke = strokeWidthPx / 2f
        val outline = shape.createOutline(
            size = Size(
                width = (size.width - strokeWidthPx).coerceAtLeast(1f),
                height = (size.height - strokeWidthPx).coerceAtLeast(1f),
            ),
            layoutDirection = layoutDirection,
            density = this,
        )
        when (outline) {
            is Outline.Rectangle -> drawRect(
                color = color,
                topLeft = Offset(halfStroke, halfStroke),
                size = outline.rect.size,
                style = Stroke(width = strokeWidthPx),
            )
            is Outline.Rounded -> {
                val rr = outline.roundRect
                drawRoundRect(
                    color = color,
                    topLeft = Offset(halfStroke + rr.left, halfStroke + rr.top),
                    size = Size(rr.width, rr.height),
                    cornerRadius = CornerRadius(rr.topLeftCornerRadius.x, rr.topLeftCornerRadius.y),
                    style = Stroke(width = strokeWidthPx),
                )
            }
            is Outline.Generic -> drawOutline(
                outline = outline,
                color = color,
                style = Stroke(width = strokeWidthPx),
            )
        }
    }
}

/**
 * Allows adjusting volume via mouse wheel over the desktop volume bar without `composed {}`.
 */
fun Modifier.desktopVolumeWheelScroll(
    onStep: (Int) -> Unit,
): Modifier = this then DesktopVolumeWheelElement(onStep)

private data class DesktopVolumeWheelElement(
    val onStep: (Int) -> Unit,
) : ModifierNodeElement<DesktopVolumeWheelNode>() {
    override fun create(): DesktopVolumeWheelNode = DesktopVolumeWheelNode(onStep)
    override fun update(node: DesktopVolumeWheelNode) {
        node.onStep = onStep
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "desktopVolumeWheelScroll"
    }
}

private class DesktopVolumeWheelNode(
    var onStep: (Int) -> Unit,
) : Modifier.Node(), PointerInputModifierNode {
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass == PointerEventPass.Initial && pointerEvent.type == PointerEventType.Scroll) {
            val deltaY = pointerEvent.changes.firstOrNull()?.scrollDelta?.y ?: 0f
            if (abs(deltaY) > 0.01f) {
                pointerEvent.changes.forEach { it.consume() }
                onStep(if (deltaY < 0f) 1 else -1)
            }
        }
    }

    override fun onCancelPointerInput() = Unit
}

/**
 * Tracks when a Compose text input holds focus so single-key shortcuts (Spacebar, M, S, R, ...)
 * yield cleanly while typing and restore immediately on blur or detach.
 */
fun Modifier.desktopTrackTextFocus(
    desktopState: DesktopShellState,
): Modifier = this then TrackTextFocusElement(desktopState)

private data class TrackTextFocusElement(
    val desktopState: DesktopShellState,
) : ModifierNodeElement<TrackTextFocusNode>() {
    override fun create(): TrackTextFocusNode = TrackTextFocusNode(desktopState)
    override fun update(node: TrackTextFocusNode) {
        node.desktopState = desktopState
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "desktopTrackTextFocus"
    }
}

private class TrackTextFocusNode(
    var desktopState: DesktopShellState,
) : Modifier.Node(), FocusEventModifierNode {
    private var hasFocus = false

    override fun onFocusEvent(focusState: FocusState) {
        hasFocus = focusState.isFocused
        desktopState.isTextInputFocused = hasFocus
    }

    override fun onDetach() {
        if (hasFocus) {
            hasFocus = false
            desktopState.isTextInputFocused = false
        }
    }
}

fun Modifier.desktopHandCursor(): Modifier = pointerHoverIcon(PointerIcon.Hand)

/**
 * Remembers an exact-pixel [ImageRequest] sized to match the visual slot so Coil decodes
 * memory-efficient bitmaps instead of multi-megabyte full-resolution covers during fast scrolling.
 */
@Composable
fun rememberSizedImageRequest(
    data: Any?,
    size: Dp,
): ImageRequest {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    return remember(context, data, px) {
        ImageRequest.Builder(context)
            .data(data)
            .size(px, px)
            .crossfade(120)
            .build()
    }
}
