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
import com.music.vivi.constants.DesktopModePreference
import com.music.vivi.constants.DesktopModePreferenceKey
import com.music.vivi.constants.DesktopRightPanelTabKey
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
) {
    var isSidebarCollapsed by mutableStateOf(initialSidebarCollapsed)
        private set

    var rightPaneTab by mutableStateOf(initialRightPaneTab)
        private set

    var isFullscreenPlayerOpen by mutableStateOf(false)
    var isShortcutsDialogOpen by mutableStateOf(false)
    var showCreatePlaylistDialog by mutableStateOf(false)
    var showAudioDeviceDialog by mutableStateOf(false)

    val searchFocusRequester = FocusRequester()
    var searchFocusTrigger by mutableStateOf(0)
        private set

    fun updateSidebarCollapsed(collapsed: Boolean) {
        isSidebarCollapsed = collapsed
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopSidebarCollapsedKey] = collapsed
            }
        }
    }

    fun toggleSidebarCollapsed() {
        updateSidebarCollapsed(!isSidebarCollapsed)
    }

    fun setRightPane(tab: DesktopRightPaneTab) {
        rightPaneTab = tab
        scope.launch {
            context.dataStore.edit { prefs ->
                prefs[DesktopRightPanelTabKey] = tab.name
            }
        }
    }

    fun toggleRightPane(tab: DesktopRightPaneTab) {
        val next = if (rightPaneTab == tab) DesktopRightPaneTab.NONE else tab
        setRightPane(next)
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
