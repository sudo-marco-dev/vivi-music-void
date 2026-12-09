/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.ListItemHeight
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.github.news.ui.HomeAnnouncementBottomSheet
import com.music.vivi.github.news.ui.HomeAnnouncementCard
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.ChipsRow
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.SongListItem
import com.music.vivi.ui.component.YouTubeListItem
import com.music.vivi.ui.component.shimmer.GridItemPlaceHolder
import com.music.vivi.ui.component.shimmer.ShimmerHost
import com.music.vivi.ui.component.shimmer.TextPlaceholder
import com.music.vivi.ui.desktop.DesktopHorizontalGridShelf
import com.music.vivi.ui.desktop.DesktopHorizontalRowShelf
import com.music.vivi.ui.desktop.DesktopShelfHeader
import com.music.vivi.ui.desktop.components.DesktopLocalMediaCard
import com.music.vivi.ui.desktop.components.DesktopYtMediaCard
import com.music.vivi.ui.desktop.components.DesktopYtSpeedDialCard
import com.music.vivi.ui.desktop.desktopContextMenu
import com.music.vivi.ui.desktop.desktopHandCursor
import com.music.vivi.ui.menu.SongMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.ui.screens.DailyDiscoverCard
import com.music.vivi.ui.screens.HomeSection
import com.music.vivi.ui.screens.MoodAndGenresButton
import com.music.vivi.ui.screens.MoodAndGenresButtonHeight
import com.music.vivi.utils.listItemShape
import com.music.vivi.viewmodels.HomeViewModel
import kotlin.math.min

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun DesktopHomeScreen(
    navController: NavController,
    viewModel: HomeViewModel,
    homeSections: List<HomeSection>,
    modifier: Modifier = Modifier,
) {
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    val quickPicks by viewModel.quickPicks.collectAsState()
    val forgottenFavorites by viewModel.forgottenFavorites.collectAsState()
    val keepListening by viewModel.keepListening.collectAsState()
    val similarRecommendations by viewModel.similarRecommendations.collectAsState()
    val accountPlaylists by viewModel.accountPlaylists.collectAsState()
    val homePage by viewModel.homePage.collectAsState()
    val explorePage by viewModel.explorePage.collectAsState()
    val dailyDiscover by viewModel.dailyDiscover.collectAsState()
    val coversAndRemixes by viewModel.coversAndRemixes.collectAsState()
    val communityPlaylists by viewModel.communityPlaylists.collectAsState()
    val speedDialItems by viewModel.speedDialItems.collectAsState()
    val selectedChip by viewModel.selectedChip.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val accountName by viewModel.accountName.collectAsState()
    val shouldShowWrappedCard by viewModel.showWrappedCard.collectAsState()
    val announcement by viewModel.announcement.collectAsState()

    var showAnnouncementBottomSheet by rememberSaveable { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val scrollToTop = backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsState()

    LaunchedEffect(scrollToTop?.value) {
        if (scrollToTop?.value == true) {
            lazyListState.animateScrollToItem(0)
            backStackEntry?.savedStateHandle?.set("scrollToTop", false)
        }
    }

    if (selectedChip != null) {
        BackHandler {
            viewModel.toggleChip(selectedChip)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val songItemWidth = if (maxWidth >= 900.dp) 360.dp else 300.dp
        val speedDialCols = when {
            maxWidth >= 1040.dp -> 4
            maxWidth >= 680.dp -> 3
            else -> 2
        }

        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Chips + Refresh row
            item(key = "desktop_home_top_chips", contentType = "home_chips") {
                val visibleChips = remember(homePage?.chips) {
                    homePage?.chips
                        ?.filter { !it.title.equals("Podcasts", ignoreCase = true) }
                        ?.map { it to it.title }
                        ?: emptyList()
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 20.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ChipsRow(
                            chips = visibleChips,
                            currentValue = selectedChip,
                            onValueUpdate = { viewModel.toggleChip(it) },
                        )
                    }

                    IconButton(
                        enabled = !isRefreshing,
                        onClick = viewModel::refresh,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .desktopHandCursor(),
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.refresh),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (selectedChip == null) {
                item(key = "desktop_daylist_card", contentType = "daylist_card") {
                    com.music.vivi.ui.component.DaylistCard(
                        onOpenDaylist = { navController.navigate("daylist") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    )
                }

                if (announcement != null) {
                    item(key = "desktop_announcement", contentType = "announcement") {
                        AnimatedVisibility(
                            visible = announcement != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            announcement?.let { currentAnnouncement ->
                                HomeAnnouncementCard(
                                    announcement = currentAnnouncement,
                                    onClick = { showAnnouncementBottomSheet = true },
                                    onDismiss = { viewModel.dismissAnnouncement(currentAnnouncement.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp),
                                )
                            }
                        }
                    }
                }

                if (shouldShowWrappedCard) {
                    item(key = "desktop_wrapped", contentType = "wrapped") {
                        Button(
                            onClick = {
                                viewModel.markWrappedAsSeen()
                                navController.navigate("wrapped")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .height(64.dp)
                                .desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.sparks),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${com.music.vivi.ui.screens.wrapped.WrappedConstants.YEAR} WRAPPED",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            homeSections.forEach { section ->
                when (section) {
                    HomeSection.SpeedDial -> {
                        val dialItems = remember(speedDialItems, speedDialCols) {
                            speedDialItems.take(speedDialCols * 2)
                        }
                        if (dialItems.isNotEmpty()) {
                            item(key = "desktop_speed_dial", contentType = "speed_dial") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.speed_dial),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val rows = dialItems.chunked(speedDialCols)
                                    rows.forEach { rowItems ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            rowItems.forEach { ytItem ->
                                                DesktopYtSpeedDialCard(
                                                    item = ytItem,
                                                    navController = navController,
                                                    mediaMetadata = mediaMetadata,
                                                    isPlaying = isPlaying,
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                            repeat(speedDialCols - rowItems.size) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.QuickPicks -> {
                        val picks = quickPicks?.distinctBy { it.id }.orEmpty()
                        if (picks.isNotEmpty()) {
                            item(key = "desktop_quick_picks") {
                                val quickPicksTitle = stringResource(R.string.quick_picks)
                                val gridState = rememberLazyGridState()
                                DesktopHorizontalGridShelf(
                                    title = quickPicksTitle,
                                    rows = 4,
                                    gridHeight = ListItemHeight * 4 + 16.dp,
                                    gridState = gridState,
                                    onPlayAllClick = {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = quickPicksTitle,
                                                items = picks.map { it.toMediaItem() },
                                            )
                                        )
                                    },
                                ) {
                                    itemsIndexed(
                                        items = picks,
                                        key = { _, it -> "qp_${it.id}" },
                                    ) { index, originalSong ->
                                        val song by database.song(originalSong.id)
                                            .collectAsState(initial = originalSong)
                                        val effective = song ?: originalSong
                                        SongListItem(
                                            song = effective,
                                            showInLibraryIcon = true,
                                            isActive = effective.id == mediaMetadata?.id,
                                            isPlaying = isPlaying,
                                            isSwipeable = false,
                                            shape = listItemShape(index = index % 4, count = 4),
                                            trailingContent = {
                                                IconButton(
                                                    onClick = {
                                                        menuState.show {
                                                            SongMenu(
                                                                originalSong = effective,
                                                                navController = navController,
                                                                onDismiss = menuState::dismiss,
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.desktopHandCursor(),
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.more_vert),
                                                        contentDescription = null,
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .width(songItemWidth)
                                                .desktopHandCursor()
                                                .desktopContextMenu {
                                                    menuState.show {
                                                        SongMenu(
                                                            originalSong = effective,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                }
                                                .combinedClickable(
                                                    onClick = {
                                                        if (effective.id == mediaMetadata?.id) {
                                                            playerConnection.togglePlayPause()
                                                        } else {
                                                            playerConnection.playQueue(
                                                                YouTubeQueue.radio(effective.toMediaMetadata())
                                                            )
                                                        }
                                                    },
                                                    onLongClick = {
                                                        menuState.show {
                                                            SongMenu(
                                                                originalSong = effective,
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

                    HomeSection.CoversAndRemixes -> {
                        coversAndRemixes?.let { mixSection ->
                            val mixSongs = mixSection.items.filterIsInstance<SongItem>().distinctBy { it.id }
                            if (mixSongs.isNotEmpty()) {
                                item(key = "desktop_covers_remixes") {
                                    val gridState = rememberLazyGridState()
                                    DesktopHorizontalGridShelf(
                                        title = mixSection.title,
                                        rows = 4,
                                        gridHeight = ListItemHeight * 4 + 16.dp,
                                        gridState = gridState,
                                        onPlayAllClick = {
                                            playerConnection.playQueue(
                                                ListQueue(
                                                    title = mixSection.title,
                                                    items = mixSongs.map { it.toMediaMetadata().toMediaItem() },
                                                )
                                            )
                                        },
                                    ) {
                                        itemsIndexed(
                                            items = mixSongs,
                                            key = { _, it -> "cr_${it.id}" },
                                        ) { index, song ->
                                            YouTubeListItem(
                                                item = song,
                                                isActive = song.id == mediaMetadata?.id,
                                                isPlaying = isPlaying,
                                                isSwipeable = false,
                                                shape = listItemShape(index = index % 4, count = 4),
                                                trailingContent = {
                                                    IconButton(
                                                        onClick = {
                                                            menuState.show {
                                                                YouTubeSongMenu(
                                                                    song = song,
                                                                    navController = navController,
                                                                    onDismiss = menuState::dismiss,
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier.desktopHandCursor(),
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.more_vert),
                                                            contentDescription = null,
                                                        )
                                                    }
                                                },
                                                modifier = Modifier
                                                    .width(songItemWidth)
                                                    .desktopHandCursor()
                                                    .desktopContextMenu {
                                                        menuState.show {
                                                            YouTubeSongMenu(
                                                                song = song,
                                                                navController = navController,
                                                                onDismiss = menuState::dismiss,
                                                            )
                                                        }
                                                    }
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (song.id == mediaMetadata?.id) {
                                                                playerConnection.togglePlayPause()
                                                            } else {
                                                                playerConnection.playQueue(
                                                                    YouTubeQueue.radio(song.toMediaMetadata())
                                                                )
                                                            }
                                                        },
                                                        onLongClick = {
                                                            menuState.show {
                                                                YouTubeSongMenu(
                                                                    song = song,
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
                    }

                    HomeSection.FromTheCommunity -> {
                        val playlists = communityPlaylists?.distinctBy { it.id }.orEmpty()
                        if (playlists.isNotEmpty()) {
                            item(key = "desktop_community") {
                                DesktopHorizontalRowShelf(
                                    title = stringResource(R.string.from_the_community),
                                    items = playlists,
                                    key = { "comm_${it.id}" },
                                ) { playlist ->
                                    DesktopYtMediaCard(
                                        item = playlist,
                                        navController = navController,
                                        mediaMetadata = mediaMetadata,
                                        isPlaying = isPlaying,
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.DailyDiscover -> {
                        val discoverList = dailyDiscover.orEmpty()
                        if (discoverList.isNotEmpty()) {
                            item(key = "desktop_daily_discover") {
                                val title = stringResource(R.string.your_daily_discover)
                                DesktopHorizontalRowShelf(
                                    title = title,
                                    items = discoverList,
                                    key = { "dd_${it.recommendation.id}" },
                                    allowShowAll = false,
                                    onPlayAllClick = {
                                        val queueItems = discoverList.mapNotNull {
                                            (it.recommendation as? SongItem)?.toMediaMetadata()
                                        }
                                        if (queueItems.isNotEmpty()) {
                                            playerConnection.playQueue(
                                                ListQueue(
                                                    title = title,
                                                    items = queueItems.map { it.toMediaItem() },
                                                )
                                            )
                                        }
                                    },
                                ) { item ->
                                    Box(
                                        modifier = Modifier
                                            .width(320.dp)
                                            .height(210.dp)
                                            .desktopHandCursor(),
                                    ) {
                                        DailyDiscoverCard(
                                            dailyDiscover = item,
                                            onClick = {
                                                val song = item.recommendation as? SongItem
                                                val meta = song?.toMediaMetadata()
                                                if (meta != null) {
                                                    playerConnection.playQueue(
                                                        YouTubeQueue(
                                                            song.endpoint ?: WatchEndpoint(videoId = song.id),
                                                            meta,
                                                        )
                                                    )
                                                }
                                            },
                                            navController = navController,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.KeepListening -> {
                        val items = keepListening?.distinctBy { it.id }.orEmpty()
                        if (items.isNotEmpty()) {
                            item(key = "desktop_keep_listening") {
                                DesktopHorizontalRowShelf(
                                    title = stringResource(R.string.keep_listening),
                                    items = items,
                                    key = { "kl_${it.id}" },
                                ) { localItem ->
                                    DesktopLocalMediaCard(
                                        item = localItem,
                                        navController = navController,
                                        mediaMetadata = mediaMetadata,
                                        isPlaying = isPlaying,
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.AccountPlaylists -> {
                        val playlists = accountPlaylists?.distinctBy { it.id }.orEmpty()
                        if (playlists.isNotEmpty()) {
                            item(key = "desktop_account_playlists") {
                                DesktopHorizontalRowShelf(
                                    title = accountName.ifBlank { stringResource(R.string.playlists) },
                                    subtitle = stringResource(R.string.your_youtube_playlists),
                                    items = playlists,
                                    key = { "acc_${it.id}" },
                                    onTitleClick = { navController.navigate("account") },
                                ) { playlist ->
                                    DesktopYtMediaCard(
                                        item = playlist,
                                        navController = navController,
                                        mediaMetadata = mediaMetadata,
                                        isPlaying = isPlaying,
                                    )
                                }
                            }
                        }
                    }

                    HomeSection.ForgottenFavorites -> {
                        val favorites = forgottenFavorites?.distinctBy { it.id }.orEmpty()
                        if (favorites.isNotEmpty()) {
                            item(key = "desktop_forgotten_favorites") {
                                val title = stringResource(R.string.forgotten_favorites)
                                val rows = min(4, favorites.size)
                                val gridState = rememberLazyGridState()
                                DesktopHorizontalGridShelf(
                                    title = title,
                                    rows = rows,
                                    gridHeight = ListItemHeight * rows + 16.dp,
                                    gridState = gridState,
                                    onPlayAllClick = {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = title,
                                                items = favorites.map { it.toMediaItem() },
                                            )
                                        )
                                    },
                                ) {
                                    itemsIndexed(
                                        items = favorites,
                                        key = { _, it -> "ff_${it.id}" },
                                    ) { index, originalSong ->
                                        val song by database.song(originalSong.id)
                                            .collectAsState(initial = originalSong)
                                        val effective = song ?: originalSong
                                        SongListItem(
                                            song = effective,
                                            showInLibraryIcon = true,
                                            isActive = effective.id == mediaMetadata?.id,
                                            isPlaying = isPlaying,
                                            isSwipeable = false,
                                            shape = listItemShape(index = index % rows, count = rows),
                                            trailingContent = {
                                                IconButton(
                                                    onClick = {
                                                        menuState.show {
                                                            SongMenu(
                                                                originalSong = effective,
                                                                navController = navController,
                                                                onDismiss = menuState::dismiss,
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.desktopHandCursor(),
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.more_vert),
                                                        contentDescription = null,
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .width(songItemWidth)
                                                .desktopHandCursor()
                                                .desktopContextMenu {
                                                    menuState.show {
                                                        SongMenu(
                                                            originalSong = effective,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                }
                                                .combinedClickable(
                                                    onClick = {
                                                        if (effective.id == mediaMetadata?.id) {
                                                            playerConnection.togglePlayPause()
                                                        } else {
                                                            playerConnection.playQueue(
                                                                YouTubeQueue.radio(effective.toMediaMetadata())
                                                            )
                                                        }
                                                    },
                                                    onLongClick = {
                                                        menuState.show {
                                                            SongMenu(
                                                                originalSong = effective,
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

                    is HomeSection.SimilarRecommendation -> {
                        similarRecommendations?.getOrNull(section.index)?.let { recommendation ->
                            val items = recommendation.items.distinctBy { it.id }
                            if (items.isNotEmpty()) {
                                item(key = "desktop_similar_${section.index}") {
                                    DesktopHorizontalRowShelf(
                                        title = recommendation.title.title,
                                        subtitle = stringResource(R.string.similar_to),
                                        items = items,
                                        key = { "sim_${section.index}_${it.id}" },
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

                    is HomeSection.HomePageSection -> {
                        homePage?.sections?.getOrNull(section.index)?.let { sectionData ->
                            val sectionSongs = sectionData.items.filterIsInstance<SongItem>().distinctBy { it.id }
                            val isSongsOnlySection = sectionData.items.isNotEmpty() &&
                                sectionData.items.all { it is SongItem } &&
                                !sectionData.title.equals("Listen together", ignoreCase = true)

                            val endpointClick: (() -> Unit)? = sectionData.endpoint?.let { endpoint ->
                                {
                                    when {
                                        endpoint.browseId == "FEmusic_moods_and_genres" ->
                                            navController.navigate("mood_and_genres")
                                        endpoint.params != null ->
                                            navController.navigate("youtube_browse/${endpoint.browseId}?params=${endpoint.params}")
                                        else ->
                                            navController.navigate("browse/${endpoint.browseId}")
                                    }
                                }
                            }

                            val playAllClick: (() -> Unit)? = if (sectionSongs.isNotEmpty()) {
                                {
                                    playerConnection.playQueue(
                                        ListQueue(
                                            title = sectionData.title,
                                            items = sectionSongs.map { it.toMediaMetadata().toMediaItem() },
                                        )
                                    )
                                }
                            } else null

                            item(key = "desktop_hp_section_${section.index}") {
                                if (isSongsOnlySection) {
                                    val gridState = rememberLazyGridState()
                                    val rows = min(4, sectionSongs.size)
                                    DesktopHorizontalGridShelf(
                                        title = sectionData.title,
                                        subtitle = sectionData.label,
                                        rows = rows,
                                        gridHeight = ListItemHeight * rows + 16.dp,
                                        gridState = gridState,
                                        onTitleClick = endpointClick,
                                        onPlayAllClick = playAllClick,
                                    ) {
                                        itemsIndexed(
                                            items = sectionSongs,
                                            key = { _, it -> "hps_${section.index}_${it.id}" },
                                        ) { index, song ->
                                            YouTubeListItem(
                                                item = song,
                                                isActive = song.id == mediaMetadata?.id,
                                                isPlaying = isPlaying,
                                                isSwipeable = false,
                                                shape = listItemShape(index = index % rows, count = rows),
                                                trailingContent = {
                                                    IconButton(
                                                        onClick = {
                                                            menuState.show {
                                                                YouTubeSongMenu(
                                                                    song = song,
                                                                    navController = navController,
                                                                    onDismiss = menuState::dismiss,
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier.desktopHandCursor(),
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(R.drawable.more_vert),
                                                            contentDescription = null,
                                                        )
                                                    }
                                                },
                                                modifier = Modifier
                                                    .width(songItemWidth)
                                                    .desktopHandCursor()
                                                    .desktopContextMenu {
                                                        menuState.show {
                                                            YouTubeSongMenu(
                                                                song = song,
                                                                navController = navController,
                                                                onDismiss = menuState::dismiss,
                                                            )
                                                        }
                                                    }
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (song.id == mediaMetadata?.id) {
                                                                playerConnection.togglePlayPause()
                                                            } else {
                                                                playerConnection.playQueue(
                                                                    YouTubeQueue.radio(song.toMediaMetadata())
                                                                )
                                                            }
                                                        },
                                                        onLongClick = {
                                                            menuState.show {
                                                                YouTubeSongMenu(
                                                                    song = song,
                                                                    navController = navController,
                                                                    onDismiss = menuState::dismiss,
                                                                )
                                                            }
                                                        },
                                                    ),
                                            )
                                        }
                                    }
                                } else {
                                    DesktopHorizontalRowShelf(
                                        title = sectionData.title,
                                        subtitle = sectionData.label,
                                        items = sectionData.items.distinctBy { it.id },
                                        key = { "hpr_${section.index}_${it.id}" },
                                        onTitleClick = endpointClick,
                                        onPlayAllClick = playAllClick,
                                    ) { item ->
                                        DesktopYtMediaCard(
                                            item = item,
                                            navController = navController,
                                            cardWidth = if (sectionData.title.equals("Listen together", ignoreCase = true)) 220.dp else 172.dp,
                                            mediaMetadata = mediaMetadata,
                                            isPlaying = isPlaying,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HomeSection.MoodAndGenres -> {
                        val moods = explorePage?.moodAndGenres.orEmpty()
                        if (moods.isNotEmpty()) {
                            item(key = "desktop_mood_genres") {
                                val gridState = rememberLazyGridState()
                                DesktopHorizontalGridShelf(
                                    title = stringResource(R.string.mood_and_genres),
                                    rows = 4,
                                    gridHeight = (MoodAndGenresButtonHeight + 12.dp) * 4 + 12.dp,
                                    gridState = gridState,
                                    onTitleClick = { navController.navigate("mood_and_genres") },
                                ) {
                                    itemsIndexed(
                                        items = moods,
                                        key = { idx, it -> "mg_${idx}_${it.title}" },
                                    ) { _, mood ->
                                        MoodAndGenresButton(
                                            title = mood.title,
                                            onClick = {
                                                navController.navigate(
                                                    "youtube_browse/${mood.endpoint.browseId}?params=${mood.endpoint.params}"
                                                )
                                            },
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .width(196.dp)
                                                .desktopHandCursor(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading && homePage?.sections.isNullOrEmpty()) {
                item(key = "desktop_home_shimmer") {
                    ShimmerHost(modifier = Modifier.padding(horizontal = 24.dp)) {
                        TextPlaceholder(height = 28.dp, modifier = Modifier.width(200.dp))
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(5) { GridItemPlaceHolder() }
                        }
                    }
                }
            }
        }
    }

    if (showAnnouncementBottomSheet && announcement != null) {
        HomeAnnouncementBottomSheet(
            announcement = announcement,
            repository = viewModel.announcementRepository,
            onDismissRequest = { showAnnouncementBottomSheet = false },
        )
    }
}
