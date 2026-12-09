/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.YouTubeListItem
import com.music.vivi.ui.component.shimmer.ListItemPlaceHolder
import com.music.vivi.ui.component.shimmer.ShimmerHost
import com.music.vivi.ui.desktop.LocalIsDesktopMode
import com.music.vivi.ui.desktop.components.DesktopTrackRow
import com.music.vivi.ui.desktop.components.DesktopTrackTableHeader
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.utils.listItemShape
import com.music.vivi.viewmodels.DaylistViewModel
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun DaylistScreen(
    navController: NavController,
    snackbarHostState: SnackbarHostState,
    viewModel: DaylistViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val downloadUtil = LocalDownloadUtil.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isDesktop = LocalIsDesktopMode.current

    val state by viewModel.uiState.collectAsState()
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val downloads by downloadUtil.downloads.collectAsState()

    val heroBrush = remember(state.gradientColors) {
        Brush.verticalGradient(
            colors = state.gradientColors + listOf(
                Color.Transparent,
            )
        )
    }

    val songItems = remember(state.tracks) {
        state.tracks.map { it.toSongItem() }
    }

    val headerBlock: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    val cover = state.tracks.firstOrNull()?.thumbnailUrl
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(if (isDesktop) 144.dp else 108.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.25f)),
                    ) {
                        if (cover != null) {
                            AsyncImage(
                                model = cover,
                                contentDescription = state.vibeTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.sparks),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.2f),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.daylist_subtitle_format,
                                    state.slotDisplayName.ifBlank { "Now" },
                                    state.nextUpdateTime.ifBlank { "--:--" },
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }

                        Text(
                            text = state.vibeTitle.ifBlank { stringResource(R.string.daylist_your_daylist) },
                            style = if (isDesktop) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (state.tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                state.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = pluralStringResource(R.plurals.n_song, state.tracks.size, state.tracks.size),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                )
                            }
                        }
                    }
                }

                // Action Bar: Play All, Shuffle, Save Snapshot, Refresh
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        enabled = state.tracks.isNotEmpty(),
                        onClick = { viewModel.playDaylist(playerConnection, 0) },
                        shape = CircleShape,
                        modifier = if (isDesktop) Modifier.desktopHandCursor() else Modifier,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.play),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.play_all))
                    }

                    OutlinedButton(
                        enabled = state.tracks.isNotEmpty(),
                        onClick = { viewModel.shuffleDaylist(playerConnection) },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(),
                        modifier = if (isDesktop) Modifier.desktopHandCursor() else Modifier,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.shuffle),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.shuffle))
                    }

                    OutlinedButton(
                        enabled = state.tracks.isNotEmpty() && !state.isSavingSnapshot,
                        onClick = {
                            scope.launch {
                                val savedName = viewModel.saveSnapshotAsPlaylist()
                                if (savedName != null) {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.daylist_snapshot_saved, savedName)
                                    )
                                }
                            }
                        },
                        shape = CircleShape,
                        modifier = if (isDesktop) Modifier.desktopHandCursor() else Modifier,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.playlist_add),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.daylist_save_snapshot))
                    }

                    OutlinedButton(
                        enabled = !state.isRefreshing && !state.isLoading,
                        onClick = { viewModel.refreshDaylist() },
                        shape = CircleShape,
                        modifier = if (isDesktop) Modifier.desktopHandCursor() else Modifier,
                    ) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.refresh),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.daylist_refresh))
                    }
                }
            }
        }
    }

    val listBody: @Composable (Modifier) -> Unit = { listModifier ->
        if (state.isLoading && state.tracks.isEmpty()) {
            ShimmerHost(modifier = listModifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    repeat(10) { ListItemPlaceHolder() }
                }
            }
        } else if (state.tracks.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = listModifier.fillMaxSize().padding(24.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.daylist_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.refreshDaylist() }) {
                        Text(stringResource(R.string.daylist_refresh))
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = if (isDesktop) {
                    PaddingValues(bottom = 32.dp)
                } else {
                    LocalPlayerAwareWindowInsets.current
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                        .asPaddingValues()
                },
                modifier = listModifier.fillMaxSize(),
            ) {
                item(key = "daylist_header", contentType = "daylist_header") {
                    headerBlock()
                }

                if (isDesktop) {
                    item(key = "daylist_table_header", contentType = "table_header") {
                        DesktopTrackTableHeader(showAlbumColumn = true)
                    }
                    itemsIndexed(
                        items = songItems,
                        key = { idx, song -> "dl_dt_${idx}_${song.id}" },
                        contentType = { _, _ -> "track_row" },
                    ) { index, songItem ->
                        DesktopTrackRow(
                            index = index,
                            title = songItem.title,
                            artists = songItem.artists.map { it.id to it.name },
                            durationSec = songItem.duration,
                            thumbnailUrl = songItem.thumbnail,
                            album = songItem.album?.let { it.id to it.name },
                            showAlbumColumn = true,
                            isExplicit = songItem.explicit,
                            isDownloaded = downloads[songItem.id]?.state == Download.STATE_COMPLETED,
                            isActive = songItem.id == mediaMetadata?.id,
                            isPlaying = isPlaying,
                            onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                            onAlbumClick = { albumId -> navController.navigate("album/$albumId") },
                            onClick = { viewModel.playDaylist(playerConnection, index) },
                            onMoreClick = {
                                menuState.show {
                                    YouTubeSongMenu(
                                        song = songItem,
                                        navController = navController,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                        )
                    }
                } else {
                    itemsIndexed(
                        items = songItems,
                        key = { idx, song -> "dl_m_${idx}_${song.id}" },
                        contentType = { _, _ -> "mobile_track_row" },
                    ) { index, songItem ->
                        YouTubeListItem(
                            item = songItem,
                            isActive = songItem.id == mediaMetadata?.id,
                            isPlaying = isPlaying,
                            isSwipeable = false,
                            shape = listItemShape(index, songItems.size),
                            trailingContent = {
                                IconButton(
                                    onClick = {
                                        menuState.show {
                                            YouTubeSongMenu(
                                                song = songItem,
                                                navController = navController,
                                                onDismiss = menuState::dismiss,
                                            )
                                        }
                                    },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_vert),
                                        contentDescription = null,
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { viewModel.playDaylist(playerConnection, index) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menuState.show {
                                            YouTubeSongMenu(
                                                song = songItem,
                                                navController = navController,
                                                onDismiss = menuState::dismiss,
                                            )
                                        }
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }

    if (isDesktop) {
        listBody(Modifier)
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.daylist_your_daylist)) },
                    navigationIcon = {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
        ) { paddingValues ->
            listBody(Modifier.padding(paddingValues))
        }
    }
}
