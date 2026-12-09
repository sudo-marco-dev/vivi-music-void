/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import android.os.Build
import android.view.PointerIcon as AndroidPointerIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Interactive 8dp hit-target vertical splitter between desktop shell panes.
 * Supports 1:1 horizontal drag resizing, hover highlight + double-arrow cursor,
 * and double-click to reset to default width.
 */
@Composable
fun DesktopPaneSplitter(
    onDragStart: () -> Unit,
    onDragDeltaDp: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDoubleClickReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isDragging by remember { mutableStateOf(false) }

    val resizeIcon = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            PointerIcon(
                AndroidPointerIcon.getSystemIcon(
                    context,
                    AndroidPointerIcon.TYPE_HORIZONTAL_DOUBLE_ARROW,
                ),
            )
        } else {
            PointerIcon.Hand
        }
    }

    val active = isHovered || isDragging

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(8.dp)
            .fillMaxHeight()
            .hoverable(interactionSource)
            .pointerHoverIcon(resizeIcon)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onDoubleClickReset() },
                )
            }
            .pointerInput(density) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        onDragStart()
                    },
                    onDragCancel = {
                        isDragging = false
                        onDragEnd()
                    },
                    onDragEnd = {
                        isDragging = false
                        onDragEnd()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val deltaDp = with(density) { dragAmount.toDp().value }
                        onDragDeltaDp(deltaDp)
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .width(if (active) 3.dp else 1.5.dp)
                .height(if (active) 64.dp else 32.dp)
                .clip(CircleShape)
                .background(
                    if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                    },
                ),
        )
    }
}
