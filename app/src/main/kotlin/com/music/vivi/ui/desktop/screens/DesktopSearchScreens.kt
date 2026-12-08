/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.innertube.YouTube
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_COMMUNITY_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_FEATURED_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_VIDEO
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.pages.SearchSummaryPage
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.SearchListenHistoryKey
import com.music.vivi.models.ItemsPage
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.queues.YouTubeAlbumRadio
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.ChipsRow
import com.music.vivi.ui.component.EmptyPlaceholder
import com.music.vivi.ui.component.ExpressiveBox
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.shimmer.GridItemPlaceHolder
import com.music.vivi.ui.component.shimmer.ShimmerHost
import com.music.vivi.ui.component.shimmer.TextPlaceholder
import com.music.vivi.ui.desktop.DesktopHorizontalRowShelf
import com.music.vivi.ui.desktop.components.DesktopTrackRow
import com.music.vivi.ui.desktop.components.DesktopTrackTableHeader
import com.music.vivi.ui.desktop.components.DesktopYtMediaCard
import com.music.vivi.ui.desktop.desktopContextMenu
import com.music.vivi.ui.desktop.desktopFocusRing
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.ui.menu.YouTubeAlbumMenu
import com.music.vivi.ui.menu.YouTubeArtistMenu
import com.music.vivi.ui.menu.YouTubePlaylistMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.joinByBullet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DesktopBrowseAllScreen(
    moodAndGenresList: List<MoodAndGenres>?,
    thumbnails: Map<String, String>,
    navController: NavController,
) {
    if (moodAndGenresList == null) {
        ShimmerHost {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                TextPlaceholder(height = 28.dp, modifier = Modifier.width(180.dp))
                repeat(3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(4) {
                            TextPlaceholder(
                                height = 84.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val shapes = listOf(
        MaterialShapes.Cookie6Sided.toShape(),
        MaterialShapes.Cookie7Sided.toShape(),
        MaterialShapes.Cookie9Sided.toShape(),
        MaterialShapes.Cookie12Sided.toShape(),
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 210.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(
            key = "browse_all_title",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Text(
                text = stringResource(R.string.desktop_browse_all),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        moodAndGenresList.forEachIndexed { sectionIndex, section ->
            item(
                key = "browse_section_title_$sectionIndex",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
            }

            items(
                count = section.items.size,
                key = { idx -> "browse_item_${sectionIndex}_$idx" },
            ) { itemIndex ->
                val item = section.items[itemIndex]
                val shape = shapes[itemIndex % shapes.size]
                val itemKey = if (!item.endpoint.params.isNullOrEmpty()) {
                    "${item.endpoint.browseId}_${item.endpoint.params}"
                } else {
                    item.endpoint.browseId
                }
                val thumbnail = thumbnails[itemKey]
                val colorScheme = MaterialTheme.colorScheme
                val containerColor = when (itemIndex % 3) {
                    0 -> colorScheme.primaryContainer
                    1 -> colorScheme.secondaryContainer
                    else -> colorScheme.surfaceVariant
                }
                val contentColor = when (itemIndex % 3) {
                    0 -> colorScheme.onPrimaryContainer
                    1 -> colorScheme.onSecondaryContainer
                    else -> colorScheme.onSurfaceVariant
                }
                val cookieColor = when (itemIndex % 3) {
                    0 -> colorScheme.primary
                    1 -> colorScheme.secondary
                    else -> colorScheme.onSurfaceVariant
                }

                ExpressiveBox(
                    title = item.title,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    accentShapeColor = cookieColor.copy(alpha = 0.35f),
                    shape = shape,
                    cornerRadius = 12.dp,
                    imageModel = thumbnail,
                    onClick = {
                        navController.navigate(
                            "youtube_browse/${item.endpoint.browseId}?params=${item.endpoint.params}"
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .desktopHandCursor()
                        .desktopFocusRing(RoundedCornerShape(12.dp)),
                )
            }
        }
    }
}

@Composable
fun DesktopOnlineSearchResultScreen(
    query: String,
    searchFilter: YouTube.SearchFilter?,
    onFilterChange: (YouTube.SearchFilter?) -> Unit,
    summaryPage: SearchSummaryPage?,
    itemsPage: ItemsPage?,
    onLoadMore: () -> Unit,
    navController: NavController,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current
    val coroutineScope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    val playSongAndRecord: (SongItem) -> Unit = { songItem ->
        if (songItem.id == mediaMetadata?.id) {
            playerConnection.togglePlayPause()
        } else {
            playerConnection.playQueue(
                YouTubeQueue(
                    WatchEndpoint(videoId = songItem.id),
                    songItem.toMediaMetadata(),
                )
            )
            coroutineScope.launch(Dispatchers.IO) {
                val metadata = songItem.toMediaMetadata()
                database.query { insert(metadata) }
                context.dataStore.edit { prefs ->
                    val current = prefs[SearchListenHistoryKey]
                        ?.split(",")
                        ?.filter { it.isNotEmpty() }
                        ?: emptyList()
                    val newList = (listOf(songItem.id) + current.filter { it != songItem.id }).take(9)
                    prefs[SearchListenHistoryKey] = newList.joinToString(",")
                }
            }
        }
    }

    val openContextMenu: (YTItem) -> Unit = { item ->
        menuState.show {
            when (item) {
                is SongItem -> YouTubeSongMenu(
                    song = item,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                )
                is AlbumItem -> YouTubeAlbumMenu(
                    albumItem = item,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                )
                is ArtistItem -> YouTubeArtistMenu(
                    artist = item,
                    onDismiss = menuState::dismiss,
                )
                is PlaylistItem -> YouTubePlaylistMenu(
                    playlist = item,
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss,
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter chips header
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 8.dp),
        ) {
            if (query.isNotBlank()) {
                Text(
                    text = query,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            ChipsRow(
                chips = listOf(
                    null to stringResource(R.string.filter_all),
                    FILTER_SONG to stringResource(R.string.filter_songs),
                    FILTER_VIDEO to stringResource(R.string.filter_videos),
                    FILTER_ALBUM to stringResource(R.string.filter_albums),
                    FILTER_ARTIST to stringResource(R.string.filter_artists),
                    FILTER_COMMUNITY_PLAYLIST to stringResource(R.string.filter_community_playlists),
                    FILTER_FEATURED_PLAYLIST to stringResource(R.string.filter_featured_playlists),
                ),
                currentValue = searchFilter,
                onValueUpdate = onFilterChange,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (searchFilter == null) {
            when {
                summaryPage == null -> DesktopSearchLoading()
                summaryPage.summaries.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyPlaceholder(
                            icon = R.drawable.search,
                            text = stringResource(R.string.no_results_found),
                        )
                    }
                }
                else -> {
                    val topResult = summaryPage.summaries.firstOrNull()?.items?.firstOrNull()
                    val topSongs = remember(summaryPage) {
                        summaryPage.summaries
                            .flatMap { it.items }
                            .filterIsInstance<SongItem>()
                            .distinctBy { it.id }
                            .take(4)
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (topResult != null && topSongs.isNotEmpty()) {
                            item(key = "desktop_search_split_row") {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 8.dp),
                                ) {
                                    // Left (~38%): Spotify-style Top Result Card
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(0.38f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.desktop_top_result),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        DesktopTopResultCard(
                                            item = topResult,
                                            isActive = when (topResult) {
                                                is SongItem -> topResult.id == mediaMetadata?.id
                                                is AlbumItem -> topResult.id == mediaMetadata?.album?.id
                                                else -> false
                                            },
                                            isPlaying = isPlaying,
                                            onPlayClick = {
                                                when (topResult) {
                                                    is SongItem -> playSongAndRecord(topResult)
                                                    is AlbumItem -> if (topResult.playlistId.isNotBlank()) {
                                                        playerConnection.playQueue(YouTubeAlbumRadio(topResult.playlistId))
                                                    }
                                                    is ArtistItem -> (topResult.shuffleEndpoint ?: topResult.radioEndpoint)?.let { ep ->
                                                        playerConnection.playQueue(YouTubeQueue(ep))
                                                    }
                                                    is PlaylistItem -> (topResult.playEndpoint ?: topResult.shuffleEndpoint ?: topResult.radioEndpoint)?.let { ep ->
                                                        playerConnection.playQueue(YouTubeQueue(ep))
                                                    }
                                                }
                                            },
                                            onClick = {
                                                when (topResult) {
                                                    is SongItem -> playSongAndRecord(topResult)
                                                    is AlbumItem -> navController.navigate("album/${topResult.id}")
                                                    is ArtistItem -> navController.navigate("artist/${topResult.id}")
                                                    is PlaylistItem -> navController.navigate("online_playlist/${topResult.id}")
                                                }
                                            },
                                            onContextMenu = { openContextMenu(topResult) },
                                        )
                                    }

                                    // Right (~62%): Top 4 Songs
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(0.62f),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.songs),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 24.dp),
                                        )
                                        topSongs.forEachIndexed { idx, songItem ->
                                            DesktopTrackRow(
                                                index = idx,
                                                title = songItem.title,
                                                artists = songItem.artists.map { it.id to it.name },
                                                durationSec = songItem.duration,
                                                isActive = songItem.id == mediaMetadata?.id,
                                                isPlaying = isPlaying,
                                                thumbnailUrl = songItem.thumbnail,
                                                showThumbnail = true,
                                                showAlbumColumn = false,
                                                isExplicit = songItem.explicit,
                                                onArtistClick = { id -> navController.navigate("artist/$id") },
                                                onClick = { playSongAndRecord(songItem) },
                                                onMoreClick = { openContextMenu(songItem) },
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        summaryPage.summaries.forEachIndexed { idx, summary ->
                            if (summary.items.isNotEmpty()) {
                                val matchingFilter = when {
                                    summary.items.all { it is SongItem } -> FILTER_SONG
                                    summary.items.all { it is AlbumItem } -> FILTER_ALBUM
                                    summary.items.all { it is ArtistItem } -> FILTER_ARTIST
                                    summary.items.all { it is PlaylistItem } -> FILTER_COMMUNITY_PLAYLIST
                                    else -> null
                                }
                                item(key = "desktop_search_summary_${idx}_${summary.title}") {
                                    DesktopHorizontalRowShelf(
                                        title = summary.title,
                                        items = summary.items,
                                        key = { "sum_${idx}_${it.id}" },
                                        onTitleClick = matchingFilter?.let { filter ->
                                            { onFilterChange(filter) }
                                        },
                                        allowShowAll = matchingFilter == null,
                                    ) { item ->
                                        DesktopYtMediaCard(
                                            item = item,
                                            navController = navController,
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                        )
                                    }
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when {
                itemsPage == null -> DesktopSearchLoading()
                itemsPage.items.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyPlaceholder(
                            icon = R.drawable.search,
                            text = stringResource(R.string.no_results_found),
                        )
                    }
                }
                searchFilter == FILTER_SONG || searchFilter == FILTER_VIDEO -> {
                    val lazyListState = rememberLazyListState()
                    val deduped = remember(itemsPage.items) {
                        itemsPage.items.distinctBy { it.id }
                    }
                    LaunchedEffect(lazyListState, itemsPage.continuation) {
                        snapshotFlow {
                            val info = lazyListState.layoutInfo
                            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                            info.totalItemsCount > 0 && last >= info.totalItemsCount - 5
                        }
                            .distinctUntilChanged()
                            .collect { nearBottom ->
                                if (nearBottom && itemsPage.continuation != null) {
                                    onLoadMore()
                                }
                            }
                    }

                    LazyColumn(
                        state = lazyListState,
                        contentPadding = PaddingValues(bottom = 32.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "desktop_search_songs_header") {
                            DesktopTrackTableHeader(showAlbumColumn = true)
                        }
                        itemsIndexed(
                            items = deduped,
                            key = { _, it -> "filtered_row_${it.id}" },
                        ) { index, item ->
                            val song = item as? SongItem
                            if (song != null) {
                                DesktopTrackRow(
                                    index = index,
                                    title = song.title,
                                    artists = song.artists.map { it.id to it.name },
                                    durationSec = song.duration,
                                    isActive = song.id == mediaMetadata?.id,
                                    isPlaying = isPlaying,
                                    thumbnailUrl = song.thumbnail,
                                    showThumbnail = true,
                                    album = song.album?.let { it.id to it.name },
                                    showAlbumColumn = true,
                                    isExplicit = song.explicit,
                                    onArtistClick = { id -> navController.navigate("artist/$id") },
                                    onAlbumClick = { id -> navController.navigate("album/$id") },
                                    onClick = { playSongAndRecord(song) },
                                    onMoreClick = { openContextMenu(song) },
                                )
                            }
                        }
                        if (itemsPage.continuation != null) {
                            item(key = "desktop_search_loading_more") {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                                }
                            }
                        }
                    }
                }
                else -> {
                    val lazyGridState = rememberLazyGridState()
                    val deduped = remember(itemsPage.items) {
                        itemsPage.items.distinctBy { it.id }
                    }
                    LaunchedEffect(lazyGridState, itemsPage.continuation) {
                        snapshotFlow {
                            val info = lazyGridState.layoutInfo
                            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                            info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
                        }
                            .distinctUntilChanged()
                            .collect { nearBottom ->
                                if (nearBottom && itemsPage.continuation != null) {
                                    onLoadMore()
                                }
                            }
                    }

                    LazyVerticalGrid(
                        state = lazyGridState,
                        columns = GridCells.Adaptive(minSize = 180.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            count = deduped.size,
                            key = { idx -> "filtered_grid_${deduped[idx].id}" },
                        ) { idx ->
                            DesktopYtMediaCard(
                                item = deduped[idx],
                                navController = navController,
                                mediaMetadata = mediaMetadata,
                                isPlaying = isPlaying,
                            )
                        }
                        if (itemsPage.continuation != null) {
                            item(
                                key = "desktop_search_grid_loading",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DesktopTopResultCard(
    item: YTItem,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onClick: () -> Unit,
    onContextMenu: () -> Unit,
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val typeLabel = when (item) {
        is SongItem -> stringResource(R.string.songs)
        is AlbumItem -> stringResource(R.string.albums)
        is ArtistItem -> stringResource(R.string.artists)
        is PlaylistItem -> stringResource(R.string.playlists)
    }

    val subtitle = when (item) {
        is SongItem -> joinByBullet(typeLabel, item.artists.joinToString(", ") { it.name })
        is AlbumItem -> joinByBullet(typeLabel, item.artists?.joinToString(", ") { it.name })
        is ArtistItem -> typeLabel
        is PlaylistItem -> joinByBullet(typeLabel, item.author?.name)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isHovered) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(12.dp))
            .desktopContextMenu(onContextMenu = onContextMenu)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onContextMenu,
            ),
    ) {
        Box(modifier = Modifier.padding(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(item.thumbnail)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(if (item is ArtistItem) CircleShape else RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AnimatedVisibility(
                visible = isHovered || isActive,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f),
                modifier = Modifier.align(Alignment.BottomEnd),
            ) {
                Surface(
                    onClick = onPlayClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .desktopHandCursor(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (isActive && isPlaying) R.drawable.pause else R.drawable.play
                            ),
                            contentDescription = stringResource(R.string.play),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopSearchLoading() {
    ShimmerHost {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Box(
                    modifier = Modifier
                        .weight(0.38f)
                        .height(210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.onSurface),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(0.62f),
                ) {
                    repeat(4) {
                        TextPlaceholder(height = 46.dp, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(4) { GridItemPlaceHolder() }
            }
        }
    }
}
