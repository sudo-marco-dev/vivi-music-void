/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.utils.YouTubeUrlParser
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.EnableSettingsPopupKey
import com.music.vivi.constants.ListenTogetherInTopBarKey
import com.music.vivi.constants.PauseSearchHistoryKey
import com.music.vivi.db.entities.SearchHistory
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.queues.YouTubeAlbumRadio
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.screens.Screens
import com.music.vivi.ui.screens.SettingsDropdownMenu
import com.music.vivi.utils.joinByBullet
import com.music.vivi.utils.rememberPreference
import com.music.vivi.viewmodels.HomeViewModel
import com.music.vivi.viewmodels.OnlineSearchSuggestionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.URLEncoder

@Composable
fun DesktopTopBar(
    navController: NavHostController,
    currentRoute: String?,
    desktopState: DesktopShellState,
    homeViewModel: HomeViewModel,
    showHistoryButton: Boolean,
    keyboardHandler: DesktopKeyboardHandler,
    modifier: Modifier = Modifier,
    suggestionViewModel: OnlineSearchSuggestionViewModel = hiltViewModel(),
) {
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val accountImageUrl by homeViewModel.accountImageUrl.collectAsState()
    val suggestionState by suggestionViewModel.viewState.collectAsState()
    val (enableSettingsPopup) = rememberPreference(EnableSettingsPopupKey, defaultValue = true)
    val (listenTogetherInTopBar) = rememberPreference(ListenTogetherInTopBarKey, defaultValue = true)
    val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

    var searchQuery by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    var isSearchFocused by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(false) }
    var searchBarHeightPx by remember { mutableStateOf(44) }
    var searchBarWidthPx by remember { mutableStateOf(440) }
    var showSettingsDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(desktopState.searchFocusTrigger) {
        if (desktopState.searchFocusTrigger > 0) {
            showSuggestions = true
        }
    }

    keyboardHandler.onCollapseSearchDropdown = {
        showSuggestions = false
        focusManager.clearFocus()
    }

    val performSearch: (String) -> Unit = remember(navController, playerConnection, pauseSearchHistory) {
        { rawQuery ->
            val trimmed = rawQuery.trim()
            if (trimmed.isNotEmpty()) {
                showSuggestions = false
                focusManager.clearFocus()
                desktopState.isFullscreenPlayerOpen = false

                when (val parsedUrl = YouTubeUrlParser.parse(trimmed)) {
                    is YouTubeUrlParser.ParsedUrl.Video -> {
                        playerConnection?.playQueue(
                            YouTubeQueue(WatchEndpoint(videoId = parsedUrl.id))
                        )
                    }
                    is YouTubeUrlParser.ParsedUrl.Artist -> {
                        navController.navigate("artist/${parsedUrl.id}")
                    }
                    null -> {
                        navController.navigate("search/${URLEncoder.encode(trimmed, "UTF-8")}")
                    }
                }

                if (!pauseSearchHistory) {
                    scope.launch(Dispatchers.IO) {
                        database.query {
                            insert(SearchHistory(query = trimmed))
                        }
                    }
                }
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 12.dp),
    ) {
        // Left: App logo + Back / Forward + Home
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.icon),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .desktopHandCursor()
                    .clickable {
                        desktopState.isFullscreenPlayerOpen = false
                        navController.navigate(Screens.Home.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
            )

            Spacer(Modifier.width(4.dp))

            IconButton(
                onClick = { desktopState.navHistory.navigateBack() },
                enabled = desktopState.navHistory.canGoBack,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .size(34.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.chevron_leftpx),
                    contentDescription = stringResource(R.string.desktop_back),
                    modifier = Modifier.size(18.dp),
                )
            }

            IconButton(
                onClick = { desktopState.navHistory.navigateForward() },
                enabled = desktopState.navHistory.canGoForward,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .size(34.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.chevron_right_px),
                    contentDescription = stringResource(R.string.desktop_forward),
                    modifier = Modifier.size(18.dp),
                )
            }

            val isHomeSelected = currentRoute == Screens.Home.route
            IconButton(
                onClick = {
                    desktopState.isFullscreenPlayerOpen = false
                    navController.navigate(Screens.Home.route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isHomeSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (isHomeSelected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
                modifier = Modifier
                    .size(36.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(CircleShape),
            ) {
                Icon(
                    painter = painterResource(
                        if (isHomeSelected) R.drawable.home_filled else R.drawable.home_outlined
                    ),
                    contentDescription = stringResource(R.string.home),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Center: Persistent Spotify-style Search Pill + Live Suggestions Popup
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .widthIn(min = 280.dp, max = 500.dp)
                    .fillMaxWidth()
                    .onSizeChanged {
                        searchBarWidthPx = it.width
                        searchBarHeightPx = it.height
                    },
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isSearchFocused) {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = if (isSearchFocused) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = stringResource(R.string.search),
                            tint = if (isSearchFocused) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp),
                        )

                        Spacer(Modifier.width(10.dp))

                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (searchQuery.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.desktop_search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { updated ->
                                    searchQuery = updated
                                    suggestionViewModel.query.value = updated.text
                                    showSuggestions = true
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { performSearch(searchQuery.text) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(desktopState.searchFocusRequester)
                                    .onFocusChanged { focusState ->
                                        isSearchFocused = focusState.isFocused
                                        if (focusState.isFocused) {
                                            showSuggestions = true
                                        }
                                    },
                            )
                        }

                        if (searchQuery.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    searchQuery = TextFieldValue()
                                    suggestionViewModel.query.value = ""
                                },
                                modifier = Modifier
                                    .size(28.dp)
                                    .desktopHandCursor(),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else if (!isSearchFocused) {
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(6.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "Ctrl+K",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(Modifier.width(4.dp))

                        IconButton(
                            onClick = {
                                showSuggestions = false
                                focusManager.clearFocus()
                                desktopState.isFullscreenPlayerOpen = false
                                navController.navigate(Screens.Search.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            modifier = Modifier
                                .size(28.dp)
                                .desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.explore_outlined),
                                contentDescription = stringResource(R.string.desktop_browse_all),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                val hasSuggestions = suggestionState.history.isNotEmpty() ||
                    suggestionState.suggestions.isNotEmpty() ||
                    suggestionState.items.isNotEmpty()

                if (showSuggestions && isSearchFocused && hasSuggestions) {
                    val popupWidthDp = with(density) { searchBarWidthPx.toDp() }
                    Popup(
                        alignment = Alignment.TopCenter,
                        offset = IntOffset(0, searchBarHeightPx + with(density) { 6.dp.roundToPx() }),
                        onDismissRequest = { showSuggestions = false },
                        properties = PopupProperties(focusable = false),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 8.dp,
                            shadowElevation = 12.dp,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .width(popupWidthDp.coerceAtLeast(320.dp))
                                .heightIn(max = 420.dp),
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                            ) {
                                items(
                                    items = suggestionState.history.take(5),
                                    key = { "hist_${it.id}_${it.query}" },
                                ) { historyItem ->
                                    SearchSuggestionQueryRow(
                                        iconRes = R.drawable.history,
                                        text = historyItem.query,
                                        onClick = {
                                            searchQuery = TextFieldValue(historyItem.query)
                                            performSearch(historyItem.query)
                                        },
                                    )
                                }

                                items(
                                    items = suggestionState.suggestions.take(6),
                                    key = { "sug_$it" },
                                ) { suggestion ->
                                    SearchSuggestionQueryRow(
                                        iconRes = R.drawable.search,
                                        text = suggestion,
                                        onClick = {
                                            searchQuery = TextFieldValue(suggestion)
                                            performSearch(suggestion)
                                        },
                                    )
                                }

                                if (suggestionState.items.isNotEmpty()) {
                                    item(key = "items_divider") {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 12.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                        )
                                    }

                                    items(
                                        items = suggestionState.items.take(6),
                                        key = { "yt_${it.id}" },
                                    ) { ytItem ->
                                        SearchSuggestionYtItemRow(
                                            item = ytItem,
                                            onClick = {
                                                showSuggestions = false
                                                focusManager.clearFocus()
                                                desktopState.isFullscreenPlayerOpen = false
                                                when (ytItem) {
                                                    is SongItem -> playerConnection?.playQueue(
                                                        YouTubeQueue.radio(ytItem.toMediaMetadata())
                                                    )
                                                    is AlbumItem -> navController.navigate("album/${ytItem.id}")
                                                    is ArtistItem -> navController.navigate("artist/${ytItem.id}")
                                                    is PlaylistItem -> navController.navigate("online_playlist/${ytItem.id}")
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right: History, Stats, Listen Together, Shortcuts (?), Account / Settings
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showHistoryButton) {
                IconButton(
                    onClick = {
                        desktopState.isFullscreenPlayerOpen = false
                        navController.navigate("history")
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .desktopHandCursor()
                        .desktopFocusRing(CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.music_history),
                        contentDescription = stringResource(R.string.history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            IconButton(
                onClick = {
                    desktopState.isFullscreenPlayerOpen = false
                    navController.navigate("stats")
                },
                modifier = Modifier
                    .size(36.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.stats),
                    contentDescription = stringResource(R.string.stats),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (listenTogetherInTopBar) {
                IconButton(
                    onClick = {
                        desktopState.isFullscreenPlayerOpen = false
                        navController.navigate("listen_together_from_topbar")
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .desktopHandCursor()
                        .desktopFocusRing(CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.group_outlined),
                        contentDescription = stringResource(R.string.together),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            IconButton(
                onClick = { desktopState.isShortcutsDialogOpen = true },
                modifier = Modifier
                    .size(36.dp)
                    .desktopHandCursor()
                    .desktopFocusRing(CircleShape),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Text(
                        text = "?",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Box {
                IconButton(
                    onClick = {
                        if (enableSettingsPopup) {
                            showSettingsDropdown = true
                        } else {
                            desktopState.isFullscreenPlayerOpen = false
                            navController.navigate("settings")
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .desktopHandCursor()
                        .desktopFocusRing(CircleShape),
                ) {
                    if (accountImageUrl != null) {
                        AsyncImage(
                            model = accountImageUrl,
                            contentDescription = stringResource(R.string.account),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.settings),
                            contentDescription = stringResource(R.string.settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                SettingsDropdownMenu(
                    expanded = showSettingsDropdown,
                    onDismissRequest = { showSettingsDropdown = false },
                    onNavigate = { route ->
                        desktopState.isFullscreenPlayerOpen = false
                        navController.navigate(route)
                    },
                    homeViewModel = homeViewModel,
                )
            }
        }
    }
}

@Composable
private fun SearchSuggestionQueryRow(
    iconRes: Int,
    text: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isHovered) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .hoverable(interactionSource)
            .desktopHandCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchSuggestionYtItemRow(
    item: YTItem,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val subtitle = when (item) {
        is SongItem -> joinByBullet(
            item.artists.joinToString(", ") { it.name },
            item.album?.name
        )
        is AlbumItem -> joinByBullet(
            item.artists?.joinToString(", ") { it.name },
            item.year?.toString()
        )
        is ArtistItem -> stringResource(R.string.artists)
        is PlaylistItem -> item.author?.name ?: stringResource(R.string.playlists)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isHovered) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .hoverable(interactionSource)
            .desktopHandCursor()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        AsyncImage(
            model = item.thumbnail,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(if (item is ArtistItem) CircleShape else RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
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
