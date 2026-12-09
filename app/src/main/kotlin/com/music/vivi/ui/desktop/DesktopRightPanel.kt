/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.vivi.LocalListenTogetherManager
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.ListItemHeight
import com.music.vivi.constants.PlayerBackgroundStyle
import com.music.vivi.constants.PlayerBackgroundStyleKey
import com.music.vivi.extensions.metadata
import com.music.vivi.extensions.move
import com.music.vivi.extensions.removeWindow
import com.music.vivi.listentogether.RoomRole
import com.music.vivi.models.MediaMetadata
import com.music.vivi.ui.component.LocalBottomSheetPageState
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.Lyrics
import com.music.vivi.ui.component.PlayingIndicator
import com.music.vivi.ui.component.rememberBottomSheetState
import com.music.vivi.ui.menu.QueueMenu
import com.music.vivi.ui.utils.ShowMediaInfo
import com.music.vivi.utils.makeTimeString
import com.music.vivi.utils.rememberEnumPreference
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun DesktopRightPanel(
    navController: NavHostController,
    desktopState: DesktopShellState,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current
    val panelColor = if (pureBlack) Color(0xFF0E0E0E) else MaterialTheme.colorScheme.surfaceContainerLow

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = panelColor,
        modifier = modifier
            .width(desktopState.rightPanelWidthDp)
            .fillMaxHeight(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Segmented Header Tabs + Close
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            ) {
                RightPanelTabChip(
                    label = stringResource(R.string.desktop_now_playing),
                    selected = desktopState.rightPaneTab == DesktopRightPaneTab.NOW_PLAYING,
                    onClick = { desktopState.updateRightPane(DesktopRightPaneTab.NOW_PLAYING) },
                    modifier = Modifier.weight(1f),
                )
                RightPanelTabChip(
                    label = stringResource(R.string.desktop_queue),
                    selected = desktopState.rightPaneTab == DesktopRightPaneTab.QUEUE,
                    onClick = { desktopState.updateRightPane(DesktopRightPaneTab.QUEUE) },
                    modifier = Modifier.weight(1f),
                )
                RightPanelTabChip(
                    label = stringResource(R.string.desktop_lyrics),
                    selected = desktopState.rightPaneTab == DesktopRightPaneTab.LYRICS,
                    onClick = { desktopState.updateRightPane(DesktopRightPaneTab.LYRICS) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { desktopState.updateRightPane(DesktopRightPaneTab.NONE) },
                    modifier = Modifier
                        .size(28.dp)
                        .desktopHandCursor(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = stringResource(R.string.announcement_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (playerConnection == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text(
                        text = stringResource(R.string.desktop_nothing_playing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                AnimatedContent(
                    targetState = desktopState.rightPaneTab,
                    transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(140)) },
                    label = "RightPaneTabTransition",
                    modifier = Modifier.weight(1f),
                ) { tab ->
                    when (tab) {
                        DesktopRightPaneTab.NOW_PLAYING -> DesktopNowPlayingTab(
                            navController = navController,
                            desktopState = desktopState,
                            modifier = Modifier.fillMaxSize(),
                        )
                        DesktopRightPaneTab.QUEUE -> DesktopQueueTab(
                            navController = navController,
                            modifier = Modifier.fillMaxSize(),
                        )
                        DesktopRightPaneTab.LYRICS -> DesktopLyricsTab(
                            pureBlack = pureBlack,
                            modifier = Modifier.fillMaxSize(),
                        )
                        DesktopRightPaneTab.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun RightPanelTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        Color.Transparent
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .desktopHandCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DesktopNowPlayingTab(
    navController: NavHostController,
    desktopState: DesktopShellState,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val dummySheetState = rememberBottomSheetState(dismissedBound = 0.dp, expandedBound = 1.dp)

    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val nextMediaMetadata by playerConnection.nextMediaMetadata.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val currentFormat by playerConnection.currentFormat.collectAsState(initial = null)
    val queueTitle by playerConnection.queueTitle.collectAsState()

    val item = mediaMetadata
    if (item == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.fillMaxSize().padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.desktop_nothing_playing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val isLiked = currentSong?.song?.liked == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!queueTitle.isNullOrBlank()) {
            Text(
                text = queueTitle.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .desktopHandCursor()
                .clickable { desktopState.isFullscreenPlayerOpen = true },
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.thumbnailUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(
                            if (item.album?.id != null) {
                                Modifier
                                    .desktopHandCursor()
                                    .clickable {
                                        navController.navigate("album/${item.album.id}")
                                    }
                            } else Modifier
                        ),
                )

                Spacer(Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    item.artists.forEachIndexed { idx, artist ->
                        if (idx > 0) {
                            Text(
                                text = ",",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.then(
                                if (artist.id != null) {
                                    Modifier
                                        .desktopHandCursor()
                                        .clickable {
                                            navController.navigate("artist/${artist.id}")
                                        }
                                } else Modifier
                            ),
                        )
                    }
                }
            }

            IconButton(
                onClick = { playerConnection.toggleLike() },
                modifier = Modifier
                    .size(34.dp)
                    .desktopHandCursor(),
            ) {
                Icon(
                    painter = painterResource(
                        if (isLiked) R.drawable.favorite else R.drawable.favorite_border
                    ),
                    contentDescription = null,
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            IconButton(
                onClick = {
                    menuState.show {
                        QueueMenu(
                            mediaMetadata = item,
                            navController = navController,
                            playerBottomSheetState = dummySheetState,
                            onShowDetailsDialog = {
                                bottomSheetPageState.show {
                                    ShowMediaInfo(item.id)
                                }
                            },
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
                modifier = Modifier
                    .size(34.dp)
                    .desktopHandCursor(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = stringResource(R.string.more_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Audio quality / format chip
        currentFormat?.let { fmt ->
            val bitrateKbps = (fmt.bitrate / 1000).takeIf { it > 0 }
            val codecLabel = fmt.codecs.uppercase().ifBlank { fmt.mimeType.substringAfter("/").uppercase() }
            val infoText = buildString {
                append(codecLabel)
                if (bitrateKbps != null) append(" • $bitrateKbps kbps")
                fmt.sampleRate?.let { sr -> append(" • ${sr / 1000} kHz") }
            }
            if (infoText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                ) {
                    Text(
                        text = infoText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Next in Queue preview card
        nextMediaMetadata?.let { next ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .desktopHandCursor()
                    .clickable { desktopState.updateRightPane(DesktopRightPaneTab.QUEUE) },
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.desktop_next_in_queue),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.desktop_queue),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { playerConnection.seekToNext() }
                            .padding(2.dp),
                    ) {
                        AsyncImage(
                            model = next.thumbnailUrl,
                            contentDescription = next.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = next.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = next.artists.joinToString(", ") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopQueueTab(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val roleState = listenTogetherManager?.role?.collectAsState(initial = RoomRole.NONE)
    val isGuest = roleState?.value == RoomRole.GUEST

    val dummySheetState = rememberBottomSheetState(dismissedBound = 0.dp, expandedBound = 1.dp)

    val queueWindows by playerConnection.queueWindows.collectAsState()
    val currentWindowIndex by playerConnection.currentWindowIndex.collectAsState()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val radioChips by playerConnection.radioChips.collectAsState()

    val mutableQueueWindows = remember { mutableStateListOf<Timeline.Window>() }
    val lazyListState = rememberLazyListState()
    var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val reorderableState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
    ) { from, to ->
        val currentDragInfo = dragInfo
        dragInfo = if (currentDragInfo == null) {
            from.index to to.index
        } else {
            currentDragInfo.first to to.index
        }
        val safeFrom = from.index.coerceIn(0, mutableQueueWindows.lastIndex)
        val safeTo = to.index.coerceIn(0, mutableQueueWindows.lastIndex)
        mutableQueueWindows.move(safeFrom, safeTo)
    }

    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging) {
            dragInfo?.let { (from, to) ->
                val safeFrom = from.coerceIn(0, queueWindows.lastIndex)
                val safeTo = to.coerceIn(0, queueWindows.lastIndex)
                if (!playerConnection.player.shuffleModeEnabled) {
                    playerConnection.player.moveMediaItem(safeFrom, safeTo)
                } else {
                    playerConnection.player.setShuffleOrder(
                        DefaultShuffleOrder(
                            queueWindows.map { it.firstPeriodIndex }
                                .toMutableList()
                                .move(safeFrom, safeTo)
                                .toIntArray(),
                            System.currentTimeMillis(),
                        )
                    )
                }
                dragInfo = null
            }
        }
    }

    LaunchedEffect(queueWindows) {
        val sameItems = queueWindows.size == mutableQueueWindows.size &&
            queueWindows.indices.all { i ->
                queueWindows[i].mediaItem.mediaId == mutableQueueWindows[i].mediaItem.mediaId
            }
        if (!sameItems) {
            mutableQueueWindows.clear()
            mutableQueueWindows.addAll(queueWindows)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(visible = radioChips.isNotEmpty()) {
            val chipsListState = rememberLazyListState()
            LazyRow(
                state = chipsListState,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .desktopHorizontalWheelScroll(chipsListState),
            ) {
                items(radioChips, key = { it.title }) { chip ->
                    val bg = if (chip.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
                    val fg = if (chip.isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .desktopHandCursor()
                            .clickable(enabled = !isGuest && !chip.isSelected) {
                                playerConnection.selectRadioChip(chip)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = chip.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = fg,
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f),
        ) {
            itemsIndexed(
                items = mutableQueueWindows,
                key = { _, window -> window.uid.hashCode() },
            ) { index, window ->
                val meta = window.mediaItem.metadata ?: return@itemsIndexed
                val isActive = index == currentWindowIndex
                val interactionSource = remember { MutableInteractionSource() }
                val isHovered by interactionSource.collectIsHoveredAsState()

                ReorderableItem(
                    state = reorderableState,
                    key = window.uid.hashCode(),
                ) { _ ->
                    val rowBg = when {
                        isActive -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> Color.Transparent
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(rowBg)
                            .hoverable(interactionSource)
                            .desktopHandCursor()
                            .desktopContextMenu(enabled = !isGuest) {
                                menuState.show {
                                    QueueMenu(
                                        mediaMetadata = meta,
                                        navController = navController,
                                        playerBottomSheetState = dummySheetState,
                                        onShowDetailsDialog = {
                                            bottomSheetPageState.show {
                                                ShowMediaInfo(meta.id)
                                            }
                                        },
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            }
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (!isGuest) {
                                        if (isActive) {
                                            playerConnection.togglePlayPause()
                                        } else {
                                            playerConnection.seekToQueueItem(window.firstPeriodIndex)
                                        }
                                    }
                                },
                                onLongClick = {
                                    if (!isGuest) {
                                        menuState.show {
                                            QueueMenu(
                                                mediaMetadata = meta,
                                                navController = navController,
                                                playerBottomSheetState = dummySheetState,
                                                onShowDetailsDialog = {
                                                    bottomSheetPageState.show {
                                                        ShowMediaInfo(meta.id)
                                                    }
                                                },
                                                onDismiss = menuState::dismiss,
                                            )
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = 8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            AsyncImage(
                                model = meta.thumbnailUrl,
                                contentDescription = meta.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (isActive && isPlaying) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.5f)),
                                ) {
                                    PlayingIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.height(16.dp),
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = meta.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = meta.artists.joinToString(", ") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (isHovered && !isGuest && !isActive) {
                            IconButton(
                                onClick = { playerConnection.player.removeWindow(window) },
                                modifier = Modifier
                                    .size(26.dp)
                                    .desktopHandCursor(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        } else if (!isGuest) {
                            Icon(
                                painter = painterResource(R.drawable.drag_handle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = if (isHovered) 0.9f else 0.4f
                                ),
                                modifier = Modifier
                                    .size(18.dp)
                                    .draggableHandle(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopLyricsTab(
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val playerBackground by rememberEnumPreference(
        key = PlayerBackgroundStyleKey,
        defaultValue = PlayerBackgroundStyle.LIVE_MESH,
    )
    // Lyrics.kt uses white text for all non-DEFAULT PlayerBackgroundStyles, so keep an atmospheric
    // dark backdrop behind synced lyrics whenever non-DEFAULT styling is active.
    val lyricsBackdrop = when {
        pureBlack -> Color.Black
        playerBackground == PlayerBackgroundStyle.DEFAULT -> Color.Transparent
        else -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1A1B26),
                Color(0xFF111218),
            )
        ).let { Color(0xFF15161E) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(lyricsBackdrop),
    ) {
        DesktopLyricsHost(
            extraBottomPadding = 16.dp,
            lightContentOnDarkBackdrop = pureBlack || playerBackground != PlayerBackgroundStyle.DEFAULT,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
