/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.music.vivi.LocalDatabase
import com.music.vivi.R
import com.music.vivi.constants.AlbumSortType
import com.music.vivi.constants.ArtistSortType
import com.music.vivi.constants.ListenTogetherInTopBarKey
import com.music.vivi.constants.PlaylistSortType
import com.music.vivi.constants.ShowCachedPlaylistKey
import com.music.vivi.constants.ShowDownloadedPlaylistKey
import com.music.vivi.constants.ShowLikedPlaylistKey
import com.music.vivi.constants.ShowTopPlaylistKey
import com.music.vivi.constants.SongSortType
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.Playlist
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.menu.AlbumMenu
import com.music.vivi.ui.menu.ArtistMenu
import com.music.vivi.ui.menu.PlaylistMenu
import com.music.vivi.ui.screens.Screens
import com.music.vivi.utils.rememberPreference

private enum class SidebarLibraryFilter {
    ALL,
    PLAYLISTS,
    ALBUMS,
    ARTISTS,
}

@Composable
fun DesktopLibrarySidebar(
    navController: NavHostController,
    currentRoute: String?,
    currentRouteArgumentsRoute: String?,
    desktopState: DesktopShellState,
    effectiveCollapsed: Boolean,
    expandedWidth: Dp,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val scope = rememberCoroutineScope()

    val animatedWidth by animateDpAsState(
        targetValue = if (effectiveCollapsed) 72.dp else expandedWidth,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
        ),
        label = "desktopSidebarWidth",
    )
    val sidebarWidth = if (desktopState.isDraggingLeftDivider) {
        if (effectiveCollapsed) 72.dp else expandedWidth
    } else {
        animatedWidth
    }

    val likedCount by database.likedSongsCount().collectAsState(initial = 0)
    val downloadedSongs by remember(database) {
        database.downloadedSongs(SongSortType.CREATE_DATE, true)
    }.collectAsState(initial = emptyList())
    val playlists by remember(database) {
        database.playlists(PlaylistSortType.CREATE_DATE, true)
    }.collectAsState(initial = emptyList())
    val albums by remember(database) {
        database.albumsAll(AlbumSortType.CREATE_DATE, true)
    }.collectAsState(initial = emptyList())
    val artists by remember(database) {
        database.artistsBookmarked(ArtistSortType.CREATE_DATE, true)
    }.collectAsState(initial = emptyList())

    val (showLikedPlaylist) = rememberPreference(ShowLikedPlaylistKey, defaultValue = true)
    val (showDownloadedPlaylist) = rememberPreference(ShowDownloadedPlaylistKey, defaultValue = true)
    val (showTopPlaylist) = rememberPreference(ShowTopPlaylistKey, defaultValue = true)
    val (showCachedPlaylist) = rememberPreference(ShowCachedPlaylistKey, defaultValue = true)
    val (listenTogetherInTopBar) = rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)

    var selectedFilter by rememberSaveable { mutableStateOf(SidebarLibraryFilter.ALL) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var showFilterInput by rememberSaveable { mutableStateOf(false) }

    val panelColor = if (pureBlack) Color(0xFF0E0E0E) else MaterialTheme.colorScheme.surfaceContainerLow

    val navigateTopLevel: (String) -> Unit = { route ->
        desktopState.navigateToTopLevel(navController, route)
    }

    val navigateDetail: (String) -> Unit = { route ->
        desktopState.isFullscreenPlayerOpen = false
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    val filteredPlaylists = remember(playlists, filterQuery) {
        if (filterQuery.isBlank()) playlists
        else playlists.filter { it.playlist.name.contains(filterQuery, ignoreCase = true) }
    }
    val filteredAlbums = remember(albums, filterQuery) {
        if (filterQuery.isBlank()) albums
        else albums.filter {
            it.album.title.contains(filterQuery, ignoreCase = true) ||
                it.artists.any { a -> a.name.contains(filterQuery, ignoreCase = true) }
        }
    }
    val filteredArtists = remember(artists, filterQuery) {
        if (filterQuery.isBlank()) artists
        else artists.filter { it.artist.name.contains(filterQuery, ignoreCase = true) }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = panelColor,
        modifier = modifier
            .width(sidebarWidth)
            .fillMaxHeight(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Primary navigation
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                SidebarNavItem(
                    label = stringResource(R.string.home),
                    iconRes = if (currentRoute == Screens.Home.route) R.drawable.home_filled else R.drawable.home_outlined,
                    selected = currentRoute == Screens.Home.route,
                    collapsed = effectiveCollapsed,
                    onClick = { navigateTopLevel(Screens.Home.route) },
                )
                SidebarNavItem(
                    label = stringResource(R.string.filter_library),
                    iconRes = if (currentRoute == Screens.Library.route) R.drawable.library_music_filled else R.drawable.library_music_outlined,
                    selected = currentRoute == Screens.Library.route,
                    collapsed = effectiveCollapsed,
                    onClick = { navigateTopLevel(Screens.Library.route) },
                )
                SidebarNavItem(
                    label = stringResource(R.string.desktop_charts),
                    iconRes = R.drawable.trending_up,
                    selected = currentRoute == "charts_screen",
                    collapsed = effectiveCollapsed,
                    onClick = { navigateDetail("charts_screen") },
                )
                SidebarNavItem(
                    label = stringResource(R.string.desktop_moods_genres),
                    iconRes = R.drawable.explore_outlined,
                    selected = currentRoute == "mood_and_genres",
                    collapsed = effectiveCollapsed,
                    onClick = { navigateDetail("mood_and_genres") },
                )
                if (!listenTogetherInTopBar) {
                    SidebarNavItem(
                        label = stringResource(R.string.together),
                        iconRes = if (currentRoute == Screens.ListenTogether.route) R.drawable.group_filled else R.drawable.group_outlined,
                        selected = currentRoute == Screens.ListenTogether.route,
                        collapsed = effectiveCollapsed,
                        onClick = { navigateTopLevel(Screens.ListenTogether.route) },
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            // Your Library header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (effectiveCollapsed) Arrangement.Center else Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .desktopHandCursor()
                        .clickable { desktopState.toggleSidebarCollapsed() }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            if (effectiveCollapsed) R.drawable.chevron_right_px else R.drawable.library_music_outlined
                        ),
                        contentDescription = stringResource(
                            if (effectiveCollapsed) R.string.desktop_expand_library else R.string.desktop_collapse_library
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    if (!effectiveCollapsed) {
                        Text(
                            text = stringResource(R.string.desktop_your_library),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (!effectiveCollapsed) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                showFilterInput = !showFilterInput
                                if (!showFilterInput) filterQuery = ""
                            },
                            modifier = Modifier
                                .size(30.dp)
                                .desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.search),
                                contentDescription = stringResource(R.string.desktop_filter_library),
                                tint = if (showFilterInput) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { desktopState.showCreatePlaylistDialog = true },
                            modifier = Modifier
                                .size(30.dp)
                                .desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.add),
                                contentDescription = stringResource(R.string.create_playlist),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Expanded filter chips & optional inline search
            if (!effectiveCollapsed) {
                val filterScrollState = rememberScrollState()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .desktopHorizontalWheelScroll(filterScrollState)
                        .horizontalScroll(filterScrollState)
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    val chips = listOf(
                        SidebarLibraryFilter.ALL to stringResource(R.string.desktop_all),
                        SidebarLibraryFilter.PLAYLISTS to stringResource(R.string.playlists),
                        SidebarLibraryFilter.ALBUMS to stringResource(R.string.albums),
                        SidebarLibraryFilter.ARTISTS to stringResource(R.string.artists),
                    )
                    chips.forEach { (filter, label) ->
                        val isSelected = selectedFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            border = null,
                            shape = RoundedCornerShape(16.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier
                                .height(28.dp)
                                .desktopHandCursor(),
                        )
                    }
                }

                AnimatedVisibility(visible = showFilterInput) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (filterQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.desktop_filter_library),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BasicTextField(
                                value = filterQuery,
                                onValueChange = { filterQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .desktopTrackTextFocus(desktopState),
                            )
                        }
                        if (filterQuery.isNotEmpty()) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(14.dp)
                                    .desktopHandCursor()
                                    .clickable { filterQuery = "" },
                            )
                        }
                    }
                }
            }

            // Library collection list
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                val showAutoCollections =
                    (selectedFilter == SidebarLibraryFilter.ALL || selectedFilter == SidebarLibraryFilter.PLAYLISTS) &&
                        filterQuery.isBlank()

                if (showAutoCollections) {
                    item(key = "auto_daylist") {
                        SidebarCollectionItem(
                            title = stringResource(R.string.daylist_your_daylist),
                            subtitle = stringResource(R.string.daylist_title),
                            iconRes = R.drawable.sparks,
                            gradientColors = listOf(Color(0xFF4B2882), Color(0xFF1DB954)),
                            selected = currentRoute == "daylist",
                            collapsed = effectiveCollapsed,
                            onClick = { navigateDetail("daylist") },
                        )
                    }
                    if (showLikedPlaylist) {
                        item(key = "auto_liked") {
                            SidebarCollectionItem(
                                title = stringResource(R.string.liked),
                                subtitle = pluralStringResource(R.plurals.n_song, likedCount, likedCount),
                                iconRes = R.drawable.favorite,
                                gradientColors = listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)),
                                selected = currentRouteArgumentsRoute == "auto_playlist/liked",
                                collapsed = effectiveCollapsed,
                                onClick = { navigateDetail("auto_playlist/liked") },
                            )
                        }
                    }
                    if (showDownloadedPlaylist) {
                        item(key = "auto_downloaded") {
                            SidebarCollectionItem(
                                title = stringResource(R.string.offline),
                                subtitle = pluralStringResource(R.plurals.n_song, downloadedSongs.size, downloadedSongs.size),
                                iconRes = R.drawable.offline,
                                gradientColors = listOf(Color(0xFF006450), Color(0xFF1DB954)),
                                selected = currentRouteArgumentsRoute == "auto_playlist/downloaded",
                                collapsed = effectiveCollapsed,
                                onClick = { navigateDetail("auto_playlist/downloaded") },
                            )
                        }
                    }
                    if (showTopPlaylist) {
                        item(key = "auto_top") {
                            SidebarCollectionItem(
                                title = stringResource(R.string.my_top),
                                subtitle = stringResource(R.string.playlists),
                                iconRes = R.drawable.trending_up,
                                gradientColors = listOf(Color(0xFF8D67AB), Color(0xFFE8115B)),
                                selected = currentRouteArgumentsRoute == "top_playlist/50",
                                collapsed = effectiveCollapsed,
                                onClick = { navigateDetail("top_playlist/50") },
                            )
                        }
                    }
                    if (showCachedPlaylist) {
                        item(key = "auto_cached") {
                            SidebarCollectionItem(
                                title = stringResource(R.string.cached),
                                subtitle = stringResource(R.string.playlists),
                                iconRes = R.drawable.cached,
                                gradientColors = listOf(Color(0xFF27856A), Color(0xFF509BF5)),
                                selected = currentRouteArgumentsRoute == "cache_playlist/cached",
                                collapsed = effectiveCollapsed,
                                onClick = { navigateDetail("cache_playlist/cached") },
                            )
                        }
                    }
                }

                if (selectedFilter == SidebarLibraryFilter.ALL || selectedFilter == SidebarLibraryFilter.PLAYLISTS) {
                    items(
                        items = filteredPlaylists,
                        key = { "pl_${it.id}" },
                    ) { playlist ->
                        SidebarMediaRow(
                            title = playlist.playlist.name,
                            subtitle = "${stringResource(R.string.playlists)} • ${pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount)}",
                            thumbnailUrl = playlist.thumbnails.firstOrNull(),
                            fallbackIconRes = R.drawable.playlist_play,
                            isCircular = false,
                            selected = currentRouteArgumentsRoute == "local_playlist/${playlist.id}",
                            collapsed = effectiveCollapsed,
                            onClick = { navigateDetail("local_playlist/${playlist.id}") },
                            onContextMenu = {
                                menuState.show {
                                    PlaylistMenu(
                                        playlist = playlist,
                                        coroutineScope = scope,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                        )
                    }
                }

                if (selectedFilter == SidebarLibraryFilter.ALL || selectedFilter == SidebarLibraryFilter.ALBUMS) {
                    items(
                        items = filteredAlbums,
                        key = { "alb_${it.id}" },
                    ) { album ->
                        SidebarMediaRow(
                            title = album.album.title,
                            subtitle = album.artists.joinToString(", ") { it.name }.ifBlank { stringResource(R.string.albums) },
                            thumbnailUrl = album.album.thumbnailUrl,
                            fallbackIconRes = R.drawable.album,
                            isCircular = false,
                            selected = currentRouteArgumentsRoute == "album/${album.id}",
                            collapsed = effectiveCollapsed,
                            onClick = { navigateDetail("album/${album.id}") },
                            onContextMenu = {
                                menuState.show {
                                    AlbumMenu(
                                        originalAlbum = album,
                                        navController = navController,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                        )
                    }
                }

                if (selectedFilter == SidebarLibraryFilter.ALL || selectedFilter == SidebarLibraryFilter.ARTISTS) {
                    items(
                        items = filteredArtists,
                        key = { "art_${it.id}" },
                    ) { artist ->
                        SidebarMediaRow(
                            title = artist.artist.name,
                            subtitle = stringResource(R.string.artists),
                            thumbnailUrl = artist.artist.thumbnailUrl,
                            fallbackIconRes = R.drawable.artist,
                            isCircular = true,
                            selected = currentRouteArgumentsRoute == "artist/${artist.id}",
                            collapsed = effectiveCollapsed,
                            onClick = { navigateDetail("artist/${artist.id}") },
                            onContextMenu = {
                                menuState.show {
                                    ArtistMenu(
                                        originalArtist = artist,
                                        coroutineScope = scope,
                                        onDismiss = menuState::dismiss,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bg = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (collapsed) 0.dp else 12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        if (!collapsed) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SidebarCollectionItem(
    title: String,
    subtitle: String,
    iconRes: Int,
    gradientColors: List<Color>,
    selected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bg = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> Color.Transparent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (collapsed) 0.dp else 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(gradientColors)),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        if (!collapsed) {
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SidebarMediaRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    fallbackIconRes: Int,
    isCircular: Boolean,
    selected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit,
    onContextMenu: () -> Unit,
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bg = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> Color.Transparent
    }
    val thumbShape = if (isCircular) CircleShape else RoundedCornerShape(6.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .hoverable(interactionSource)
            .desktopHandCursor()
            .desktopFocusRing(RoundedCornerShape(8.dp))
            .desktopContextMenu(onContextMenu = onContextMenu)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onContextMenu,
            )
            .padding(horizontal = if (collapsed) 0.dp else 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(thumbShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            if (!thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = rememberSizedImageRequest(thumbnailUrl, 44.dp),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(fallbackIconRes),
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (!collapsed) {
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
