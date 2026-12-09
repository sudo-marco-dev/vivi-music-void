/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.db.entities.LyricsEntity
import com.music.vivi.di.LyricsHelperEntryPoint
import com.music.vivi.ui.component.LocalBottomSheetPageState
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.Lyrics
import com.music.vivi.ui.menu.LyricsMenu
import com.music.vivi.ui.utils.ShowOffsetDialog
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared Desktop Lyrics host used by both [DesktopRightPanel] and [DesktopFullscreenPlayer].
 * Explicitly triggers [LyricsHelperEntryPoint] fetch on track change or retry, persists results into
 * Room so [Lyrics] updates reactively, and prevents infinite loading spinners via bounded timeouts
 * and explicit not-found/retry UI.
 */
@Composable
fun DesktopLyricsHost(
    modifier: Modifier = Modifier,
    extraBottomPadding: Dp = 16.dp,
    lightContentOnDarkBackdrop: Boolean = false,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val menuState = LocalMenuState.current
    val bottomSheetPageState = LocalBottomSheetPageState.current

    val mediaMetadata by playerConnection?.mediaMetadata?.collectAsState()
        ?: remember { mutableStateOf(null) }
    val currentLyrics by playerConnection?.currentLyrics?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }

    var fetchAttempt by remember(mediaMetadata?.id) { mutableIntStateOf(0) }
    var isFetching by remember(mediaMetadata?.id) { mutableStateOf(false) }
    var fetchTimedOutOrFailed by remember(mediaMetadata?.id) { mutableStateOf(false) }

    val openLyricsMenu: () -> Unit = {
        mediaMetadata?.let { meta ->
            menuState.show {
                LyricsMenu(
                    lyricsProvider = { currentLyrics },
                    songProvider = { currentSong?.song },
                    mediaMetadataProvider = { meta },
                    onDismiss = menuState::dismiss,
                    onShowOffsetDialog = {
                        bottomSheetPageState.show {
                            ShowOffsetDialog(songProvider = { currentSong?.song })
                        }
                    },
                )
            }
        }
    }

    LaunchedEffect(mediaMetadata?.id, currentLyrics?.lyrics, fetchAttempt) {
        val meta = mediaMetadata ?: return@LaunchedEffect
        val cachedText = currentLyrics?.lyrics
        val shouldFetch = cachedText == null || (fetchAttempt > 0 && cachedText == LyricsEntity.LYRICS_NOT_FOUND)
        if (!shouldFetch) {
            isFetching = false
            fetchTimedOutOrFailed = false
            return@LaunchedEffect
        }
        isFetching = true
        fetchTimedOutOrFailed = false
        delay(200)
        val result = withContext(Dispatchers.IO) {
            withTimeoutOrNull(14_000L) {
                runCatching {
                    val entryPoint = EntryPointAccessors.fromApplication(
                        context.applicationContext,
                        LyricsHelperEntryPoint::class.java,
                    )
                    entryPoint.lyricsHelper().getLyrics(meta)
                }.getOrNull()
            }
        }
        if (result != null && result.lyrics.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    database.query {
                        upsert(LyricsEntity(meta.id, result.lyrics, result.provider))
                    }
                }
            }
            fetchTimedOutOrFailed = false
        } else {
            fetchTimedOutOrFailed = true
        }
        isFetching = false
    }

    val lyricsText = currentLyrics?.lyrics?.replace("\uFEFF", "")?.trim()
    val foregroundTint = if (lightContentOnDarkBackdrop) Color.White else MaterialTheme.colorScheme.onSurface

    Box(modifier = modifier.fillMaxSize()) {
        when {
            mediaMetadata == null -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.desktop_nothing_playing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = foregroundTint.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            isFetching -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    CircularProgressIndicator(
                        color = if (lightContentOnDarkBackdrop) Color.White else MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }

            lyricsText == null || lyricsText == LyricsEntity.LYRICS_NOT_FOUND || fetchTimedOutOrFailed -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = foregroundTint.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = openLyricsMenu,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.search),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.search))
                        }

                        OutlinedButton(
                            onClick = {
                                fetchTimedOutOrFailed = false
                                isFetching = true
                                fetchAttempt++
                            },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.desktopHandCursor(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.refresh),
                                contentDescription = null,
                                tint = foregroundTint,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.refetch),
                                color = foregroundTint,
                            )
                        }
                    }
                }
            }

            else -> {
                Lyrics(
                    sliderPositionProvider = { null },
                    showLyrics = true,
                    extraBottomPadding = extraBottomPadding,
                    modifier = Modifier.fillMaxSize(),
                )

                // Quick Lyrics Menu trigger (manual search, provider switch, offset sync)
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.36f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    IconButton(
                        onClick = openLyricsMenu,
                        modifier = Modifier
                            .size(32.dp)
                            .desktopHandCursor(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_vert),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
