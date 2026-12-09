/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.music.vivi.constants.DesktopLeftSidebarWidthKey
import com.music.vivi.constants.DesktopModePreference
import com.music.vivi.constants.DesktopModePreferenceKey
import com.music.vivi.constants.DesktopRightPanelTabKey
import com.music.vivi.constants.DesktopRightPanelWidthKey
import com.music.vivi.constants.DesktopSidebarCollapsedKey
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.rememberEnumPreference
import com.music.vivi.utils.rememberPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.net.URLEncoder

enum class DesktopRightPaneTab {
    NONE,
    NOW_PLAYING,
    QUEUE,
    LYRICS,
}

val LocalIsDesktopMode = staticCompositionLocalOf { false }
val LocalDesktopState = compositionLocalOf<DesktopShellState?> { null }

fun isSamsungDexMode(context: Context): Boolean {
    val config = context.resources.configuration
    val isDeskUiMode =
        (config.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_DESK
    if (isDeskUiMode) return true

    return runCatching {
        val configClass = config.javaClass
        val enabledFlag = configClass.getField("SEM_DESKTOP_MODE_ENABLED").getInt(configClass)
        val currentFlag = configClass.getField("semDesktopModeEnabled").getInt(config)
        currentFlag == enabledFlag
    }.getOrDefault(false)
}

@Composable
fun rememberIsDesktopMode(rawWindowWidthDp: Dp): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val preference by rememberEnumPreference(
        key = DesktopModePreferenceKey,
        defaultValue = DesktopModePreference.AUTO,
    )
    val isDex = remember(configuration, context) {
        isSamsungDexMode(context)
    }
    return remember(preference, rawWindowWidthDp, isDex) {
        when (preference) {
            DesktopModePreference.AUTO -> rawWindowWidthDp >= 840.dp || isDex
            DesktopModePreference.ALWAYS_DESKTOP -> true
            DesktopModePreference.ALWAYS_MOBILE -> false
        }
    }
}

@Stable
class DesktopNavigationHistory(
    private val navController: NavHostController,
) {
    private val forwardStack = mutableStateListOf<String>()
    var currentResolvedRoute by mutableStateOf<String?>(null)
        private set
    private var isRestoringForward = false
    private var isGoingBack = false

    var canGoBack by mutableStateOf(false)
        private set

    val canGoForward: Boolean
        get() = forwardStack.isNotEmpty()

    fun syncCurrentEntry(entry: NavBackStackEntry?) {
        canGoBack = navController.previousBackStackEntry != null
        val resolved = resolveRoute(entry) ?: return
        val previous = currentResolvedRoute

        when {
            isRestoringForward -> {
                isRestoringForward = false
            }
            isGoingBack -> {
                isGoingBack = false
            }
            previous != null && previous != resolved -> {
                forwardStack.clear()
            }
        }
        currentResolvedRoute = resolved
    }

    fun navigateBack(): Boolean {
        if (navController.previousBackStackEntry == null) return false
        currentResolvedRoute?.let { current ->
            if (forwardStack.lastOrNull() != current) {
                forwardStack.add(current)
            }
        }
        isGoingBack = true
        val popped = navController.popBackStack()
        if (!popped) {
            isGoingBack = false
            if (forwardStack.isNotEmpty()) {
                forwardStack.removeAt(forwardStack.lastIndex)
            }
        }
        canGoBack = navController.previousBackStackEntry != null
        return popped
    }

    fun navigateForward(): Boolean {
        val nextRoute = forwardStack.removeLastOrNull() ?: return false
        isRestoringForward = true
        navController.navigate(nextRoute) {
            launchSingleTop = true
        }
        return true
    }

    private fun resolveRoute(entry: NavBackStackEntry?): String? {
        val template = entry?.destination?.route ?: return null
        val args = entry.arguments ?: return template
        var resolved = template
        val regex = Regex("\\{([^}]+)\\}")
        val matches = regex.findAll(template).toList()
        for (match in matches) {
            val key = match.groupValues[1]
            @Suppress("DEPRECATION")
            val rawValue = args.get(key)?.toString()
            if (rawValue != null) {
                val encoded = if (key == "query") {
                    URLEncoder.encode(rawValue, "UTF-8")
                } else {
                    Uri.encode(rawValue)
                }
                resolved = resolved.replace("{$key}", encoded)
            } else {
                // Strip optional unset query parameters like ?params={params} or &params={params}
                resolved = resolved
                    .replace("?$key={$key}", "")
                    .replace("&$key={$key}", "")
                    .replace("{$key}", "")
            }
        }
        return resolved
    }
}

@Stable
class DesktopShellState(
    val navHistory: DesktopNavigationHistory,
    private val context: Context,
    private val scope: CoroutineScope,
    initialSidebarCollapsed: Boolean,
    initialRightPaneTab: DesktopRightPaneTab,
    initialLeftWidthDp: Float,
    initialRightWidthDp: Float,
) {
    companion object {
        const val LEFT_MIN_DP = 180f
        const val LEFT_MAX_DP = 420f
        const val LEFT_DEFAULT_DP = 260f
        const val LEFT_COLLAPSE_THRESHOLD_DP = 130f
        const val LEFT_RAIL_DP = 72f

        const val RIGHT_MIN_DP = 260f
        const val RIGHT_MAX_DP = 460f
        const val RIGHT_DEFAULT_DP = 320f
        const val RIGHT_COLLAPSE_THRESHOLD_DP = 180f
    }

    var isSidebarCollapsed by mutableStateOf(initialSidebarCollapsed)
        private set

    var rightPaneTab by mutableStateOf(initialRightPaneTab)
        private set

    private var savedExpandedLeftDp by mutableFloatStateOf(
        initialLeftWidthDp.coerceIn(LEFT_MIN_DP, LEFT_MAX_DP)
    )
    private var rawLeftDragDp by mutableFloatStateOf(
        if (initialSidebarCollapsed) LEFT_RAIL_DP else initialLeftWidthDp.coerceIn(LEFT_MIN_DP, LEFT_MAX_DP)
    )
    var leftSidebarWidthDp by mutableStateOf(
        if (initialSidebarCollapsed) LEFT_RAIL_DP.dp else initialLeftWidthDp.coerceIn(LEFT_MIN_DP, LEFT_MAX_DP).dp
    )
        private set

    private var rawRightDragDp by mutableFloatStateOf(
        initialRightWidthDp.coerceIn(RIGHT_MIN_DP, RIGHT_MAX_DP)
    )
    var rightPanelWidthDp by mutableStateOf(
        initialRightWidthDp.coerceIn(RIGHT_MIN_DP, RIGHT_MAX_DP).dp
    )
        private set

    var isDraggingLeftDivider by mutableStateOf(false)
        private set
    var isDraggingRightDivider by mutableStateOf(false)
        private set

    var isFullscreenPlayerOpen by mutableStateOf(false)
    var isShortcutsDialogOpen by mutableStateOf(false)
    var showCreatePlaylistDialog by mutableStateOf(false)
    var showAudioDeviceDialog by mutableStateOf(false)
    var isTextInputFocused by mutableStateOf(false)

    val searchFocusRequester = FocusRequester()
    var searchFocusTrigger by mutableStateOf(0)
        private set

    fun syncPreferences(
        collapsed: Boolean,
        leftWidthDp: Float,
        rightWidthDp: Float,
    ) {
        if (!isDraggingLeftDivider) {
            savedExpandedLeftDp = leftWidthDp.coerceIn(LEFT_MIN_DP, LEFT_MAX_DP)
            isSidebarCollapsed = collapsed
            leftSidebarWidthDp = if (collapsed) LEFT_RAIL_DP.dp else savedExpandedLeftDp.dp
            rawLeftDragDp = if (collapsed) LEFT_RAIL_DP else savedExpandedLeftDp
        }
        if (!isDraggingRightDivider) {
            val clampedRight = rightWidthDp.coerceIn(RIGHT_MIN_DP, RIGHT_MAX_DP)
            rightPanelWidthDp = clampedRight.dp
            rawRightDragDp = clampedRight
        }
    }

    fun updateSidebarCollapsed(collapsed: Boolean) {
        isSidebarCollapsed = collapsed
        leftSidebarWidthDp = if (collapsed) LEFT_RAIL_DP.dp else savedExpandedLeftDp.dp
        rawLeftDragDp = if (collapsed) LEFT_RAIL_DP else savedExpandedLeftDp
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopSidebarCollapsedKey] = collapsed
            }
        }
    }

    fun toggleSidebarCollapsed() {
        updateSidebarCollapsed(!isSidebarCollapsed)
    }

    fun onLeftDividerDragStart() {
        isDraggingLeftDivider = true
        rawLeftDragDp = if (isSidebarCollapsed) LEFT_RAIL_DP else leftSidebarWidthDp.value
    }

    fun onLeftDividerDrag(deltaDp: Float) {
        if (!isDraggingLeftDivider) onLeftDividerDragStart()
        rawLeftDragDp = (rawLeftDragDp + deltaDp).coerceIn(48f, LEFT_MAX_DP)
        if (rawLeftDragDp < LEFT_COLLAPSE_THRESHOLD_DP) {
            isSidebarCollapsed = true
            leftSidebarWidthDp = LEFT_RAIL_DP.dp
        } else {
            val clamped = rawLeftDragDp.coerceIn(LEFT_MIN_DP, LEFT_MAX_DP)
            isSidebarCollapsed = false
            savedExpandedLeftDp = clamped
            leftSidebarWidthDp = clamped.dp
        }
    }

    fun onLeftDividerDragEnd() {
        isDraggingLeftDivider = false
        val collapsed = rawLeftDragDp < LEFT_COLLAPSE_THRESHOLD_DP
        isSidebarCollapsed = collapsed
        if (collapsed) {
            leftSidebarWidthDp = LEFT_RAIL_DP.dp
        } else {
            val finalWidth = rawLeftDragDp.coerceIn(LEFT_MIN_DP, LEFT_MAX_DP)
            savedExpandedLeftDp = finalWidth
            leftSidebarWidthDp = finalWidth.dp
        }
        val persistedWidth = savedExpandedLeftDp
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopSidebarCollapsedKey] = collapsed
                prefs[DesktopLeftSidebarWidthKey] = persistedWidth
            }
        }
    }

    fun resetLeftDividerWidth() {
        isDraggingLeftDivider = false
        isSidebarCollapsed = false
        savedExpandedLeftDp = LEFT_DEFAULT_DP
        rawLeftDragDp = LEFT_DEFAULT_DP
        leftSidebarWidthDp = LEFT_DEFAULT_DP.dp
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopSidebarCollapsedKey] = false
                prefs[DesktopLeftSidebarWidthKey] = LEFT_DEFAULT_DP
            }
        }
    }

    fun onRightDividerDragStart() {
        isDraggingRightDivider = true
        rawRightDragDp = rightPanelWidthDp.value
    }

    fun onRightDividerDrag(deltaWidthDp: Float) {
        if (!isDraggingRightDivider) onRightDividerDragStart()
        rawRightDragDp = (rawRightDragDp + deltaWidthDp).coerceIn(120f, RIGHT_MAX_DP)
        val visualWidth = rawRightDragDp.coerceIn(RIGHT_COLLAPSE_THRESHOLD_DP, RIGHT_MAX_DP)
        rightPanelWidthDp = visualWidth.dp
    }

    fun onRightDividerDragEnd() {
        isDraggingRightDivider = false
        if (rawRightDragDp < RIGHT_COLLAPSE_THRESHOLD_DP) {
            rightPanelWidthDp = RIGHT_DEFAULT_DP.dp
            updateRightPane(DesktopRightPaneTab.NONE)
        } else {
            val finalWidth = rawRightDragDp.coerceIn(RIGHT_MIN_DP, RIGHT_MAX_DP)
            rightPanelWidthDp = finalWidth.dp
            scope.launch {
                context.dataStore.edit { prefs ->
                    prefs[DesktopRightPanelWidthKey] = finalWidth
                }
            }
        }
    }

    fun resetRightDividerWidth() {
        isDraggingRightDivider = false
        rawRightDragDp = RIGHT_DEFAULT_DP
        rightPanelWidthDp = RIGHT_DEFAULT_DP.dp
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopRightPanelWidthKey] = RIGHT_DEFAULT_DP
            }
        }
    }

    fun updateRightPane(tab: DesktopRightPaneTab) {
        rightPaneTab = tab
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopRightPanelTabKey] = tab.name
            }
        }
    }

    fun setRightPane(tab: DesktopRightPaneTab) {
        updateRightPane(tab)
    }

    fun toggleRightPane(tab: DesktopRightPaneTab) {
        val next = if (rightPaneTab == tab) DesktopRightPaneTab.NONE else tab
        updateRightPane(next)
    }

    fun navigateToTopLevel(navController: NavHostController, route: String) {
        isFullscreenPlayerOpen = false
        val popped = runCatching {
            navController.popBackStack(route, inclusive = false)
        }.getOrDefault(false)
        if (!popped) {
            navController.navigate(route) {
                popUpTo(navController.graph.startDestinationId) {
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    fun requestSearchFocus() {
        searchFocusTrigger++
        runCatching { searchFocusRequester.requestFocus() }
    }
}

@Composable
fun rememberDesktopShellState(
    navController: NavHostController,
): DesktopShellState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedCollapsed by rememberPreference(DesktopSidebarCollapsedKey, defaultValue = false)
    val savedLeftWidth by rememberPreference(
        DesktopLeftSidebarWidthKey,
        defaultValue = DesktopShellState.LEFT_DEFAULT_DP,
    )
    val savedRightWidth by rememberPreference(
        DesktopRightPanelWidthKey,
        defaultValue = DesktopShellState.RIGHT_DEFAULT_DP,
    )
    val savedRightTab by rememberEnumPreference(
        key = DesktopRightPanelTabKey,
        defaultValue = DesktopRightPaneTab.NOW_PLAYING,
    )

    val navHistory = remember(navController) { DesktopNavigationHistory(navController) }
    val state = remember(navHistory, context, scope) {
        DesktopShellState(
            navHistory = navHistory,
            context = context,
            scope = scope,
            initialSidebarCollapsed = savedCollapsed,
            initialRightPaneTab = savedRightTab,
            initialLeftWidthDp = savedLeftWidth,
            initialRightWidthDp = savedRightWidth,
        )
    }

    androidx.compose.runtime.LaunchedEffect(savedCollapsed, savedLeftWidth, savedRightWidth) {
        state.syncPreferences(
            collapsed = savedCollapsed,
            leftWidthDp = savedLeftWidth,
            rightWidthDp = savedRightWidth,
        )
    }

    DisposableEffect(navController, navHistory) {
        val listener = NavController.OnDestinationChangedListener { controller, _, _ ->
            navHistory.syncCurrentEntry(controller.currentBackStackEntry)
        }
        navController.addOnDestinationChangedListener(listener)
        navHistory.syncCurrentEntry(navController.currentBackStackEntry)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
        }
    }

    return state
}
