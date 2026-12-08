/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.navigation.NavHostController
import androidx.palette.graphics.Palette
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import com.music.vivi.LocalListenTogetherManager
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.extensions.toggleRepeatMode
import com.music.vivi.listentogether.RoomRole
import com.music.vivi.ui.component.Lyrics
import com.music.vivi.ui.theme.PlayerColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DesktopFullscreenPlayer(
    visible: Boolean,
    navController: NavHostController,
    desktopState: DesktopShellState,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val playerConnection = LocalPlayerConnection.current ?: return@AnimatedVisibility
        val context = LocalContext.current
        val listenTogetherManager = LocalListenTogetherManager.current
        val roleState = listenTogetherManager?.role?.collectAsState(initial = RoomRole.NONE)
        val isGuest = roleState?.value == RoomRole.GUEST

        val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
        val currentSong by playerConnection.currentSong.collectAsState(initial = null)
        val queueTitle by playerConnection.queueTitle.collectAsState()
        val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
        val shuffleEnabled by playerConnection.shuffleModeEnabled.collectAsState()
        val repeatMode by playerConnection.repeatMode.collectAsState()
        val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState()
        val canSkipNext by playerConnection.canSkipNext.collectAsState()
        val isMuted by playerConnection.isMuted.collectAsState()
        val playerVolume by playerConnection.service.playerVolume.collectAsState()

        val castHandler = remember(playerConnection) {
            runCatching { playerConnection.service.castConnectionHandler }.getOrNull()
        }
        val isCasting = castHandler?.isCasting?.collectAsState()?.value ?: false
        val castVolume = castHandler?.castVolume?.collectAsState()?.value ?: 1f

        val isLiked = currentSong?.song?.liked == true
        val effectiveVolume = if (isCasting) castVolume else if (isMuted) 0f else playerVolume

        var showLyricsSplit by rememberSaveable { mutableStateOf(true) }
        var gradientColors by remember { mutableStateOf(listOf(Color(0xFF1E1F2A), Color(0xFF0E0F14))) }

        LaunchedEffect(mediaMetadata?.thumbnailUrl) {
            val url = mediaMetadata?.thumbnailUrl
            if (url.isNullOrBlank()) {
                gradientColors = listOf(Color(0xFF1E1F2A), Color(0xFF0E0F14))
                return@LaunchedEffect
            }
            withContext(Dispatchers.IO) {
                val result = runCatching {
                    context.imageLoader.execute(
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(120, 120)
                            .allowHardware(false)
                            .build()
                    )
                }.getOrNull()
                val bitmap = result?.image?.toBitmap()
                if (bitmap != null) {
                    val palette = Palette.from(bitmap).maximumColorCount(8).generate()
                    val extracted = PlayerColorExtractor.extractGradientColors(
                        palette = palette,
                        fallbackColor = Color(0xFF1E1F2A).toArgb(),
                    )
                    if (extracted.isNotEmpty()) {
                        gradientColors = extracted + Color(0xFF0B0C10)
                    }
                }
            }
        }

        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0C10)),
            ) {
                // Blurred artwork backdrop
                mediaMetadata?.thumbnailUrl?.let { thumb ->
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumb)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(64.dp),
                    )
                }

                // Gradient scrim for crisp foreground legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    gradientColors.first().copy(alpha = 0.72f),
                                    Color(0xFF0B0C10).copy(alpha = 0.88f),
                                )
                            )
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = 32.dp, vertical = 20.dp),
                ) {
                    // Top bar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (!queueTitle.isNullOrBlank()) {
                                Text(
                                    text = queueTitle.orEmpty().uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            mediaMetadata?.album?.let { album ->
                                if (album.title.isNotBlank()) {
                                    Text(
                                        text = album.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .desktopHandCursor()
                                            .clickable {
                                                desktopState.isFullscreenPlayerOpen = false
                                                navController.navigate("album/${album.id}")
                                            },
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = showLyricsSplit,
                                onClick = { showLyricsSplit = true },
                                label = { Text(stringResource(R.string.desktop_split_view)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    labelColor = Color.White.copy(alpha = 0.8f),
                                    selectedContainerColor = Color.White.copy(alpha = 0.25f),
                                    selectedLabelColor = Color.White,
                                ),
                                border = null,
                                modifier = Modifier.desktopHandCursor(),
                            )
                            FilterChip(
                                selected = !showLyricsSplit,
                                onClick = { showLyricsSplit = false },
                                label = { Text(stringResource(R.string.desktop_art_focus)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    labelColor = Color.White.copy(alpha = 0.8f),
                                    selectedContainerColor = Color.White.copy(alpha = 0.25f),
                                    selectedLabelColor = Color.White,
                                ),
                                border = null,
                                modifier = Modifier.desktopHandCursor(),
                            )

                            Spacer(Modifier.width(8.dp))

                            IconButton(
                                onClick = { desktopState.isFullscreenPlayerOpen = false },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .desktopHandCursor(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.desktop_exit_fullscreen),
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // Main Stage
                    val item = mediaMetadata
                    if (item != null) {
                        if (showLyricsSplit) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(40.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                // Left: Artwork + Title/Artist
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .fillMaxHeight(),
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(item.thumbnailUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .widthIn(max = 420.dp)
                                            .fillMaxWidth(0.88f)
                                            .aspectRatio(1f)
                                            .shadow(24.dp, RoundedCornerShape(16.dp))
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.Black.copy(alpha = 0.3f)),
                                    )

                                    Spacer(Modifier.height(20.dp))

                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    ) {
                                        item.artists.forEachIndexed { idx, artist ->
                                            if (idx > 0) {
                                                Text(
                                                    text = ",",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White.copy(alpha = 0.72f),
                                                )
                                            }
                                            Text(
                                                text = artist.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White.copy(alpha = 0.78f),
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

                                // Right: Live Synced Lyrics
                                Box(
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(16.dp)),
                                ) {
                                    Lyrics(
                                        sliderPositionProvider = { null },
                                        showLyrics = true,
                                        extraBottomPadding = 24.dp,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        } else {
                            // Art Focus centered stage
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(item.thumbnailUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(380.dp)
                                        .shadow(28.dp, RoundedCornerShape(18.dp))
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.Black.copy(alpha = 0.3f)),
                                )
                                Spacer(Modifier.height(24.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.artists.joinToString(", ") { it.name },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth())
                    }

                    Spacer(Modifier.height(16.dp))

                    // Bottom Controls
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        DesktopSeekBar(
                            playerConnection = playerConnection,
                            enabled = mediaMetadata != null && !isGuest,
                            labelColor = Color.White.copy(alpha = 0.75f),
                            activeColor = Color.White,
                            inactiveColor = Color.White.copy(alpha = 0.24f),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = { playerConnection.toggleLike() },
                                    modifier = Modifier.desktopHandCursor(),
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            if (isLiked) R.drawable.favorite else R.drawable.favorite_border
                                        ),
                                        contentDescription = null,
                                        tint = if (isLiked) MaterialTheme.colorScheme.primary else Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                IconButton(
                                    enabled = !isGuest,
                                    onClick = {
                                        runCatching { playerConnection.player.shuffleModeEnabled = !shuffleEnabled }
                                    },
                                    modifier = Modifier.desktopHandCursor(),
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            if (shuffleEnabled) R.drawable.shuffle_on else R.drawable.shuffle
                                        ),
                                        contentDescription = stringResource(R.string.shuffle),
                                        tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                IconButton(
                                    enabled = !isGuest && canSkipPrevious,
                                    onClick = { playerConnection.seekToPrevious() },
                                    modifier = Modifier.desktopHandCursor(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.skip_previous),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }

                                Surface(
                                    onClick = { if (!isGuest) playerConnection.togglePlayPause() },
                                    enabled = mediaMetadata != null && !isGuest,
                                    shape = CircleShape,
                                    color = Color.White,
                                    contentColor = Color.Black,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .desktopHandCursor(),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(
                                                if (isPlaying) R.drawable.pause else R.drawable.play
                                            ),
                                            contentDescription = stringResource(R.string.play),
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }

                                IconButton(
                                    enabled = !isGuest && canSkipNext,
                                    onClick = { playerConnection.seekToNext() },
                                    modifier = Modifier.desktopHandCursor(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.skip_next),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }

                                IconButton(
                                    enabled = !isGuest,
                                    onClick = {
                                        runCatching { playerConnection.player.toggleRepeatMode() }
                                    },
                                    modifier = Modifier.desktopHandCursor(),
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
                                            Color.White.copy(alpha = 0.8f)
                                        },
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.weight(1f),
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isCasting) {
                                            castHandler?.setVolume(if (castVolume > 0f) 0f else 1f)
                                        } else {
                                            playerConnection.toggleMute()
                                        }
                                    },
                                    modifier = Modifier.desktopHandCursor(),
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
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }

                                DesktopVolumeSlider(
                                    volume = effectiveVolume,
                                    enabled = true,
                                    activeColor = Color.White,
                                    inactiveColor = Color.White.copy(alpha = 0.24f),
                                    onVolumeChange = { newVolume ->
                                        val clamped = newVolume.coerceIn(0f, 1f)
                                        if (isCasting) {
                                            castHandler?.setVolume(clamped)
                                        } else {
                                            if (playerConnection.isMuted.value && clamped > 0f) {
                                                playerConnection.setMuted(false)
                                            }
                                            playerConnection.service.playerVolume.value = clamped
                                        }
                                    },
                                    modifier = Modifier.width(120.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
