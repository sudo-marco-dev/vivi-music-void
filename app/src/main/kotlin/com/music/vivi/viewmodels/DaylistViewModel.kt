/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.viewmodels

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.PlaylistEntity
import com.music.vivi.db.entities.PlaylistSongMap
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.playback.PlayerConnection
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.utils.DaylistGenerator
import com.music.vivi.utils.DaylistSnapshot
import com.music.vivi.utils.DaylistTimeSlot
import com.music.vivi.utils.DaylistTrack
import com.music.vivi.utils.PureMusicFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import javax.inject.Inject

data class DaylistUiState(
    val slotName: String = "",
    val slotDisplayName: String = "",
    val nextUpdateTime: String = "",
    val vibeTitle: String = "",
    val tags: List<String> = emptyList(),
    val gradientColors: List<Color> = DaylistTimeSlot.forHour(LocalDateTime.now().hour).gradientHex.map(::Color),
    val tracks: List<DaylistTrack> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isSavingSnapshot: Boolean = false,
)

@HiltViewModel
class DaylistViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DaylistUiState())
    val uiState: StateFlow<DaylistUiState> = _uiState.asStateFlow()

    init {
        load(forceRefresh = false)
        viewModelScope.launch(Dispatchers.IO) {
            PureMusicFilter.observeConfig(context)
                .drop(1)
                .collect {
                    load(forceRefresh = false)
                }
        }
    }

    fun load(forceRefresh: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value.tracks.isEmpty()) {
                _uiState.value = _uiState.value.copy(isLoading = true)
            } else if (forceRefresh) {
                _uiState.value = _uiState.value.copy(isRefreshing = true)
            }

            val snapshot = DaylistGenerator.loadOrGenerate(
                context = context,
                database = database,
                forceRefresh = forceRefresh,
            )
            applySnapshot(snapshot)
        }
    }

    fun refreshDaylist() = load(forceRefresh = true)

    fun playDaylist(playerConnection: PlayerConnection, startIndex: Int = 0) {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) return
        val items = tracks.map { it.toMediaMetadata().toMediaItem() }
        playerConnection.playQueue(
            ListQueue(
                title = "daylist",
                items = items,
                startIndex = startIndex.coerceIn(0, items.lastIndex),
            )
        )
    }

    fun shuffleDaylist(playerConnection: PlayerConnection) {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) return
        val items = tracks.shuffled().map { it.toMediaMetadata().toMediaItem() }
        playerConnection.playQueue(
            ListQueue(
                title = "daylist",
                items = items,
                startIndex = 0,
            )
        )
    }

    suspend fun saveSnapshotAsPlaylist(): String? = withContext(Dispatchers.IO) {
        val current = _uiState.value
        if (current.tracks.isEmpty()) return@withContext null

        _uiState.value = current.copy(isSavingSnapshot = true)
        return@withContext try {
            val shortTitle = current.vibeTitle
                .takeIf { it.isNotBlank() }
                ?.let { if (it.length > 42) it.take(42).trim() else it }
                ?: current.slotDisplayName.lowercase()
            val playlistName = "daylist • $shortTitle"
            val playlistEntity = PlaylistEntity(
                name = playlistName,
                thumbnailUrl = current.tracks.firstOrNull()?.thumbnailUrl,
                isLocal = true,
            )
            database.transaction {
                insert(playlistEntity)
                current.tracks.forEachIndexed { idx, track ->
                    insert(track.toMediaMetadata())
                    insert(
                        PlaylistSongMap(
                            songId = track.id,
                            playlistId = playlistEntity.id,
                            position = idx,
                        )
                    )
                }
            }
            playlistName
        } finally {
            _uiState.value = _uiState.value.copy(isSavingSnapshot = false)
        }
    }

    private fun applySnapshot(snapshot: DaylistSnapshot) {
        _uiState.value = DaylistUiState(
            slotName = snapshot.slotName,
            slotDisplayName = snapshot.slotDisplayName,
            nextUpdateTime = snapshot.nextUpdateTime,
            vibeTitle = snapshot.vibeTitle,
            tags = snapshot.tags,
            gradientColors = snapshot.gradientHex.map(::Color),
            tracks = snapshot.tracks,
            isLoading = false,
            isRefreshing = false,
            isSavingSnapshot = false,
        )
    }
}
