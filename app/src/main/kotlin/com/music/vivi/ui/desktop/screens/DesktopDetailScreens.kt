/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.utils.completed
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.MyTopFilter
import com.music.vivi.constants.PlaylistSongSortType
import com.music.vivi.constants.SongSortType
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.AlbumWithSongs
import com.music.vivi.db.entities.Playlist
import com.music.vivi.db.entities.PlaylistEntity
import com.music.vivi.db.entities.PlaylistSong
import com.music.vivi.db.entities.PlaylistSongMap
import com.music.vivi.db.entities.Song
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.ExoDownloadService
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.playback.queues.LocalAlbumRadio
import com.music.vivi.playback.queues.YouTubePlaylistQueue
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.EmptyPlaceholder
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.SortHeader
import com.music.vivi.ui.component.shimmer.ListItemPlaceHolder
import com.music.vivi.ui.component.shimmer.ShimmerHost
import com.music.vivi.ui.component.shimmer.TextPlaceholder
import com.music.vivi.ui.desktop.DesktopHorizontalRowShelf
import com.music.vivi.ui.desktop.components.DesktopMediaHeader
import com.music.vivi.ui.desktop.components.DesktopTrackRow
import com.music.vivi.ui.desktop.components.DesktopTrackTableHeader
import com.music.vivi.ui.desktop.components.DesktopYtMediaCard
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.ui.menu.AlbumMenu
import com.music.vivi.ui.menu.AutoPlaylistMenu
import com.music.vivi.ui.menu.CachePlaylistMenu
import com.music.vivi.ui.menu.LocalPlaylistMenu
import com.music.vivi.ui.menu.SelectionSongMenu
import com.music.vivi.ui.menu.SongMenu
import com.music.vivi.ui.menu.TopPlaylistMenu
import com.music.vivi.ui.menu.YouTubePlaylistMenu
import com.music.vivi.ui.menu.YouTubeSelectionSongMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.utils.makeTimeString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
private fun DesktopSelectionBar(
    selectedCount: Int,
    allSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onOpenMenu: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Checkbox(
                checked = allSelected,
                onCheckedChange = { onToggleSelectAll() },
            )
            Text(
                text = pluralStringResource(R.plurals.n_song, selectedCount, selectedCount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                enabled = selectedCount > 0,
                onClick = onOpenMenu,
            ) {
                Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.more_options))
            }
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = stringResource(R.string.dismiss),
                )
            }
        }
    }
}

@Composable
private fun DesktopDetailShimmer() {
    ShimmerHost {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.onSurface),
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextPlaceholder(height = 18.dp, modifier = Modifier.width(96.dp))
                    TextPlaceholder(height = 38.dp, modifier = Modifier.width(340.dp))
                    TextPlaceholder(height = 18.dp, modifier = Modifier.width(220.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            repeat(8) {
                ListItemPlaceHolder()
            }
        }
    }
}

@Composable
fun DesktopAlbumScreen(
    albumWithSongs: AlbumWithSongs?,
    filteredSongs: List<Song>,
    otherVersions: List<AlbumItem>,
    releasesForYou: List<AlbumItem>,
    description: String?,
    downloadState: Int,
    playlistId: String,
    navController: NavController,
    inSelectMode: Boolean,
    selection: MutableList<String>,
    onExitSelectionMode: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    if (albumWithSongs == null || albumWithSongs.songs.isEmpty()) {
        DesktopDetailShimmer()
        return
    }

    val totalDurationSec = albumWithSongs.songs.sumOf { it.song.duration }
    val hasExplicit = albumWithSongs.songs.any { it.song.explicit }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "desktop_album_header") {
            DesktopMediaHeader(
                typeLabel = stringResource(R.string.albums),
                title = albumWithSongs.album.title,
                thumbnailUrl = albumWithSongs.album.thumbnailUrl,
                isPlaying = isPlaying && mediaMetadata?.album?.id == albumWithSongs.album.id,
                subtitleContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        albumWithSongs.artists.fastForEachIndexed { idx, artist ->
                            if (idx > 0) {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .desktopHandCursor()
                                    .clickable { navController.navigate("artist/${artist.id}") },
                            )
                        }
                        albumWithSongs.album.year?.let { year ->
                            Text(
                                text = "• $year",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "• ${pluralStringResource(R.plurals.n_song, albumWithSongs.songs.size, albumWithSongs.songs.size)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (totalDurationSec > 0) {
                            Text(
                                text = "• ${makeTimeString(totalDurationSec * 1000L)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (hasExplicit) {
                            Icon(
                                painter = painterResource(R.drawable.explicit),
                                contentDescription = stringResource(R.string.explicit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                },
                onPlayClick = {
                    if (isPlaying && mediaMetadata?.album?.id == albumWithSongs.album.id) {
                        playerConnection.player.pause()
                    } else if (mediaMetadata?.album?.id == albumWithSongs.album.id) {
                        playerConnection.player.play()
                    } else {
                        playerConnection.service.getAutomix(playlistId)
                        playerConnection.playQueue(LocalAlbumRadio(albumWithSongs))
                    }
                },
                onShuffleClick = {
                    playerConnection.service.getAutomix(playlistId)
                    playerConnection.playQueue(
                        LocalAlbumRadio(albumWithSongs.copy(songs = albumWithSongs.songs.shuffled()))
                    )
                },
                isLiked = albumWithSongs.album.bookmarkedAt != null,
                onToggleLike = {
                    database.query {
                        update(albumWithSongs.album.toggleLike())
                    }
                },
                downloadState = downloadState,
                onDownloadClick = {
                    when (downloadState) {
                        Download.STATE_COMPLETED, Download.STATE_DOWNLOADING -> {
                            albumWithSongs.songs.forEach { song ->
                                DownloadService.sendRemoveDownload(
                                    context,
                                    ExoDownloadService::class.java,
                                    song.id,
                                    false,
                                )
                            }
                        }
                        else -> {
                            albumWithSongs.songs.forEach { song ->
                                val downloadRequest = DownloadRequest
                                    .Builder(song.id, song.id.toUri())
                                    .setCustomCacheKey(song.id)
                                    .setData(song.song.title.toByteArray())
                                    .build()
                                DownloadService.sendAddDownload(
                                    context,
                                    ExoDownloadService::class.java,
                                    downloadRequest,
                                    false,
                                )
                            }
                        }
                    }
                },
                onMoreClick = {
                    menuState.show {
                        AlbumMenu(
                            originalAlbum = Album(albumWithSongs.album, albumWithSongs.artists),
                            navController = navController,
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
            )
        }

        if (!description.isNullOrBlank()) {
            item(key = "desktop_album_about") {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
        }

        if (inSelectMode) {
            item(key = "desktop_album_select_bar") {
                DesktopSelectionBar(
                    selectedCount = selection.size,
                    allSelected = selection.size == filteredSongs.size && filteredSongs.isNotEmpty(),
                    onToggleSelectAll = {
                        if (selection.size == filteredSongs.size) {
                            selection.clear()
                        } else {
                            selection.clear()
                            selection.addAll(filteredSongs.map { it.id })
                        }
                    },
                    onOpenMenu = {
                        menuState.show {
                            SelectionSongMenu(
                                songSelection = filteredSongs.filter { it.id in selection },
                                onDismiss = menuState::dismiss,
                                clearAction = onExitSelectionMode,
                            )
                        }
                    },
                    onClose = onExitSelectionMode,
                )
            }
        }

        if (filteredSongs.isNotEmpty()) {
            item(key = "desktop_album_table_header") {
                DesktopTrackTableHeader(showAlbumColumn = false)
            }

            itemsIndexed(
                items = filteredSongs,
                key = { _, song -> "desktop_album_song_${song.id}" },
            ) { index, song ->
                val download = downloads[song.id]
                val isSelected = song.id in selection

                DesktopTrackRow(
                    index = index,
                    title = song.song.title,
                    artists = song.artists.map { it.id to it.name },
                    durationSec = song.song.duration,
                    isActive = song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    thumbnailUrl = song.song.thumbnailUrl,
                    showThumbnail = false,
                    showAlbumColumn = false,
                    isExplicit = song.song.explicit,
                    isLiked = song.song.liked,
                    onToggleLike = {
                        database.query {
                            update(song.song.toggleLike())
                        }
                    },
                    isDownloaded = download?.state == Download.STATE_COMPLETED,
                    onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                    inSelectMode = inSelectMode,
                    isSelected = isSelected,
                    onSelectChange = { checked ->
                        if (checked) {
                            if (song.id !in selection) selection.add(song.id)
                        } else {
                            selection.remove(song.id)
                        }
                    },
                    onClick = {
                        if (song.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                        } else {
                            val startIndex = albumWithSongs.songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                            playerConnection.service.getAutomix(playlistId)
                            playerConnection.playQueue(
                                LocalAlbumRadio(albumWithSongs, startIndex = startIndex)
                            )
                        }
                    },
                    onMoreClick = {
                        menuState.show {
                            SongMenu(
                                originalSong = song,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                )
            }
        }

        if (otherVersions.isNotEmpty()) {
            item(key = "desktop_album_other_versions") {
                Spacer(Modifier.height(20.dp))
                DesktopHorizontalRowShelf(
                    title = stringResource(R.string.other_versions),
                    items = otherVersions.distinctBy { it.id },
                    key = { "other_ver_${it.id}" },
                ) { item ->
                    DesktopYtMediaCard(
                        item = item,
                        navController = navController,
                        mediaMetadata = mediaMetadata,
                        isPlaying = isPlaying,
                    )
                }
            }
        }

        if (releasesForYou.isNotEmpty()) {
            item(key = "desktop_album_releases") {
                Spacer(Modifier.height(16.dp))
                DesktopHorizontalRowShelf(
                    title = stringResource(R.string.releases_for_you),
                    items = releasesForYou.distinctBy { it.id },
                    key = { "rel_${it.id}" },
                ) { item ->
                    DesktopYtMediaCard(
                        item = item,
                        navController = navController,
                        mediaMetadata = mediaMetadata,
                        isPlaying = isPlaying,
                    )
                }
            }
        }
    }
}

@Composable
fun DesktopLocalPlaylistScreen(
    playlist: Playlist?,
    songs: List<PlaylistSong>,
    filteredSongs: List<PlaylistSong>,
    playlistLength: Int,
    sortType: PlaylistSongSortType,
    onSortTypeChange: (PlaylistSongSortType) -> Unit,
    sortDescending: Boolean,
    onSortDescendingChange: (Boolean) -> Unit,
    downloadState: Int,
    editable: Boolean,
    filterQuery: String,
    onFilterQueryChange: (String) -> Unit,
    onShowEditDialog: () -> Unit,
    onShowRemoveDownloadDialog: () -> Unit,
    onShowDeletePlaylistDialog: () -> Unit,
    snackbarHostState: SnackbarHostState,
    navController: NavController,
    inSelectMode: Boolean,
    selection: MutableList<Int>,
    onExitSelectionMode: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    if (playlist == null) {
        DesktopDetailShimmer()
        return
    }

    val songCount = if (playlist.songCount == 0 && playlist.playlist.remoteSongCount != null) {
        playlist.playlist.remoteSongCount
    } else {
        playlist.songCount
    }

    val syncedMsg = stringResource(R.string.playlist_synced)

    val triggerDownload = {
        when (downloadState) {
            Download.STATE_COMPLETED -> onShowRemoveDownloadDialog()
            Download.STATE_DOWNLOADING -> {
                songs.forEach { song ->
                    DownloadService.sendRemoveDownload(
                        context,
                        ExoDownloadService::class.java,
                        song.song.id,
                        false,
                    )
                }
            }
            else -> {
                songs.forEach { song ->
                    val downloadRequest = DownloadRequest
                        .Builder(song.song.id, song.song.id.toUri())
                        .setCustomCacheKey(song.song.id)
                        .setData(song.song.song.title.toByteArray())
                        .build()
                    DownloadService.sendAddDownload(
                        context,
                        ExoDownloadService::class.java,
                        downloadRequest,
                        false,
                    )
                }
            }
        }
    }

    val triggerSync = {
        val browseId = playlist.playlist.browseId
        if (browseId != null) {
            scope.launch(Dispatchers.IO) {
                val playlistPage = YouTube.playlist(browseId).completed().getOrNull() ?: return@launch
                database.transaction {
                    clearPlaylist(playlist.id)
                    playlistPage.songs
                        .map(SongItem::toMediaMetadata)
                        .onEach(::insert)
                        .mapIndexed { position, song ->
                            PlaylistSongMap(
                                songId = song.id,
                                playlistId = playlist.id,
                                position = position,
                                setVideoId = song.setVideoId,
                            )
                        }
                        .forEach(::insert)
                }
            }
            scope.launch {
                snackbarHostState.showSnackbar(syncedMsg)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 32.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
        item(key = "desktop_local_playlist_header") {
            DesktopMediaHeader(
                typeLabel = stringResource(R.string.playlists),
                title = playlist.playlist.name,
                thumbnailUrl = playlist.thumbnails.firstOrNull(),
                customArtwork = when {
                    playlist.thumbnails.size >= 4 -> {
                        {
                            Box(modifier = Modifier.fillMaxSize()) {
                                listOf(
                                    Alignment.TopStart,
                                    Alignment.TopEnd,
                                    Alignment.BottomStart,
                                    Alignment.BottomEnd,
                                ).fastForEachIndexed { idx, alignment ->
                                    AsyncImage(
                                        model = playlist.thumbnails.getOrNull(idx),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .align(alignment)
                                            .fillMaxSize(0.5f),
                                    )
                                }
                            }
                        }
                    }
                    playlist.thumbnails.isEmpty() -> {
                        {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.music_note),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(64.dp),
                                )
                            }
                        }
                    }
                    else -> null
                },
                subtitleContent = {
                    Text(
                        text = buildString {
                            append(pluralStringResource(R.plurals.n_song, songCount, songCount))
                            if (playlistLength > 0) {
                                append(" • ")
                                append(makeTimeString(playlistLength * 1000L))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onPlayClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = playlist.playlist.name,
                                items = songs.map { it.song.toMediaItem() },
                            )
                        )
                    }
                },
                onShuffleClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = playlist.playlist.name,
                                items = songs.shuffled().map { it.song.toMediaItem() },
                            )
                        )
                    }
                },
                downloadState = downloadState,
                onDownloadClick = triggerDownload,
                filterQuery = filterQuery,
                onFilterQueryChange = onFilterQueryChange,
                extraActions = {
                    if (editable) {
                        IconButton(
                            onClick = onShowEditDialog,
                            modifier = Modifier
                                .size(40.dp)
                                .desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.edit),
                                contentDescription = stringResource(R.string.edit),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (playlist.playlist.browseId != null) {
                        IconButton(
                            onClick = { triggerSync() },
                            modifier = Modifier
                                .size(40.dp)
                                .desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.sync),
                                contentDescription = stringResource(R.string.sync_playlist),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                onMoreClick = {
                    menuState.show {
                        LocalPlaylistMenu(
                            playlist = playlist,
                            songs = songs,
                            context = context,
                            downloadState = downloadState,
                            onEdit = onShowEditDialog,
                            onSync = { triggerSync() },
                            onDelete = onShowDeletePlaylistDialog,
                            onDownload = triggerDownload,
                            onQueue = {
                                playerConnection.addToQueue(
                                    items = songs.map { it.song.toMediaItem() }
                                )
                            },
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
            )
        }

        if (songs.isEmpty()) {
            item(key = "desktop_local_playlist_empty") {
                EmptyPlaceholder(
                    icon = R.drawable.music_note,
                    text = stringResource(R.string.playlist_is_empty),
                )
            }
        } else {
            item(key = "desktop_local_playlist_sort") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                ) {
                    SortHeader(
                        sortType = sortType,
                        sortDescending = sortDescending,
                        onSortTypeChange = onSortTypeChange,
                        onSortDescendingChange = onSortDescendingChange,
                        sortTypeText = { type ->
                            when (type) {
                                PlaylistSongSortType.CUSTOM -> R.string.sort_by_custom
                                PlaylistSongSortType.CREATE_DATE -> R.string.sort_by_create_date
                                PlaylistSongSortType.NAME -> R.string.sort_by_name
                                PlaylistSongSortType.ARTIST -> R.string.sort_by_artist
                                PlaylistSongSortType.PLAY_TIME -> R.string.sort_by_play_time
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (inSelectMode) {
                item(key = "desktop_local_playlist_select_bar") {
                    DesktopSelectionBar(
                        selectedCount = selection.size,
                        allSelected = selection.size == filteredSongs.size && filteredSongs.isNotEmpty(),
                        onToggleSelectAll = {
                            if (selection.size == filteredSongs.size) {
                                selection.clear()
                            } else {
                                selection.clear()
                                selection.addAll(filteredSongs.map { it.map.id })
                            }
                        },
                        onOpenMenu = {
                            menuState.show {
                                SelectionSongMenu(
                                    songSelection = filteredSongs
                                        .filter { it.map.id in selection }
                                        .map { it.song },
                                    songPosition = filteredSongs
                                        .filter { it.map.id in selection }
                                        .map { it.map },
                                    onDismiss = menuState::dismiss,
                                    clearAction = onExitSelectionMode,
                                )
                            }
                        },
                        onClose = onExitSelectionMode,
                    )
                }
            }

            item(key = "desktop_local_playlist_table_header") {
                DesktopTrackTableHeader(showAlbumColumn = true)
            }

            itemsIndexed(
                items = filteredSongs,
                key = { _, song -> "desktop_lp_song_${song.map.id}" },
            ) { index, playlistSong ->
                val songEntity = playlistSong.song
                val download = downloads[songEntity.id]
                val isSelected = selection.contains(playlistSong.map.id)

                DesktopTrackRow(
                    index = index,
                    title = songEntity.song.title,
                    artists = songEntity.artists.map { it.id to it.name },
                    durationSec = songEntity.song.duration,
                    isActive = songEntity.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    thumbnailUrl = songEntity.song.thumbnailUrl,
                    showThumbnail = true,
                    album = songEntity.song.albumName?.let { songEntity.song.albumId to it },
                    showAlbumColumn = true,
                    isExplicit = songEntity.song.explicit,
                    isLiked = songEntity.song.liked,
                    onToggleLike = {
                        database.query {
                            update(songEntity.song.toggleLike())
                        }
                    },
                    isDownloaded = download?.state == Download.STATE_COMPLETED,
                    onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                    onAlbumClick = { albumId -> navController.navigate("album/$albumId") },
                    inSelectMode = inSelectMode,
                    isSelected = isSelected,
                    onSelectChange = { checked ->
                        if (checked) {
                            if (!selection.contains(playlistSong.map.id)) {
                                selection.add(playlistSong.map.id)
                            }
                        } else {
                            selection.remove(Integer.valueOf(playlistSong.map.id))
                        }
                    },
                    onClick = {
                        if (songEntity.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                        } else {
                            val startIndex = songs.indexOfFirst { it.map.id == playlistSong.map.id }.coerceAtLeast(0)
                            playerConnection.playQueue(
                                ListQueue(
                                    title = playlist.playlist.name,
                                    items = songs.map { it.song.toMediaItem() },
                                    startIndex = startIndex,
                                )
                            )
                        }
                    },
                    onMoreClick = {
                        menuState.show {
                            SongMenu(
                                originalSong = songEntity,
                                playlistSong = playlistSong,
                                playlistBrowseId = playlist.playlist.browseId,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                )
            }
        }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
fun DesktopOnlinePlaylistScreen(
    playlist: PlaylistItem?,
    songs: List<SongItem>,
    filteredSongs: List<Pair<Int, SongItem>>,
    dbPlaylist: Playlist?,
    relatedItems: List<YTItem>,
    relatedTitle: String?,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    continuation: String?,
    onLoadMore: () -> Unit,
    filterQuery: String,
    onFilterQueryChange: (String) -> Unit,
    hideExplicit: Boolean,
    navController: NavController,
    inSelectMode: Boolean,
    selection: MutableList<String>,
    onExitSelectionMode: () -> Unit,
) {
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current
    val coroutineScope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val lazyListState = rememberLazyListState()

    LaunchedEffect(lazyListState, continuation, isLoadingMore) {
        snapshotFlow {
            val layoutInfo = lazyListState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            layoutInfo.totalItemsCount > 0 && lastVisible >= layoutInfo.totalItemsCount - 6
        }
            .distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom && continuation != null && !isLoadingMore) {
                    onLoadMore()
                }
            }
    }

    if (playlist == null || (songs.isEmpty() && isLoading)) {
        DesktopDetailShimmer()
        return
    }

    val isRadio = playlist.id.startsWith("RD") || playlist.id.startsWith("VLRD")
    val totalDurationSec = songs.sumOf { it.duration ?: 0 }

    LazyColumn(
        state = lazyListState,
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "desktop_online_playlist_header") {
            DesktopMediaHeader(
                typeLabel = stringResource(R.string.playlists),
                title = playlist.title,
                thumbnailUrl = playlist.thumbnail,
                isPlaying = isPlaying && mediaMetadata?.album?.id == playlist.id,
                subtitleContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        playlist.author?.let { author ->
                            Text(
                                text = author.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .then(
                                        if (author.id != null) {
                                            Modifier
                                                .desktopHandCursor()
                                                .clickable { navController.navigate("artist/${author.id}") }
                                        } else {
                                            Modifier
                                        }
                                    ),
                            )
                        }
                        Text(
                            text = buildString {
                                if (playlist.author != null) append("• ")
                                append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
                                if (totalDurationSec > 0) {
                                    append(" • ")
                                    append(makeTimeString(totalDurationSec * 1000L))
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                onPlayClick = {
                    if (songs.isNotEmpty()) {
                        val queue = if (isRadio) {
                            YouTubeQueue(
                                endpoint = WatchEndpoint(
                                    videoId = songs.firstOrNull()?.id,
                                    playlistId = playlist.id,
                                ),
                                preloadItem = songs.firstOrNull()?.toMediaMetadata(),
                            )
                        } else {
                            YouTubePlaylistQueue(
                                playlistId = playlist.id,
                                playlistTitle = playlist.title,
                                initialSongs = songs,
                                initialContinuation = continuation,
                            )
                        }
                        playerConnection.playQueue(queue)
                    }
                },
                onShuffleClick = {
                    if (songs.isNotEmpty()) {
                        val queue = if (isRadio) {
                            val randomSong = songs.randomOrNull()
                            YouTubeQueue(
                                endpoint = WatchEndpoint(
                                    videoId = randomSong?.id,
                                    playlistId = playlist.id,
                                ),
                                preloadItem = randomSong?.toMediaMetadata(),
                            )
                        } else {
                            YouTubePlaylistQueue(
                                playlistId = playlist.id,
                                playlistTitle = playlist.title,
                                initialSongs = songs.shuffled(),
                                initialContinuation = continuation,
                            )
                        }
                        playerConnection.playQueue(queue)
                    }
                },
                isLiked = dbPlaylist?.playlist?.bookmarkedAt != null,
                onToggleLike = {
                    coroutineScope.launch(Dispatchers.IO) {
                        if (dbPlaylist != null) {
                            database.withTransaction {
                                val current = dbPlaylist.playlist
                                update(current, playlist)
                                update(current.toggleLike())
                            }
                        } else {
                            database.withTransaction {
                                val playlistEntity = PlaylistEntity(
                                    name = playlist.title,
                                    browseId = playlist.id,
                                    thumbnailUrl = playlist.thumbnail,
                                    isEditable = playlist.isEditable,
                                    remoteSongCount = playlist.songCountText?.let {
                                        Regex("""\d+""").find(it)?.value?.toIntOrNull()
                                    },
                                    playEndpointParams = playlist.playEndpoint?.params,
                                    shuffleEndpointParams = playlist.shuffleEndpoint?.params,
                                    radioEndpointParams = playlist.radioEndpoint?.params,
                                ).toggleLike()
                                insert(playlistEntity)
                                songs.map { it.toMediaMetadata() }
                                    .onEach { insert(it) }
                                    .mapIndexed { idx, song ->
                                        PlaylistSongMap(
                                            songId = song.id,
                                            playlistId = playlistEntity.id,
                                            position = idx,
                                            setVideoId = song.setVideoId,
                                        )
                                    }
                                    .forEach { insert(it) }
                            }
                        }
                    }
                },
                filterQuery = filterQuery,
                onFilterQueryChange = onFilterQueryChange,
                onMoreClick = {
                    menuState.show {
                        YouTubePlaylistMenu(
                            playlist = playlist,
                            songs = songs,
                            coroutineScope = coroutineScope,
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
            )
        }

        if (!playlist.description.isNullOrBlank()) {
            item(key = "desktop_online_playlist_desc") {
                Text(
                    text = playlist.description.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
        }

        if (inSelectMode) {
            item(key = "desktop_online_playlist_select_bar") {
                DesktopSelectionBar(
                    selectedCount = selection.size,
                    allSelected = selection.size == filteredSongs.size && filteredSongs.isNotEmpty(),
                    onToggleSelectAll = {
                        if (selection.size == filteredSongs.size) {
                            selection.clear()
                        } else {
                            selection.clear()
                            selection.addAll(filteredSongs.map { it.second.id })
                        }
                    },
                    onOpenMenu = {
                        menuState.show {
                            YouTubeSelectionSongMenu(
                                songSelection = filteredSongs
                                    .filter { it.second.id in selection }
                                    .map { it.second },
                                onDismiss = menuState::dismiss,
                                clearAction = onExitSelectionMode,
                            )
                        }
                    },
                    onClose = onExitSelectionMode,
                )
            }
        }

        if (filteredSongs.isNotEmpty()) {
            item(key = "desktop_online_playlist_table_header") {
                DesktopTrackTableHeader(showAlbumColumn = true)
            }

            itemsIndexed(
                items = filteredSongs,
                key = { idx, pair -> "desktop_op_${pair.second.id}_$idx" },
            ) { index, (_, songItem) ->
                val enabled = !hideExplicit || !songItem.explicit
                DesktopTrackRow(
                    index = index,
                    title = songItem.title,
                    artists = songItem.artists.map { it.id to it.name },
                    durationSec = songItem.duration,
                    isActive = songItem.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    thumbnailUrl = songItem.thumbnail,
                    showThumbnail = true,
                    album = songItem.album?.let { it.id to it.name },
                    showAlbumColumn = true,
                    isExplicit = songItem.explicit,
                    onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                    onAlbumClick = { albumId -> navController.navigate("album/$albumId") },
                    inSelectMode = inSelectMode,
                    isSelected = songItem.id in selection,
                    onSelectChange = { checked ->
                        if (checked) {
                            if (songItem.id !in selection) selection.add(songItem.id)
                        } else {
                            selection.remove(songItem.id)
                        }
                    },
                    onClick = {
                        if (!enabled) return@DesktopTrackRow
                        if (songItem.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                        } else {
                            val queue = if (isRadio) {
                                YouTubeQueue(
                                    endpoint = WatchEndpoint(
                                        videoId = songItem.id,
                                        playlistId = playlist.id,
                                    ),
                                    preloadItem = songItem.toMediaMetadata(),
                                )
                            } else {
                                YouTubePlaylistQueue(
                                    playlistId = playlist.id,
                                    playlistTitle = playlist.title,
                                    initialSongs = filteredSongs.map { it.second },
                                    initialContinuation = continuation,
                                    startIndex = index,
                                )
                            }
                            playerConnection.playQueue(queue)
                        }
                    },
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
        }

        if (isLoadingMore) {
            item(key = "desktop_online_playlist_loading_more") {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                }
            }
        }

        if (relatedItems.isNotEmpty()) {
            item(key = "desktop_online_playlist_related") {
                Spacer(Modifier.height(20.dp))
                DesktopHorizontalRowShelf(
                    title = relatedTitle ?: stringResource(R.string.you_might_also_like),
                    items = relatedItems.distinctBy { it.id },
                    key = { "related_${it.id}" },
                ) { item ->
                    DesktopYtMediaCard(
                        item = item,
                        navController = navController,
                        mediaMetadata = mediaMetadata,
                        isPlaying = isPlaying,
                    )
                }
            }
        }
    }
}

@Composable
fun DesktopAutoPlaylistScreen(
    name: String,
    songs: List<Song>?,
    filteredSongs: List<Song>,
    likeLength: Int,
    sortType: SongSortType,
    onSortTypeChange: (SongSortType) -> Unit,
    sortDescending: Boolean,
    onSortDescendingChange: (Boolean) -> Unit,
    downloadState: Int,
    canRefresh: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onShowRemoveDownloadDialog: () -> Unit,
    filterQuery: String,
    onFilterQueryChange: (String) -> Unit,
    navController: NavController,
    inSelectMode: Boolean,
    selection: MutableList<String>,
    onExitSelectionMode: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    if (songs == null) {
        DesktopDetailShimmer()
        return
    }

    val triggerDownload = {
        when (downloadState) {
            Download.STATE_COMPLETED -> onShowRemoveDownloadDialog()
            Download.STATE_DOWNLOADING -> {
                songs.forEach { song ->
                    DownloadService.sendRemoveDownload(
                        context,
                        ExoDownloadService::class.java,
                        song.song.id,
                        false,
                    )
                }
            }
            else -> {
                songs.forEach { song ->
                    val downloadRequest = DownloadRequest
                        .Builder(song.song.id, song.song.id.toUri())
                        .setCustomCacheKey(song.song.id)
                        .setData(song.song.title.toByteArray())
                        .build()
                    DownloadService.sendAddDownload(
                        context,
                        ExoDownloadService::class.java,
                        downloadRequest,
                        false,
                    )
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "desktop_auto_playlist_header") {
            DesktopMediaHeader(
                typeLabel = stringResource(R.string.playlists),
                title = name,
                thumbnailUrl = songs.firstOrNull()?.song?.thumbnailUrl,
                subtitleContent = {
                    Text(
                        text = buildString {
                            append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
                            if (likeLength > 0) {
                                append(" • ")
                                append(makeTimeString(likeLength * 1000L))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onPlayClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = name,
                                items = songs.map { it.toMediaItem() },
                            )
                        )
                    }
                },
                onShuffleClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = name,
                                items = songs.shuffled().map { it.toMediaItem() },
                            )
                        )
                    }
                },
                downloadState = if (songs.isNotEmpty()) downloadState else null,
                onDownloadClick = if (songs.isNotEmpty()) triggerDownload else null,
                filterQuery = filterQuery,
                onFilterQueryChange = onFilterQueryChange,
                extraActions = {
                    if (canRefresh) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            modifier = Modifier
                                .size(40.dp)
                                .desktopHandCursor(),
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.refresh),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                },
                onMoreClick = {
                    menuState.show {
                        AutoPlaylistMenu(
                            downloadState = downloadState,
                            onQueue = {
                                playerConnection.addToQueue(songs.map { it.toMediaItem() })
                            },
                            onDownload = triggerDownload,
                            onDismiss = menuState::dismiss,
                            songs = songs,
                            playlistName = name,
                        )
                    }
                },
            )
        }

        if (songs.isEmpty()) {
            item(key = "desktop_auto_playlist_empty") {
                EmptyPlaceholder(
                    icon = R.drawable.music_note,
                    text = stringResource(R.string.playlist_is_empty),
                )
            }
        } else {
            item(key = "desktop_auto_playlist_sort") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                ) {
                    SortHeader(
                        sortType = sortType,
                        sortDescending = sortDescending,
                        onSortTypeChange = onSortTypeChange,
                        onSortDescendingChange = onSortDescendingChange,
                        sortTypeText = { type ->
                            when (type) {
                                SongSortType.CREATE_DATE -> R.string.sort_by_create_date
                                SongSortType.NAME -> R.string.sort_by_name
                                SongSortType.ARTIST -> R.string.sort_by_artist
                                SongSortType.PLAY_TIME -> R.string.sort_by_play_time
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (inSelectMode) {
                item(key = "desktop_auto_playlist_select_bar") {
                    DesktopSelectionBar(
                        selectedCount = selection.size,
                        allSelected = selection.size == filteredSongs.size && filteredSongs.isNotEmpty(),
                        onToggleSelectAll = {
                            if (selection.size == filteredSongs.size) {
                                selection.clear()
                            } else {
                                selection.clear()
                                selection.addAll(filteredSongs.map { it.id })
                            }
                        },
                        onOpenMenu = {
                            menuState.show {
                                SelectionSongMenu(
                                    songSelection = filteredSongs.filter { it.id in selection },
                                    onDismiss = menuState::dismiss,
                                    clearAction = onExitSelectionMode,
                                )
                            }
                        },
                        onClose = onExitSelectionMode,
                    )
                }
            }

            item(key = "desktop_auto_playlist_table_header") {
                DesktopTrackTableHeader(showAlbumColumn = true)
            }

            itemsIndexed(
                items = filteredSongs,
                key = { _, song -> "desktop_auto_song_${song.id}" },
            ) { index, song ->
                val download = downloads[song.id]
                DesktopTrackRow(
                    index = index,
                    title = song.song.title,
                    artists = song.artists.map { it.id to it.name },
                    durationSec = song.song.duration,
                    isActive = song.song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    thumbnailUrl = song.song.thumbnailUrl,
                    showThumbnail = true,
                    album = song.song.albumName?.let { song.song.albumId to it },
                    showAlbumColumn = true,
                    isExplicit = song.song.explicit,
                    isLiked = song.song.liked,
                    onToggleLike = {
                        database.query { update(song.song.toggleLike()) }
                    },
                    isDownloaded = download?.state == Download.STATE_COMPLETED,
                    onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                    onAlbumClick = { albumId -> navController.navigate("album/$albumId") },
                    inSelectMode = inSelectMode,
                    isSelected = song.id in selection,
                    onSelectChange = { checked ->
                        if (checked) {
                            if (song.id !in selection) selection.add(song.id)
                        } else {
                            selection.remove(song.id)
                        }
                    },
                    onClick = {
                        if (song.song.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                        } else {
                            val startIndex = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                            playerConnection.playQueue(
                                ListQueue(
                                    title = name,
                                    items = songs.map { it.toMediaItem() },
                                    startIndex = startIndex,
                                )
                            )
                        }
                    },
                    onMoreClick = {
                        menuState.show {
                            SongMenu(
                                originalSong = song,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun DesktopCachePlaylistScreen(
    songs: List<Song>,
    filteredSongs: List<Song>,
    sortType: SongSortType,
    onSortTypeChange: (SongSortType) -> Unit,
    sortDescending: Boolean,
    onSortDescendingChange: (Boolean) -> Unit,
    filterQuery: String,
    onFilterQueryChange: (String) -> Unit,
    navController: NavController,
    inSelectMode: Boolean,
    selection: MutableList<String>,
    onExitSelectionMode: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val playlistTitle = stringResource(R.string.cached_playlist)
    val totalDurationSec = songs.sumOf { it.song.duration }

    val triggerDownloadAll = {
        songs.forEach { song ->
            val downloadRequest = DownloadRequest
                .Builder(song.id, song.id.toUri())
                .setCustomCacheKey(song.id)
                .setData(song.title.toByteArray())
                .build()
            DownloadService.sendAddDownload(
                context,
                ExoDownloadService::class.java,
                downloadRequest,
                false,
            )
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "desktop_cache_playlist_header") {
            DesktopMediaHeader(
                typeLabel = stringResource(R.string.cached_playlist),
                title = playlistTitle,
                thumbnailUrl = songs.firstOrNull()?.thumbnailUrl,
                subtitleContent = {
                    Text(
                        text = buildString {
                            append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
                            if (totalDurationSec > 0) {
                                append(" • ")
                                append(makeTimeString(totalDurationSec * 1000L))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onPlayClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = playlistTitle,
                                items = songs.map { it.toMediaItem() },
                            )
                        )
                    }
                },
                onShuffleClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = playlistTitle,
                                items = songs.shuffled().map { it.toMediaItem() },
                            )
                        )
                    }
                },
                filterQuery = filterQuery,
                onFilterQueryChange = onFilterQueryChange,
                onMoreClick = {
                    menuState.show {
                        CachePlaylistMenu(
                            downloadState = Download.STATE_STOPPED,
                            onQueue = { playerConnection.addToQueue(songs.map { it.toMediaItem() }) },
                            onDownload = triggerDownloadAll,
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
            )
        }

        if (songs.isEmpty()) {
            item(key = "desktop_cache_playlist_empty") {
                EmptyPlaceholder(
                    icon = R.drawable.music_note,
                    text = stringResource(R.string.playlist_is_empty),
                )
            }
        } else {
            item(key = "desktop_cache_playlist_sort") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                ) {
                    SortHeader(
                        sortType = sortType,
                        sortDescending = sortDescending,
                        onSortTypeChange = onSortTypeChange,
                        onSortDescendingChange = onSortDescendingChange,
                        sortTypeText = { type ->
                            when (type) {
                                SongSortType.CREATE_DATE -> R.string.sort_by_create_date
                                SongSortType.NAME -> R.string.sort_by_name
                                SongSortType.ARTIST -> R.string.sort_by_artist
                                SongSortType.PLAY_TIME -> R.string.sort_by_play_time
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (inSelectMode) {
                item(key = "desktop_cache_playlist_select_bar") {
                    DesktopSelectionBar(
                        selectedCount = selection.size,
                        allSelected = selection.size == filteredSongs.size && filteredSongs.isNotEmpty(),
                        onToggleSelectAll = {
                            if (selection.size == filteredSongs.size) {
                                selection.clear()
                            } else {
                                selection.clear()
                                selection.addAll(filteredSongs.map { it.id })
                            }
                        },
                        onOpenMenu = {
                            menuState.show {
                                SelectionSongMenu(
                                    songSelection = filteredSongs.filter { it.id in selection },
                                    onDismiss = menuState::dismiss,
                                    clearAction = onExitSelectionMode,
                                )
                            }
                        },
                        onClose = onExitSelectionMode,
                    )
                }
            }

            item(key = "desktop_cache_playlist_table_header") {
                DesktopTrackTableHeader(showAlbumColumn = true)
            }

            itemsIndexed(
                items = filteredSongs,
                key = { _, song -> "desktop_cache_song_${song.id}" },
            ) { index, song ->
                val download = downloads[song.id]
                DesktopTrackRow(
                    index = index,
                    title = song.song.title,
                    artists = song.artists.map { it.id to it.name },
                    durationSec = song.song.duration,
                    isActive = song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    thumbnailUrl = song.song.thumbnailUrl,
                    showThumbnail = true,
                    album = song.song.albumName?.let { song.song.albumId to it },
                    showAlbumColumn = true,
                    isExplicit = song.song.explicit,
                    isLiked = song.song.liked,
                    onToggleLike = {
                        database.query { update(song.song.toggleLike()) }
                    },
                    isDownloaded = download?.state == Download.STATE_COMPLETED,
                    onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                    onAlbumClick = { albumId -> navController.navigate("album/$albumId") },
                    inSelectMode = inSelectMode,
                    isSelected = song.id in selection,
                    onSelectChange = { checked ->
                        if (checked) {
                            if (song.id !in selection) selection.add(song.id)
                        } else {
                            selection.remove(song.id)
                        }
                    },
                    onClick = {
                        if (song.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                        } else {
                            val startIndex = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                            playerConnection.playQueue(
                                ListQueue(
                                    title = playlistTitle,
                                    items = songs.map { it.toMediaItem() },
                                    startIndex = startIndex,
                                )
                            )
                        }
                    },
                    onMoreClick = {
                        menuState.show {
                            SongMenu(
                                originalSong = song,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                                isFromCache = true,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun DesktopTopPlaylistScreen(
    name: String,
    songs: List<Song>?,
    filteredSongs: List<Song>,
    likeLength: Int,
    sortType: MyTopFilter,
    onSortTypeChange: (MyTopFilter) -> Unit,
    downloadState: Int,
    onShowRemoveDownloadDialog: () -> Unit,
    filterQuery: String,
    onFilterQueryChange: (String) -> Unit,
    navController: NavController,
    inSelectMode: Boolean,
    selection: MutableList<String>,
    onExitSelectionMode: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    if (songs == null) {
        DesktopDetailShimmer()
        return
    }

    val triggerDownload = {
        when (downloadState) {
            Download.STATE_COMPLETED -> onShowRemoveDownloadDialog()
            Download.STATE_DOWNLOADING -> {
                songs.forEach { song ->
                    DownloadService.sendRemoveDownload(
                        context,
                        ExoDownloadService::class.java,
                        song.id,
                        false,
                    )
                }
            }
            else -> {
                songs.forEach { song ->
                    val downloadRequest = DownloadRequest
                        .Builder(song.id, song.id.toUri())
                        .setCustomCacheKey(song.id)
                        .setData(song.title.toByteArray())
                        .build()
                    DownloadService.sendAddDownload(
                        context,
                        ExoDownloadService::class.java,
                        downloadRequest,
                        false,
                    )
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "desktop_top_playlist_header") {
            DesktopMediaHeader(
                typeLabel = stringResource(R.string.playlists),
                title = name,
                thumbnailUrl = songs.firstOrNull()?.thumbnailUrl,
                subtitleContent = {
                    Text(
                        text = buildString {
                            append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
                            if (likeLength > 0) {
                                append(" • ")
                                append(makeTimeString(likeLength * 1000L))
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onPlayClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = name,
                                items = songs.map { it.toMediaItem() },
                            )
                        )
                    }
                },
                onShuffleClick = {
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = name,
                                items = songs.shuffled().map { it.toMediaItem() },
                            )
                        )
                    }
                },
                downloadState = if (songs.isNotEmpty()) downloadState else null,
                onDownloadClick = if (songs.isNotEmpty()) triggerDownload else null,
                filterQuery = filterQuery,
                onFilterQueryChange = onFilterQueryChange,
                onMoreClick = {
                    menuState.show {
                        TopPlaylistMenu(
                            downloadState = downloadState,
                            onQueue = { playerConnection.addToQueue(songs.map { it.toMediaItem() }) },
                            onDownload = triggerDownload,
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
            )
        }

        if (songs.isEmpty()) {
            item(key = "desktop_top_playlist_empty") {
                EmptyPlaceholder(
                    icon = R.drawable.music_note,
                    text = stringResource(R.string.playlist_is_empty),
                )
            }
        } else {
            item(key = "desktop_top_playlist_sort") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp),
                ) {
                    SortHeader(
                        sortType = sortType,
                        sortDescending = false,
                        onSortTypeChange = onSortTypeChange,
                        onSortDescendingChange = {},
                        sortTypeText = { period ->
                            when (period) {
                                MyTopFilter.ALL_TIME -> R.string.all_time
                                MyTopFilter.DAY -> R.string.past_24_hours
                                MyTopFilter.WEEK -> R.string.past_week
                                MyTopFilter.MONTH -> R.string.past_month
                                MyTopFilter.YEAR -> R.string.past_year
                            }
                        },
                        showDescending = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (inSelectMode) {
                item(key = "desktop_top_playlist_select_bar") {
                    DesktopSelectionBar(
                        selectedCount = selection.size,
                        allSelected = selection.size == filteredSongs.size && filteredSongs.isNotEmpty(),
                        onToggleSelectAll = {
                            if (selection.size == filteredSongs.size) {
                                selection.clear()
                            } else {
                                selection.clear()
                                selection.addAll(filteredSongs.map { it.id })
                            }
                        },
                        onOpenMenu = {
                            menuState.show {
                                SelectionSongMenu(
                                    songSelection = filteredSongs.filter { it.id in selection },
                                    onDismiss = menuState::dismiss,
                                    clearAction = onExitSelectionMode,
                                )
                            }
                        },
                        onClose = onExitSelectionMode,
                    )
                }
            }

            item(key = "desktop_top_playlist_table_header") {
                DesktopTrackTableHeader(showAlbumColumn = true)
            }

            itemsIndexed(
                items = filteredSongs,
                key = { _, song -> "desktop_top_song_${song.id}" },
            ) { index, song ->
                val download = downloads[song.id]
                DesktopTrackRow(
                    index = index,
                    title = song.song.title,
                    artists = song.artists.map { it.id to it.name },
                    durationSec = song.song.duration,
                    isActive = song.song.id == mediaMetadata?.id,
                    isPlaying = isPlaying,
                    thumbnailUrl = song.song.thumbnailUrl,
                    showThumbnail = true,
                    album = song.song.albumName?.let { song.song.albumId to it },
                    showAlbumColumn = true,
                    isExplicit = song.song.explicit,
                    isLiked = song.song.liked,
                    onToggleLike = {
                        database.query { update(song.song.toggleLike()) }
                    },
                    isDownloaded = download?.state == Download.STATE_COMPLETED,
                    onArtistClick = { artistId -> navController.navigate("artist/$artistId") },
                    onAlbumClick = { albumId -> navController.navigate("album/$albumId") },
                    inSelectMode = inSelectMode,
                    isSelected = song.id in selection,
                    onSelectChange = { checked ->
                        if (checked) {
                            if (song.id !in selection) selection.add(song.id)
                        } else {
                            selection.remove(song.id)
                        }
                    },
                    onClick = {
                        if (song.song.id == mediaMetadata?.id) {
                            playerConnection.togglePlayPause()
                        } else {
                            val startIndex = songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                            playerConnection.playQueue(
                                ListQueue(
                                    title = name,
                                    items = songs.map { it.toMediaItem() },
                                    startIndex = startIndex,
                                )
                            )
                        }
                    },
                    onMoreClick = {
                        menuState.show {
                            SongMenu(
                                originalSong = song,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                            )
                        }
                    },
                )
            }
        }
    }
}
