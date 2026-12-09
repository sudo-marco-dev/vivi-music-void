/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.constants.AppBarHeight
import com.music.vivi.ui.component.CreatePlaylistDialog
import com.music.vivi.ui.screens.Screens
import com.music.vivi.ui.screens.navigationBuilder
import com.music.vivi.viewmodels.HomeViewModel
import com.music.vivi.vivimusic.AudioDeviceBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesktopShell(
    navController: NavHostController,
    startDestination: String,
    currentRoute: String?,
    desktopState: DesktopShellState,
    topAppBarScrollBehavior: TopAppBarScrollBehavior,
    activity: Activity,
    snackbarHostState: SnackbarHostState,
    homeViewModel: HomeViewModel,
    showHistoryButton: Boolean,
    keyboardHandler: DesktopKeyboardHandler,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    val frameBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainerLowest
    val centerSurfaceBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface

    val usesCustomDesktopHeader = remember(currentRoute) {
        currentRoute == null ||
            currentRoute == Screens.Home.route ||
            currentRoute == Screens.Search.route ||
            currentRoute == Screens.Library.route ||
            currentRoute == "daylist" ||
            currentRoute.startsWith("search/") ||
            currentRoute.startsWith("album/") ||
            currentRoute == "artist/{artistId}" ||
            currentRoute.startsWith("local_playlist/") ||
            currentRoute.startsWith("online_playlist/") ||
            currentRoute.startsWith("auto_playlist/") ||
            currentRoute.startsWith("cache_playlist/") ||
            currentRoute.startsWith("top_playlist/")
    }

    val desktopAwareInsets = remember(usesCustomDesktopHeader) {
        if (usesCustomDesktopHeader) {
            WindowInsets(left = 0.dp, top = 0.dp, right = 0.dp, bottom = 16.dp)
        } else {
            WindowInsets(left = 0.dp, top = AppBarHeight, right = 0.dp, bottom = 16.dp)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(frameBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
        ) {
            DesktopTopBar(
                navController = navController,
                currentRoute = currentRoute,
                desktopState = desktopState,
                homeViewModel = homeViewModel,
                showHistoryButton = showHistoryButton,
                keyboardHandler = keyboardHandler,
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            ) {
                val effectiveSidebarCollapsed = desktopState.isSidebarCollapsed ||
                    (maxWidth < 980.dp && desktopState.rightPaneTab != DesktopRightPaneTab.NONE)
                val paneSpringSpec = remember {
                    spring<IntSize>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    DesktopLibrarySidebar(
                        navController = navController,
                        currentRoute = currentRoute,
                        currentRouteArgumentsRoute = desktopState.navHistory.currentResolvedRoute,
                        desktopState = desktopState,
                        effectiveCollapsed = effectiveSidebarCollapsed,
                        expandedWidth = desktopState.leftSidebarWidthDp,
                        pureBlack = pureBlack,
                    )

                    DesktopPaneSplitter(
                        onDragStart = { desktopState.onLeftDividerDragStart() },
                        onDragDeltaDp = { deltaDp -> desktopState.onLeftDividerDrag(deltaDp) },
                        onDragEnd = { desktopState.onLeftDividerDragEnd() },
                        onDoubleClickReset = { desktopState.resetLeftDividerWidth() },
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = centerSurfaceBg,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (!usesCustomDesktopHeader) {
                                        Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection)
                                    } else {
                                        Modifier
                                    }
                                ),
                        ) {
                            CompositionLocalProvider(
                                LocalPlayerAwareWindowInsets provides desktopAwareInsets,
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = startDestination,
                                    enterTransition = {
                                        fadeIn(tween(150)) + slideInVertically(tween(150)) { (it * 0.02f).toInt() }
                                    },
                                    exitTransition = { fadeOut(tween(120)) },
                                    popEnterTransition = {
                                        fadeIn(tween(150)) + slideInVertically(tween(150)) { -(it * 0.02f).toInt() }
                                    },
                                    popExitTransition = {
                                        fadeOut(tween(120)) + slideOutVertically(tween(120)) { (it * 0.02f).toInt() }
                                    },
                                ) {
                                    navigationBuilder(
                                        navController = navController,
                                        scrollBehavior = topAppBarScrollBehavior,
                                        activity = activity,
                                        snackbarHostState = snackbarHostState,
                                        homeViewModel = homeViewModel,
                                    )
                                }
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                            ) { data ->
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    actionColor = MaterialTheme.colorScheme.primary,
                                    actionContentColor = MaterialTheme.colorScheme.primary,
                                    dismissActionContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = desktopState.rightPaneTab != DesktopRightPaneTab.NONE,
                        enter = expandHorizontally(paneSpringSpec) + fadeIn(tween(160)),
                        exit = shrinkHorizontally(paneSpringSpec) + fadeOut(tween(120)),
                    ) {
                        Row(modifier = Modifier.fillMaxHeight()) {
                            DesktopPaneSplitter(
                                onDragStart = { desktopState.onRightDividerDragStart() },
                                onDragDeltaDp = { deltaDp -> desktopState.onRightDividerDrag(-deltaDp) },
                                onDragEnd = { desktopState.onRightDividerDragEnd() },
                                onDoubleClickReset = { desktopState.resetRightDividerWidth() },
                            )
                            DesktopRightPanel(
                                navController = navController,
                                desktopState = desktopState,
                                pureBlack = pureBlack,
                            )
                        }
                    }
                }
            }

            DesktopPlayerBar(
                navController = navController,
                desktopState = desktopState,
                pureBlack = pureBlack,
            )
        }

        DesktopFullscreenPlayer(
            visible = desktopState.isFullscreenPlayerOpen,
            navController = navController,
            desktopState = desktopState,
        )

        if (desktopState.isShortcutsDialogOpen) {
            DesktopShortcutsDialog(
                onDismiss = { desktopState.isShortcutsDialogOpen = false },
            )
        }

        if (desktopState.showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                onDismiss = { desktopState.showCreatePlaylistDialog = false },
                onPlaylistCreated = { createdId ->
                    desktopState.showCreatePlaylistDialog = false
                    navController.navigate("local_playlist/$createdId")
                },
            )
        }

        if (desktopState.showAudioDeviceDialog) {
            AudioDeviceBottomSheet(
                onDismiss = { desktopState.showAudioDeviceDialog = false },
            )
        }
    }
}
