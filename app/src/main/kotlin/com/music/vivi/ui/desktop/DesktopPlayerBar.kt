/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.vivi.LocalListenTogetherManager
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.extensions.toggleRepeatMode
import com.music.vivi.listentogether.RoomRole
import com.music.vivi.playback.PlayerConnection
import com.music.vivi.ui.component.PlayerSliderTrack
import com.music.vivi.utils.makeTimeString
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopPlayerBar(
    navController: NavHostController,
    desktopState: DesktopShellState,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val roleState = listenTogetherManager?.role?.collectAsState(initial = RoomRole.NONE)
    val isGuest = roleState?.value == RoomRole.GUEST

    val barBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest

    val mediaMetadata = playerConnection?.mediaMetadata?.collectAsState()?.value
    val currentSong = playerConnection?.currentSong?.collectAsState(initial = null)?.value
    val isPlaying = playerConnection?.isEffectivelyPlaying?.collectAsState()?.value ?: false
    val shuffleEnabled = playerConnection?.shuffleModeEnabled?.collectAsState()?.value ?: false
    val repeatMode = playerConnection?.repeatMode?.collectAsState()?.value ?: Player.REPEAT_MODE_OFF
    val canSkipPrevious = playerConnection?.canSkipPrevious?.collectAsState()?.value ?: false
    val canSkipNext = playerConnection?.canSkipNext?.collectAsState()?.value ?: false
    val isMuted = playerConnection?.isMuted?.collectAsState()?.value ?: false
    val playerVolume = playerConnection?.service?.playerVolume?.collectAsState()?.value ?: 1f

    val isControllingRemote = playerConnection?.isControllingRemote?.collectAsState()?.value ?: false
    val remoteSnapshot = playerConnection?.remoteSnapshot?.collectAsState()?.value

    val castHandler = remember(playerConnection) {
        runCatching { playerConnection?.service?.castConnectionHandler }.getOrNull()
    }
    val isCasting = castHandler?.isCasting?.collectAsState()?.value ?: false
    val castVolume = castHandler?.castVolume?.collectAsState()?.value ?: 1f

    val isLiked = if (isControllingRemote && remoteSnapshot != null) {
        remoteSnapshot.isLiked
    } else {
        currentSong?.song?.liked == true
    }
    val effectiveVolume = when {
        isControllingRemote && remoteSnapshot != null -> if (remoteSnapshot.isMuted) 0f else remoteSnapshot.volume
        isCasting -> castVolume
        isMuted -> 0f
        else -> playerVolume
    }

    val artInteraction = remember { MutableInteractionSource() }
    val isArtHovered by artInteraction.collectIsHoveredAsState()
    val titleInteraction = remember { MutableInteractionSource() }
    val isTitleHovered by titleInteraction.collectIsHoveredAsState()

    Column(modifier = modifier.fillMaxWidth()) {
        com.music.vivi.connect.ViviConnectBanner(
            compact = true,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        Surface(
            color = barBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                // Left: Artwork + Title + Artist + Like (28%)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(0.28f),
                ) {
                    if (mediaMetadata != null) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .hoverable(artInteraction)
                                .desktopHandCursor()
                                .desktopFocusRing(RoundedCornerShape(8.dp))
                                .clickable { desktopState.isFullscreenPlayerOpen = true },
                        ) {
                            AsyncImage(
                                model = rememberSizedImageRequest(mediaMetadata.thumbnailUrl, 56.dp),
                                contentDescription = mediaMetadata.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isArtHovered,
                                enter = fadeIn(),
                                exit = fadeOut(),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.52f)),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.fullscreen),
                                        contentDescription = stringResource(R.string.desktop_fullscreen),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mediaMetadata.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .hoverable(titleInteraction)
                                    .then(if (isTitleHovered) Modifier.basicMarquee() else Modifier)
                                    .then(
                                        if (mediaMetadata.album?.id?.isNotBlank() == true) {
                                            Modifier
                                                .desktopHandCursor()
                                                .clickable {
                                                    desktopState.isFullscreenPlayerOpen = false
                                                    navController.navigate("album/${mediaMetadata.album.id}")
                                                }
                                        } else Modifier
                                    ),
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                mediaMetadata.artists.forEachIndexed { idx, artist ->
                                    if (idx > 0) {
                                        Text(
                                            text = ",",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        modifier = Modifier.then(
                                            if (artist.id != null) {
                                                Modifier
                                                    .desktopHandCursor()
                                                    .clickable {
                                                        desktopState.isFullscreenPlayerOpen = false
                                                        navController.navigate("artist/${artist.id}")
                                                    }
                                            } else Modifier
                                        ),
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { playerConnection?.toggleLike() },
                            modifier = Modifier
                                .size(34.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(CircleShape),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isLiked) R.drawable.favorite else R.drawable.favorite_border
                                ),
                                contentDescription = null,
                                tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.music_note),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.desktop_nothing_playing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Center: Transport Controls + Isolated Seek Bar (44%)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.weight(0.44f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(
                            enabled = playerConnection != null && !isGuest,
                            onClick = {
                                playerConnection?.let { conn ->
                                    if (isControllingRemote) {
                                        conn.viviConnectManager.sendCommand(
                                            com.music.vivi.connect.ConnectCommand(
                                                type = "SET_SHUFFLE",
                                                enabled = !shuffleEnabled,
                                            ),
                                        )
                                    } else {
                                        runCatching { conn.player.shuffleModeEnabled = !shuffleEnabled }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(CircleShape),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (shuffleEnabled) R.drawable.shuffle_on else R.drawable.shuffle
                                ),
                                contentDescription = stringResource(R.string.shuffle),
                                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        IconButton(
                            enabled = playerConnection != null && !isGuest && canSkipPrevious,
                            onClick = { playerConnection?.seekToPrevious() },
                            modifier = Modifier
                                .size(34.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(CircleShape),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.skip_previous),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Surface(
                            onClick = { if (!isGuest) playerConnection?.togglePlayPause() },
                            enabled = playerConnection != null && mediaMetadata != null && !isGuest,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .size(38.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(CircleShape),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(
                                        if (isPlaying) R.drawable.pause else R.drawable.play
                                    ),
                                    contentDescription = stringResource(R.string.play),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        IconButton(
                            enabled = playerConnection != null && !isGuest && canSkipNext,
                            onClick = { playerConnection?.seekToNext() },
                            modifier = Modifier
                                .size(34.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(CircleShape),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.skip_next),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            enabled = playerConnection != null && !isGuest,
                            onClick = {
                                playerConnection?.let { conn ->
                                    if (isControllingRemote) {
                                        conn.viviConnectManager.sendCommand(
                                            com.music.vivi.connect.ConnectCommand(type = "CYCLE_REPEAT"),
                                        )
                                    } else {
                                        runCatching { conn.player.toggleRepeatMode() }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(CircleShape),
                        ) {
                            val repeatIcon = when (repeatMode) {
                                Player.REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                                Player.REPEAT_MODE_ALL -> R.drawable.repeat_on
                                else -> R.drawable.repeat
                            }
                            Icon(
                                painter = painterResource(repeatIcon),
                                contentDescription = null,
                                tint = if (repeatMode != Player.REPEAT_MODE_OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    DesktopSeekBar(
                        playerConnection = playerConnection,
                        enabled = playerConnection != null && mediaMetadata != null && !isGuest,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Right: Pane Toggles + Audio Output / Cast + In-app Volume Slider + Fullscreen (28%)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.weight(0.28f),
                ) {
                    PaneToggleButton(
                        iconRes = R.drawable.album,
                        contentDescription = stringResource(R.string.desktop_now_playing),
                        active = desktopState.rightPaneTab == DesktopRightPaneTab.NOW_PLAYING,
                        onClick = { desktopState.toggleRightPane(DesktopRightPaneTab.NOW_PLAYING) },
                    )
                    PaneToggleButton(
                        iconRes = R.drawable.lyrics,
                        contentDescription = stringResource(R.string.desktop_lyrics),
                        active = desktopState.rightPaneTab == DesktopRightPaneTab.LYRICS,
                        onClick = { desktopState.toggleRightPane(DesktopRightPaneTab.LYRICS) },
                    )
                    PaneToggleButton(
                        iconRes = R.drawable.queue_music,
                        contentDescription = stringResource(R.string.desktop_queue),
                        active = desktopState.rightPaneTab == DesktopRightPaneTab.QUEUE,
                        onClick = { desktopState.toggleRightPane(DesktopRightPaneTab.QUEUE) },
                    )

                    IconButton(
                        onClick = { desktopState.showAudioDeviceDialog = true },
                        modifier = Modifier
                            .size(32.dp)
                            .desktopHandCursor()
                            .desktopFocusRing(CircleShape),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isCasting || isControllingRemote) R.drawable.cast_connected else R.drawable.cast
                            ),
                            contentDescription = stringResource(R.string.desktop_audio_output),
                            tint = if (isCasting || isControllingRemote) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    IconButton(
                        enabled = playerConnection != null,
                        onClick = {
                            if (isCasting) {
                                castHandler?.setVolume(if (castVolume > 0f) 0f else 1f)
                            } else {
                                playerConnection?.toggleMute()
                            }
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .desktopHandCursor()
                            .desktopFocusRing(CircleShape),
                    ) {
                        val volIcon = when {
                            effectiveVolume <= 0.01f -> R.drawable.volume_off
                            effectiveVolume < 0.35f -> R.drawable.volume_mute
                            effectiveVolume < 0.7f -> R.drawable.volume_down
                            else -> R.drawable.volume_up
                        }
                        Icon(
                            painter = painterResource(volIcon),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    DesktopVolumeSlider(
                        volume = effectiveVolume,
                        enabled = playerConnection != null,
                        onVolumeChange = { newVolume ->
                            val clamped = newVolume.coerceIn(0f, 1f)
                            when {
                                isControllingRemote && playerConnection != null -> {
                                    playerConnection.viviConnectManager.sendCommand(
                                        com.music.vivi.connect.ConnectCommand(type = "SET_VOLUME", volume = clamped),
                                    )
                                }
                                isCasting -> {
                                    castHandler?.setVolume(clamped)
                                }
                                playerConnection != null -> {
                                    if (playerConnection.isMuted.value && clamped > 0f) {
                                        playerConnection.setMuted(false)
                                    }
                                    playerConnection.service.playerVolume.value = clamped
                                }
                            }
                        },
                        modifier = Modifier.width(96.dp),
                    )

                    Spacer(Modifier.width(4.dp))

                    IconButton(
                        enabled = mediaMetadata != null,
                        onClick = {
                            desktopState.isFullscreenPlayerOpen = !desktopState.isFullscreenPlayerOpen
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .desktopHandCursor()
                            .desktopFocusRing(CircleShape),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.fullscreen),
                            contentDescription = stringResource(R.string.desktop_fullscreen),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneToggleButton(
    iconRes: Int,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(30.dp)
                .desktopHandCursor()
                .desktopFocusRing(CircleShape),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopSeekBar(
    playerConnection: PlayerConnection?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    activeColor: Color = MaterialTheme.colorScheme.onSurface,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val playbackState = playerConnection?.playbackState?.collectAsState()?.value ?: Player.STATE_IDLE
    val isPlaying = playerConnection?.isEffectivelyPlaying?.collectAsState()?.value ?: false
    val isControllingRemote = playerConnection?.isControllingRemote?.collectAsState()?.value ?: false
    val remoteSnapshot = playerConnection?.remoteSnapshot?.collectAsState()?.value
    val castHandler = remember(playerConnection) {
        runCatching { playerConnection?.service?.castConnectionHandler }.getOrNull()
    }
    val isCasting = castHandler?.isCasting?.collectAsState()?.value ?: false
    val castPosition = castHandler?.castPosition?.collectAsState()?.value ?: 0L
    val castDuration = castHandler?.castDuration?.collectAsState()?.value ?: 0L

    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var dragPositionMs by remember { mutableStateOf<Long?>(null) }

    val sliderInteraction = remember { MutableInteractionSource() }
    val isHovered by sliderInteraction.collectIsHoveredAsState()
    val isDragged by sliderInteraction.collectIsDraggedAsState()

    LaunchedEffect(playerConnection, playbackState, isPlaying, isCasting, isControllingRemote, remoteSnapshot) {
        if (playerConnection == null) {
            positionMs = 0L
            durationMs = 0L
            return@LaunchedEffect
        }
        while (isActive) {
            when {
                isControllingRemote && remoteSnapshot != null -> {
                    positionMs = playerConnection.viviConnectManager.estimateInterpolatedPosition(remoteSnapshot)
                    durationMs = remoteSnapshot.durationMs.coerceAtLeast(0L)
                }
                isCasting -> {
                    positionMs = castHandler?.castPosition?.value ?: 0L
                    durationMs = (castHandler?.castDuration?.value ?: 0L).coerceAtLeast(0L)
                }
                else -> {
                    runCatching {
                        positionMs = playerConnection.player.currentPosition.coerceAtLeast(0L)
                        val d = playerConnection.player.duration
                        durationMs = if (d != C.TIME_UNSET && d > 0L) d else 0L
                    }
                }
            }
            delay(if (isPlaying) 250L else 500L)
        }
    }

    val effectiveDuration = durationMs.coerceAtLeast(1L)
    val displayedPosition = (dragPositionMs ?: positionMs).coerceIn(0L, effectiveDuration)
    val sliderColors = SliderDefaults.colors(
        activeTrackColor = if (isHovered || isDragged) MaterialTheme.colorScheme.primary else activeColor,
        inactiveTrackColor = inactiveColor,
        thumbColor = MaterialTheme.colorScheme.primary,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        Text(
            text = makeTimeString(displayedPosition),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            color = labelColor,
        )

        Slider(
            value = displayedPosition.toFloat(),
            valueRange = 0f..effectiveDuration.toFloat(),
            enabled = enabled && durationMs > 0L,
            interactionSource = sliderInteraction,
            onValueChange = { value ->
                dragPositionMs = value.toLong()
            },
            onValueChangeFinished = {
                dragPositionMs?.let { target ->
                    playerConnection?.seekTo(target)
                    positionMs = target
                }
                dragPositionMs = null
            },
            colors = sliderColors,
            thumb = {
                if (isHovered || isDragged) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface),
                    )
                } else {
                    Spacer(Modifier.size(0.dp))
                }
            },
            track = { state ->
                PlayerSliderTrack(
                    sliderState = state,
                    trackHeight = 4.dp,
                    colors = sliderColors,
                )
            },
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
                .then(if (enabled) Modifier.desktopHandCursor() else Modifier),
        )

        Text(
            text = makeTimeString(durationMs),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 11.sp,
            color = labelColor,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopVolumeSlider(
    volume: Float,
    enabled: Boolean,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.onSurface,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()

    var localVol by remember(volume) { mutableFloatStateOf(volume) }
    val colors = SliderDefaults.colors(
        activeTrackColor = if (isHovered || isDragged) MaterialTheme.colorScheme.primary else activeColor,
        inactiveTrackColor = inactiveColor,
        thumbColor = MaterialTheme.colorScheme.primary,
    )

    Slider(
        value = localVol.coerceIn(0f, 1f),
        valueRange = 0f..1f,
        enabled = enabled,
        interactionSource = interactionSource,
        onValueChange = {
            localVol = it
            onVolumeChange(it)
        },
        colors = colors,
        thumb = {
            if (isHovered || isDragged) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface),
                )
            } else {
                Spacer(Modifier.size(0.dp))
            }
        },
        track = { state ->
            PlayerSliderTrack(
                sliderState = state,
                trackHeight = 4.dp,
                colors = colors,
            )
        },
        modifier = modifier
            .height(20.dp)
            .desktopHandCursor()
            .desktopVolumeWheelScroll { step ->
                val next = (localVol + step * 0.05f).coerceIn(0f, 1f)
                localVol = next
                onVolumeChange(next)
            },
    )
}
