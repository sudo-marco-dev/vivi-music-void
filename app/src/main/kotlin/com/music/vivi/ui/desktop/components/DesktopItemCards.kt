/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.LocalItem
import com.music.vivi.db.entities.Playlist
import com.music.vivi.db.entities.Song
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.MediaMetadata
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.playback.queues.LocalAlbumRadio
import com.music.vivi.playback.queues.YouTubeAlbumRadio
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.desktop.DesktopMediaCard
import com.music.vivi.ui.desktop.DesktopSpeedDialCard
import com.music.vivi.ui.menu.AlbumMenu
import com.music.vivi.ui.menu.ArtistMenu
import com.music.vivi.ui.menu.PlaylistMenu
import com.music.vivi.ui.menu.SongMenu
import com.music.vivi.ui.menu.YouTubeAlbumMenu
import com.music.vivi.ui.menu.YouTubeArtistMenu
import com.music.vivi.ui.menu.YouTubePlaylistMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.utils.joinByBullet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DesktopYtMediaCard(
    item: YTItem,
    navController: NavController,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 172.dp,
    mediaMetadata: MediaMetadata? = null,
    isPlaying: Boolean = false,
) {
    val playerConnection = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()

    val isActive = when (item) {
        is SongItem -> item.id == mediaMetadata?.id
        is AlbumItem -> item.id == mediaMetadata?.album?.id
        else -> false
    }

    val subtitle = when (item) {
        is SongItem -> joinByBullet(
            item.artists.joinToString(", ") { it.name },
            item.album?.name,
        )
        is AlbumItem -> joinByBullet(
            item.artists?.joinToString(", ") { it.name },
            item.year?.toString(),
        )
        is ArtistItem -> stringResource(R.string.artists)
        is PlaylistItem -> joinByBullet(
            item.author?.name,
            item.songCountText,
        ).ifBlank { stringResource(R.string.playlists) }
    }

    val playAction: (() -> Unit)? = when (item) {
        is SongItem -> {
            {
                if (isActive) {
                    playerConnection?.togglePlayPause()
                } else {
                    playerConnection?.playQueue(
                        YouTubeQueue(
                            item.endpoint ?: WatchEndpoint(videoId = item.id),
                            item.toMediaMetadata(),
                        )
                    )
                }
            }
        }
        is AlbumItem -> {
            if (item.playlistId.isNotBlank()) {
                { playerConnection?.playQueue(YouTubeAlbumRadio(item.playlistId)) }
            } else null
        }
        is ArtistItem -> {
            (item.shuffleEndpoint ?: item.radioEndpoint)?.let { endpoint ->
                { playerConnection?.playQueue(YouTubeQueue(endpoint)) }
            }
        }
        is PlaylistItem -> {
            (item.playEndpoint ?: item.shuffleEndpoint ?: item.radioEndpoint)?.let { endpoint ->
                { playerConnection?.playQueue(YouTubeQueue(endpoint)) }
            }
        }
    }

    DesktopMediaCard(
        title = item.title,
        subtitle = subtitle,
        thumbnailUrl = item.thumbnail,
        cardWidth = cardWidth,
        isCircularArtwork = item is ArtistItem,
        isExplicit = item.explicit,
        isActive = isActive,
        isPlaying = isPlaying,
        onClick = {
            when (item) {
                is SongItem -> playAction?.invoke()
                is AlbumItem -> navController.navigate("album/${item.id}")
                is ArtistItem -> navController.navigate("artist/${item.id}")
                is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
            }
        },
        onPlayClick = playAction,
        onContextMenu = {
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
                        coroutineScope = scope,
                        onDismiss = menuState::dismiss,
                    )
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
fun DesktopYtSpeedDialCard(
    item: YTItem,
    navController: NavController,
    modifier: Modifier = Modifier,
    mediaMetadata: MediaMetadata? = null,
    isPlaying: Boolean = false,
) {
    val playerConnection = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()

    val isActive = when (item) {
        is SongItem -> item.id == mediaMetadata?.id
        is AlbumItem -> item.id == mediaMetadata?.album?.id
        else -> false
    }

    val playAction: (() -> Unit)? = when (item) {
        is SongItem -> {
            {
                if (isActive) {
                    playerConnection?.togglePlayPause()
                } else {
                    playerConnection?.playQueue(
                        YouTubeQueue(
                            item.endpoint ?: WatchEndpoint(videoId = item.id),
                            item.toMediaMetadata(),
                        )
                    )
                }
            }
        }
        is AlbumItem -> {
            if (item.playlistId.isNotBlank()) {
                { playerConnection?.playQueue(YouTubeAlbumRadio(item.playlistId)) }
            } else null
        }
        is ArtistItem -> {
            (item.shuffleEndpoint ?: item.radioEndpoint)?.let { endpoint ->
                { playerConnection?.playQueue(YouTubeQueue(endpoint)) }
            }
        }
        is PlaylistItem -> {
            (item.playEndpoint ?: item.shuffleEndpoint ?: item.radioEndpoint)?.let { endpoint ->
                { playerConnection?.playQueue(YouTubeQueue(endpoint)) }
            }
        }
    }

    DesktopSpeedDialCard(
        title = item.title,
        thumbnailUrl = item.thumbnail,
        isCircularArtwork = item is ArtistItem,
        isActive = isActive,
        isPlaying = isPlaying,
        onClick = {
            when (item) {
                is SongItem -> playAction?.invoke()
                is AlbumItem -> navController.navigate("album/${item.id}")
                is ArtistItem -> navController.navigate("artist/${item.id}")
                is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
            }
        },
        onPlayClick = playAction,
        onContextMenu = {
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
                        coroutineScope = scope,
                        onDismiss = menuState::dismiss,
                    )
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
fun DesktopLocalMediaCard(
    item: LocalItem,
    navController: NavController,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 172.dp,
    mediaMetadata: MediaMetadata? = null,
    isPlaying: Boolean = false,
) {
    val playerConnection = LocalPlayerConnection.current
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()

    val isActive = when (item) {
        is Song -> item.id == mediaMetadata?.id
        is Album -> item.id == mediaMetadata?.album?.id
        else -> false
    }

    val subtitle = when (item) {
        is Song -> item.artists.joinToString(", ") { it.name }
        is Album -> joinByBullet(
            item.artists.joinToString(", ") { it.name },
            item.album.year?.toString(),
        )
        is Artist -> pluralStringResource(R.plurals.n_song, item.songCount, item.songCount)
        is Playlist -> pluralStringResource(R.plurals.n_song, item.songCount, item.songCount)
    }

    val thumbnailUrl = when (item) {
        is Playlist -> item.thumbnails.firstOrNull()
        else -> item.thumbnailUrl
    }

    val playAction: (() -> Unit)? = when (item) {
        is Song -> {
            {
                if (isActive) {
                    playerConnection?.togglePlayPause()
                } else {
                    playerConnection?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
                }
            }
        }
        is Album -> {
            {
                scope.launch(Dispatchers.IO) {
                    val albumWithSongs = database.albumWithSongs(item.id).first()
                    if (albumWithSongs != null) {
                        withContext(Dispatchers.Main) {
                            playerConnection?.playQueue(LocalAlbumRadio(albumWithSongs))
                        }
                    }
                }
            }
        }
        is Playlist -> {
            {
                scope.launch(Dispatchers.IO) {
                    val songs = database.playlistSongs(item.id).first()
                    if (songs.isNotEmpty()) {
                        withContext(Dispatchers.Main) {
                            playerConnection?.playQueue(
                                ListQueue(
                                    title = item.playlist.name,
                                    items = songs.map { it.song.toMediaItem() },
                                )
                            )
                        }
                    }
                }
            }
        }
        is Artist -> null
    }

    DesktopMediaCard(
        title = item.title,
        subtitle = subtitle,
        thumbnailUrl = thumbnailUrl,
        cardWidth = cardWidth,
        isCircularArtwork = item is Artist,
        isExplicit = (item as? Song)?.song?.explicit == true || (item as? Album)?.album?.explicit == true,
        isActive = isActive,
        isPlaying = isPlaying,
        onClick = {
            when (item) {
                is Song -> playAction?.invoke()
                is Album -> navController.navigate("album/${item.id}")
                is Artist -> navController.navigate("artist/${item.id}")
                is Playlist -> navController.navigate("local_playlist/${item.id}")
            }
        },
        onPlayClick = playAction,
        onContextMenu = {
            menuState.show {
                when (item) {
                    is Song -> SongMenu(
                        originalSong = item,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                    )
                    is Album -> AlbumMenu(
                        originalAlbum = item,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                    )
                    is Artist -> ArtistMenu(
                        originalArtist = item,
                        coroutineScope = scope,
                        onDismiss = menuState::dismiss,
                    )
                    is Playlist -> PlaylistMenu(
                        playlist = item,
                        coroutineScope = scope,
                        onDismiss = menuState::dismiss,
                    )
                }
            }
        },
        modifier = modifier,
    )
}
