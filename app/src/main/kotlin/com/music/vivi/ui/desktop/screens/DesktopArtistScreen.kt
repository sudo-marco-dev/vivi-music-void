/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.pages.ArtistPage
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalListenTogetherManager
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.artistvideo.AppleMusicArtistBackgroundProvider
import com.music.vivi.artistvideo.ArtistVideo
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.ArtistEntity
import com.music.vivi.db.entities.Song
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.ExpandableText
import com.music.vivi.ui.component.LinkSegment
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.shimmer.GridItemPlaceHolder
import com.music.vivi.ui.component.shimmer.ListItemPlaceHolder
import com.music.vivi.ui.component.shimmer.ShimmerHost
import com.music.vivi.ui.component.shimmer.TextPlaceholder
import com.music.vivi.ui.desktop.DesktopHorizontalRowShelf
import com.music.vivi.ui.desktop.components.DesktopLocalMediaCard
import com.music.vivi.ui.desktop.components.DesktopTrackRow
import com.music.vivi.ui.desktop.components.DesktopTrackTableHeader
import com.music.vivi.ui.desktop.components.DesktopYtMediaCard
import com.music.vivi.ui.desktop.desktopFocusRing
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.ui.menu.ArtistMenu
import com.music.vivi.ui.menu.SongMenu
import com.music.vivi.ui.menu.YouTubeArtistMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.ui.utils.resize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopArtistScreen(
    artistId: String,
    artistPage: ArtistPage?,
    libraryArtist: Artist?,
    librarySongs: List<Song>,
    libraryAlbums: List<Album>,
    showLocal: Boolean,
    onToggleShowLocal: () -> Unit,
    hideExplicit: Boolean,
    showArtistDescription: Boolean,
    showArtistSubscriberCount: Boolean,
    showMonthlyListeners: Boolean,
    showArtistBackgroundVideo: Boolean,
    navController: NavController,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloadUtil = LocalDownloadUtil.current
    val downloads by downloadUtil.downloads.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    val menuState = LocalMenuState.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost
    val coroutineScope = rememberCoroutineScope()

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    if (artistPage == null && !showLocal) {
        ShimmerHost {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.onSurface),
                )
                TextPlaceholder(height = 36.dp, modifier = Modifier.width(280.dp))
                repeat(5) { ListItemPlaceHolder() }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { GridItemPlaceHolder() }
                }
            }
        }
        return
    }

    val thumbnail = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl
    val artistName = artistPage?.artist?.title ?: libraryArtist?.artist?.name.orEmpty()
    val isBookmarked = libraryArtist?.artist?.bookmarkedAt != null

    var backgroundVideoUrl by remember(artistName, showArtistBackgroundVideo) { mutableStateOf<String?>(null) }
    LaunchedEffect(artistName, showArtistBackgroundVideo) {
        if (artistName.isNotBlank() && showArtistBackgroundVideo) {
            withContext(Dispatchers.IO) {
                backgroundVideoUrl = AppleMusicArtistBackgroundProvider.getByArtistName(artistName)
            }
        } else {
            backgroundVideoUrl = null
        }
    }

    var expandPopular by rememberSaveable(artistId) { mutableStateOf(false) }

    val playAllArtist = {
        if (showLocal) {
            if (librarySongs.isNotEmpty()) {
                playerConnection.playQueue(
                    ListQueue(
                        title = libraryArtist?.artist?.name ?: "Unknown Artist",
                        items = librarySongs.map { it.toMediaItem() },
                    )
                )
            }
        } else if (artistPage != null) {
            val songSection = artistPage.sections.find { section ->
                (section.items.firstOrNull() as? SongItem)?.album != null
            }
            val moreEndpoint = songSection?.moreEndpoint
            if (moreEndpoint != null) {
                coroutineScope.launch(Dispatchers.IO) {
                    val result = YouTube.artistItems(moreEndpoint).getOrNull()
                    withContext(Dispatchers.Main) {
                        val items = if (result != null && result.items.isNotEmpty()) {
                            result.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                        } else {
                            songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                        }
                        if (items.isNotEmpty()) {
                            playerConnection.playQueue(
                                ListQueue(
                                    title = artistPage.artist.title,
                                    items = items,
                                )
                            )
                        }
                    }
                }
            } else if (songSection != null) {
                val items = songSection.items.filterIsInstance<SongItem>().map { it.toMediaItem() }
                if (items.isNotEmpty()) {
                    playerConnection.playQueue(
                        ListQueue(
                            title = artistPage.artist.title,
                            items = items,
                        )
                    )
                }
            } else {
                val shuffleEndpoint = artistPage.artist.shuffleEndpoint
                if (shuffleEndpoint != null) {
                    val endpoint = if (shuffleEndpoint.playlistId != null) {
                        WatchEndpoint(playlistId = shuffleEndpoint.playlistId)
                    } else {
                        shuffleEndpoint
                    }
                    playerConnection.playQueue(YouTubeQueue(endpoint))
                }
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 32.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Wide Spotify-style Hero Banner
        item(key = "desktop_artist_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .height(276.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                if (thumbnail != null) {
                    AsyncImage(
                        model = thumbnail.resize(1200, 1200),
                        contentDescription = artistName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (backgroundVideoUrl != null && showArtistBackgroundVideo) {
                    ArtistVideo(
                        videoUrl = backgroundVideoUrl!!,
                        modifier = Modifier.fillMaxSize(),
                        onClick = null,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.10f),
                                    Color.Black.copy(alpha = 0.80f),
                                )
                            )
                        ),
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.artists).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        text = artistName.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showArtistSubscriberCount) {
                            artistPage?.subscriberCountText?.let { subscribers ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.artist_screen),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${subscribers.split(' ').firstOrNull() ?: ""} ${stringResource(R.string.subscribers)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                        if (showMonthlyListeners) {
                            artistPage?.monthlyListenerCount?.let { monthlyListeners ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.graphic_eq),
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${monthlyListeners.split(' ').firstOrNull() ?: ""} ${stringResource(R.string.monthly_listeners)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Action Bar
        item(key = "desktop_artist_actions") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                if (!isGuest) {
                    Surface(
                        onClick = playAllArtist,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(52.dp)
                            .desktopHandCursor()
                            .desktopFocusRing(CircleShape),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.play),
                                contentDescription = stringResource(R.string.play),
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    val shuffleEndpoint = artistPage?.artist?.shuffleEndpoint
                    if ((!showLocal && shuffleEndpoint != null) || (showLocal && librarySongs.isNotEmpty())) {
                        OutlinedButton(
                            onClick = {
                                if (showLocal) {
                                    val shuffled = librarySongs.shuffled()
                                    if (shuffled.isNotEmpty()) {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = artistName.ifBlank { "Unknown Artist" },
                                                items = shuffled.map { it.toMediaItem() },
                                            )
                                        )
                                    }
                                } else if (shuffleEndpoint != null) {
                                    playerConnection.playQueue(YouTubeQueue(shuffleEndpoint))
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .height(40.dp)
                                .desktopHandCursor()
                                .desktopFocusRing(RoundedCornerShape(24.dp)),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.shuffle),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = stringResource(R.string.shuffle), style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (!showLocal) {
                        artistPage?.artist?.radioEndpoint?.let { radioEndpoint ->
                            OutlinedButton(
                                onClick = { playerConnection.playQueue(YouTubeQueue(radioEndpoint)) },
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .height(40.dp)
                                    .desktopHandCursor()
                                    .desktopFocusRing(RoundedCornerShape(24.dp)),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.radio),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(text = stringResource(R.string.radio), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        database.transaction {
                            val artist = libraryArtist?.artist
                            if (artist != null) {
                                update(artist.toggleLike())
                            } else {
                                artistPage?.artist?.let {
                                    insert(
                                        ArtistEntity(
                                            id = it.id,
                                            name = it.title,
                                            channelId = it.channelId,
                                            thumbnailUrl = it.thumbnail,
                                        ).toggleLike()
                                    )
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = if (isBookmarked) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    modifier = Modifier
                        .height(40.dp)
                        .desktopHandCursor()
                        .desktopFocusRing(RoundedCornerShape(24.dp)),
                ) {
                    Icon(
                        painter = painterResource(if (isBookmarked) R.drawable.subscribed else R.drawable.subscribe),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(if (isBookmarked) R.string.subscribed else R.string.subscribe),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Spacer(Modifier.weight(1f))

                if (librarySongs.isNotEmpty() && libraryArtist?.artist?.isLocal != true) {
                    IconButton(
                        onClick = onToggleShowLocal,
                        modifier = Modifier.desktopHandCursor(),
                    ) {
                        Icon(
                            painter = painterResource(if (showLocal) R.drawable.language else R.drawable.library_music),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                artistPage?.artist?.shareLink?.let { link ->
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Artist Link", link))
                            Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.desktopHandCursor(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.link),
                            contentDescription = stringResource(R.string.share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (artistPage != null || libraryArtist != null) {
                    IconButton(
                        onClick = {
                            menuState.show {
                                if (!showLocal && artistPage != null) {
                                    YouTubeArtistMenu(
                                        artist = artistPage.artist,
                                        onDismiss = menuState::dismiss,
                                    )
                                } else if (libraryArtist != null) {
                                    ArtistMenu(
                                        originalArtist = libraryArtist,
                                        coroutineScope = coroutineScope,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            }
                        },
                        modifier = Modifier.desktopHandCursor(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz),
                            contentDescription = stringResource(R.string.more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (showLocal) {
            if (librarySongs.isNotEmpty()) {
                val filteredLibrarySongs = if (hideExplicit) {
                    librarySongs.filter { !it.song.explicit }
                } else {
                    librarySongs
                }
                val visibleSongs = if (expandPopular) filteredLibrarySongs else filteredLibrarySongs.take(5)

                item(key = "desktop_artist_local_songs_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.songs),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .desktopHandCursor()
                                .clickable { navController.navigate("artist/$artistId/songs") },
                        )
                        Spacer(Modifier.weight(1f))
                        if (filteredLibrarySongs.size > 5) {
                            TextButton(onClick = { expandPopular = !expandPopular }) {
                                Text(
                                    stringResource(
                                        if (expandPopular) R.string.desktop_see_less else R.string.desktop_see_more
                                    )
                                )
                            }
                        }
                    }
                    DesktopTrackTableHeader(showAlbumColumn = true)
                }

                itemsIndexed(
                    items = visibleSongs,
                    key = { index, song -> "desktop_local_artist_song_${song.id}_$index" },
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
                        isDownloaded = download?.state == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED,
                        onArtistClick = { id -> navController.navigate("artist/$id") },
                        onAlbumClick = { id -> navController.navigate("album/$id") },
                        onClick = {
                            if (song.id == mediaMetadata?.id) {
                                playerConnection.togglePlayPause()
                            } else {
                                val startIndex = librarySongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = libraryArtist?.artist?.name ?: "Unknown Artist",
                                        items = librarySongs.map { it.toMediaItem() },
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

            if (libraryAlbums.isNotEmpty()) {
                val filteredLibraryAlbums = if (hideExplicit) {
                    libraryAlbums.filter { !it.album.explicit }
                } else {
                    libraryAlbums
                }
                item(key = "desktop_artist_local_albums") {
                    Spacer(Modifier.height(16.dp))
                    DesktopHorizontalRowShelf(
                        title = stringResource(R.string.albums),
                        items = filteredLibraryAlbums,
                        key = { "local_album_${it.id}" },
                        onTitleClick = { navController.navigate("artist/$artistId/albums") },
                    ) { album ->
                        DesktopLocalMediaCard(
                            item = album,
                            navController = navController,
                            mediaMetadata = mediaMetadata,
                            isPlaying = isPlaying,
                        )
                    }
                }
            }
        } else {
            artistPage?.sections?.fastForEach { section ->
                if (section.items.isNotEmpty()) {
                    val isSongTableSection = (section.items.firstOrNull() as? SongItem)?.album != null
                    if (isSongTableSection) {
                        val songs = section.items.filterIsInstance<SongItem>().distinctBy { it.id }
                        val visibleSongs = if (expandPopular) songs else songs.take(5)

                        item(key = "desktop_artist_section_title_${section.title}") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .then(
                                            if (section.moreEndpoint != null) {
                                                Modifier
                                                    .desktopHandCursor()
                                                    .clickable {
                                                        val ep = section.moreEndpoint!!
                                                        navController.navigate(
                                                            "artist/$artistId/items?browseId=${ep.browseId}?params=${ep.params}"
                                                        )
                                                    }
                                            } else {
                                                Modifier
                                            }
                                        ),
                                )
                                Spacer(Modifier.weight(1f))
                                if (songs.size > 5) {
                                    TextButton(onClick = { expandPopular = !expandPopular }) {
                                        Text(
                                            stringResource(
                                                if (expandPopular) R.string.desktop_see_less else R.string.desktop_see_more
                                            )
                                        )
                                    }
                                }
                            }
                            DesktopTrackTableHeader(showAlbumColumn = true)
                        }

                        itemsIndexed(
                            items = visibleSongs,
                            key = { _, song -> "desktop_yt_artist_song_${song.id}" },
                        ) { index, song ->
                            DesktopTrackRow(
                                index = index,
                                title = song.title,
                                artists = song.artists.map { it.id to it.name },
                                durationSec = song.duration,
                                isActive = mediaMetadata?.id == song.id,
                                isPlaying = isPlaying,
                                thumbnailUrl = song.thumbnail,
                                showThumbnail = true,
                                album = song.album?.let { it.id to it.name },
                                showAlbumColumn = true,
                                isExplicit = song.explicit,
                                onArtistClick = { id -> navController.navigate("artist/$id") },
                                onAlbumClick = { id -> navController.navigate("album/$id") },
                                onClick = {
                                    if (song.id == mediaMetadata?.id) {
                                        playerConnection.togglePlayPause()
                                    } else {
                                        playerConnection.playQueue(
                                            YouTubeQueue(
                                                WatchEndpoint(videoId = song.id),
                                                song.toMediaMetadata(),
                                            )
                                        )
                                    }
                                },
                                onMoreClick = {
                                    menuState.show {
                                        YouTubeSongMenu(
                                            song = song,
                                            navController = navController,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                },
                            )
                        }
                    } else {
                        item(key = "desktop_artist_section_${section.title}") {
                            Spacer(Modifier.height(16.dp))
                            DesktopHorizontalRowShelf(
                                title = section.title,
                                items = section.items.distinctBy { it.id },
                                key = { "yt_artist_${section.title}_${it.id}" },
                                onTitleClick = section.moreEndpoint?.let { ep ->
                                    {
                                        navController.navigate(
                                            "artist/$artistId/items?browseId=${ep.browseId}?params=${ep.params}"
                                        )
                                    }
                                },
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

            if (showArtistDescription && artistPage != null) {
                val description = artistPage.description
                val descriptionRuns = artistPage.descriptionRuns
                if (!description.isNullOrEmpty() || !descriptionRuns.isNullOrEmpty()) {
                    item(key = "desktop_artist_about") {
                        Spacer(Modifier.height(20.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(20.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.about_artist),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                ExpandableText(
                                    text = description.orEmpty(),
                                    runs = descriptionRuns?.map {
                                        LinkSegment(
                                            text = it.text,
                                            url = it.navigationEndpoint?.urlEndpoint?.url,
                                        )
                                    },
                                    collapsedMaxLines = 4,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
