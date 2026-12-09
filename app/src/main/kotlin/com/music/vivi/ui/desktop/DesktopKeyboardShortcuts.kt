/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import com.music.vivi.R
import com.music.vivi.extensions.toggleRepeatMode
import com.music.vivi.playback.PlayerConnection
import com.music.vivi.ui.component.BottomSheetPageState
import com.music.vivi.ui.component.MenuState
import com.music.vivi.ui.screens.Screens

class DesktopKeyboardHandler {
    var isActive: Boolean = false
    var playerConnection: PlayerConnection? = null
    var desktopState: DesktopShellState? = null
    var navController: NavHostController? = null
    var menuState: MenuState? = null
    var bottomSheetPageState: BottomSheetPageState? = null
    var onCollapseSearchDropdown: (() -> Unit)? = null

    fun handlePreComposeKeyEvent(
        event: KeyEvent,
        isTextEditorFocused: Boolean = false,
    ): Boolean {
        if (!isActive) return false

        val ctrl = event.isCtrlPressed
        val alt = event.isAltPressed
        val shift = event.isShiftPressed
        val meta = event.isMetaPressed
        val pc = playerConnection
        val ds = desktopState
        val isEditingText = isTextEditorFocused || (ds?.isTextInputFocused == true)

        // Consume both ACTION_DOWN and ACTION_UP for Spacebar when not editing text so focused
        // Compose buttons/cards never intercept Space as an accessibility click or swallow it.
        if (event.keyCode == KeyEvent.KEYCODE_SPACE && !ctrl && !alt && !shift && !meta && !isEditingText) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                pc?.togglePlayPause()
            }
            return event.action == KeyEvent.ACTION_DOWN || event.action == KeyEvent.ACTION_UP
        }

        if (event.action != KeyEvent.ACTION_DOWN) return false

        if (ctrl && !alt && !shift && !meta) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_L -> {
                    ds?.requestSearchFocus()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if (event.repeatCount == 0) pc?.seekToNext()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if (event.repeatCount == 0) pc?.seekToPrevious()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    adjustVolume(pc, +0.05f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    adjustVolume(pc, -0.05f)
                    return true
                }
                KeyEvent.KEYCODE_1 -> {
                    if (event.repeatCount == 0) navigateTopLevel(Screens.Home.route)
                    return true
                }
                KeyEvent.KEYCODE_2 -> {
                    if (event.repeatCount == 0) navigateTopLevel(Screens.Search.route)
                    return true
                }
                KeyEvent.KEYCODE_3 -> {
                    if (event.repeatCount == 0) navigateTopLevel(Screens.Library.route)
                    return true
                }
            }
        }

        if (alt && !ctrl && !shift && !meta && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    ds?.navHistory?.navigateBack()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    ds?.navHistory?.navigateForward()
                    return true
                }
            }
        }

        if (!ctrl && !alt && !shift && !meta && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_F11 -> {
                    ds?.let { it.isFullscreenPlayerOpen = !it.isFullscreenPlayerOpen }
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    pc?.togglePlayPause()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    pc?.play()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    pc?.pause()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    pc?.seekToNext()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    pc?.seekToPrevious()
                    return true
                }
            }
        }

        if (!isEditingText) {
            if (shift && !ctrl && !alt && !meta) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        seekRelative(pc, +5_000L)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        seekRelative(pc, -5_000L)
                        return true
                    }
                    KeyEvent.KEYCODE_SLASH -> {
                        if (event.repeatCount == 0) {
                            ds?.let { it.isShortcutsDialogOpen = !it.isShortcutsDialogOpen }
                        }
                        return true
                    }
                }
            }

            if (!ctrl && !alt && !shift && !meta && event.repeatCount == 0) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_M -> {
                        pc?.toggleMute()
                        return true
                    }
                    KeyEvent.KEYCODE_S -> {
                        pc?.let { conn ->
                            if (conn.shouldBlockPlaybackChanges?.invoke() != true) {
                                if (conn.isControllingRemote.value) {
                                    conn.viviConnectManager.sendCommand(
                                        com.music.vivi.connect.ConnectCommand(
                                            type = "SET_SHUFFLE",
                                            enabled = !conn.shuffleModeEnabled.value,
                                        ),
                                    )
                                } else {
                                    runCatching {
                                        conn.player.shuffleModeEnabled = !conn.player.shuffleModeEnabled
                                    }
                                }
                            }
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_R -> {
                        pc?.let { conn ->
                            if (conn.shouldBlockPlaybackChanges?.invoke() != true) {
                                if (conn.isControllingRemote.value) {
                                    conn.viviConnectManager.sendCommand(
                                        com.music.vivi.connect.ConnectCommand(type = "CYCLE_REPEAT"),
                                    )
                                } else {
                                    runCatching { conn.player.toggleRepeatMode() }
                                }
                            }
                        }
                        return true
                    }
                    KeyEvent.KEYCODE_L -> {
                        ds?.toggleRightPane(DesktopRightPaneTab.LYRICS)
                        return true
                    }
                    KeyEvent.KEYCODE_Q -> {
                        ds?.toggleRightPane(DesktopRightPaneTab.QUEUE)
                        return true
                    }
                    KeyEvent.KEYCODE_N -> {
                        ds?.toggleRightPane(DesktopRightPaneTab.NOW_PLAYING)
                        return true
                    }
                    KeyEvent.KEYCODE_F -> {
                        ds?.let { it.isFullscreenPlayerOpen = !it.isFullscreenPlayerOpen }
                        return true
                    }
                    KeyEvent.KEYCODE_SLASH -> {
                        ds?.requestSearchFocus()
                        return true
                    }
                    KeyEvent.KEYCODE_ESCAPE -> {
                        when {
                            ds?.isShortcutsDialogOpen == true -> {
                                ds.isShortcutsDialogOpen = false
                                return true
                            }
                            menuState?.isVisible == true -> {
                                menuState?.dismiss()
                                return true
                            }
                            bottomSheetPageState?.isVisible == true -> {
                                bottomSheetPageState?.dismiss()
                                return true
                            }
                            ds?.isFullscreenPlayerOpen == true -> {
                                ds.isFullscreenPlayerOpen = false
                                return true
                            }
                            else -> {
                                onCollapseSearchDropdown?.invoke()
                                return false
                            }
                        }
                    }
                }
            }
        }

        return false
    }

    /**
     * Kept for fallback overlay dismissal after Compose key routing.
     */
    fun handlePostComposeKeyEvent(event: KeyEvent): Boolean {
        if (!isActive || event.action != KeyEvent.ACTION_DOWN) return false
        val ds = desktopState
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE && event.repeatCount == 0) {
            when {
                ds?.isShortcutsDialogOpen == true -> {
                    ds.isShortcutsDialogOpen = false
                    return true
                }
                menuState?.isVisible == true -> {
                    menuState?.dismiss()
                    return true
                }
                bottomSheetPageState?.isVisible == true -> {
                    bottomSheetPageState?.dismiss()
                    return true
                }
                ds?.isFullscreenPlayerOpen == true -> {
                    ds.isFullscreenPlayerOpen = false
                    return true
                }
            }
        }
        return false
    }

    private fun navigateTopLevel(route: String) {
        val nav = navController ?: return
        val ds = desktopState
        if (ds != null) {
            ds.navigateToTopLevel(nav, route)
        } else {
            nav.navigate(route) {
                popUpTo(nav.graph.startDestinationId) { saveState = false }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    private fun seekRelative(pc: PlayerConnection?, deltaMs: Long) {
        if (pc == null) return
        if (pc.isControllingRemote.value) {
            val snap = pc.remoteSnapshot.value ?: return
            val cur = pc.viviConnectManager.estimateInterpolatedPosition(snap)
            val dur = snap.durationMs.coerceAtLeast(0L)
            val target = (cur + deltaMs).coerceIn(0L, if (dur > 0L) dur else Long.MAX_VALUE)
            pc.seekTo(target)
            return
        }
        val castHandler = runCatching { pc.service.castConnectionHandler }.getOrNull()
        if (castHandler?.isCasting?.value == true) {
            val dur = castHandler.castDuration.value.coerceAtLeast(0L)
            val target = (castHandler.castPosition.value + deltaMs).coerceIn(0L, if (dur > 0L) dur else Long.MAX_VALUE)
            castHandler.seekTo(target)
        } else {
            runCatching {
                val dur = pc.player.duration.coerceAtLeast(0L)
                val target = (pc.player.currentPosition + deltaMs).coerceIn(0L, if (dur > 0L) dur else Long.MAX_VALUE)
                pc.seekTo(target)
            }
        }
    }

    private fun adjustVolume(pc: PlayerConnection?, delta: Float) {
        if (pc == null) return
        if (pc.isControllingRemote.value) {
            val cur = pc.remoteSnapshot.value?.volume ?: 1f
            val next = (cur + delta).coerceIn(0f, 1f)
            pc.viviConnectManager.sendCommand(
                com.music.vivi.connect.ConnectCommand(type = "SET_VOLUME", volume = next),
            )
            return
        }
        val castHandler = runCatching { pc.service.castConnectionHandler }.getOrNull()
        if (castHandler?.isCasting?.value == true) {
            val next = (castHandler.castVolume.value + delta).coerceIn(0f, 1f)
            castHandler.setVolume(next)
        } else {
            if (pc.isMuted.value && delta > 0f) {
                pc.setMuted(false)
            }
            val current = pc.service.playerVolume.value
            val next = (current + delta).coerceIn(0f, 1f)
            pc.service.playerVolume.value = next
        }
    }
}

private data class ShortcutEntry(
    val keys: List<String>,
    val label: String,
)

@Composable
fun DesktopShortcutsDialog(
    onDismiss: () -> Unit,
) {
    val playbackShortcuts = listOf(
        ShortcutEntry(listOf("Space"), "Play / Pause"),
        ShortcutEntry(listOf("Ctrl", "→"), "Next track"),
        ShortcutEntry(listOf("Ctrl", "←"), "Previous track"),
        ShortcutEntry(listOf("Shift", "→"), "Seek forward 5s"),
        ShortcutEntry(listOf("Shift", "←"), "Seek backward 5s"),
        ShortcutEntry(listOf("Ctrl", "↑"), "Volume up"),
        ShortcutEntry(listOf("Ctrl", "↓"), "Volume down"),
        ShortcutEntry(listOf("M"), "Mute / Unmute"),
        ShortcutEntry(listOf("S"), "Toggle shuffle"),
        ShortcutEntry(listOf("R"), "Cycle repeat"),
    )

    val navShortcuts = listOf(
        ShortcutEntry(listOf("Ctrl", "K"), "Focus Search"),
        ShortcutEntry(listOf("/"), "Focus Search"),
        ShortcutEntry(listOf("Alt", "←"), "Navigate back"),
        ShortcutEntry(listOf("Alt", "→"), "Navigate forward"),
        ShortcutEntry(listOf("Ctrl", "1"), "Go to Home"),
        ShortcutEntry(listOf("Ctrl", "2"), "Go to Browse / Search"),
        ShortcutEntry(listOf("Ctrl", "3"), "Go to Library"),
        ShortcutEntry(listOf("N"), "Toggle Now Playing panel"),
        ShortcutEntry(listOf("Q"), "Toggle Queue panel"),
        ShortcutEntry(listOf("L"), "Toggle Lyrics panel"),
        ShortcutEntry(listOf("F"), "Fullscreen Now Playing"),
        ShortcutEntry(listOf("?"), "Show / Hide shortcuts"),
        ShortcutEntry(listOf("Esc"), "Close overlay / dialog"),
    )

    val pointerTips = listOf(
        ShortcutEntry(listOf("Shift", "Wheel"), "Scroll shelves horizontally"),
        ShortcutEntry(listOf("Right Click"), "Open item context menu"),
        ShortcutEntry(listOf("Wheel"), "Adjust volume over slider"),
        ShortcutEntry(listOf("Side Btn"), "Mouse Back / Forward"),
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(min = 520.dp, max = 780.dp)
                .heightIn(max = 640.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.desktop_shortcuts_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = stringResource(R.string.announcement_close),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ShortcutColumn(
                            heading = "Playback",
                            entries = playbackShortcuts,
                            modifier = Modifier.weight(1f),
                        )
                        ShortcutColumn(
                            heading = "Navigation & Panels",
                            entries = navShortcuts,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                    ShortcutColumn(
                        heading = "Mouse & DeX Trackpad",
                        entries = pointerTips,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutColumn(
    heading: String,
    entries: List<ShortcutEntry>,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        entries.forEach { entry ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    entry.keys.forEach { key ->
                        Box(
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
