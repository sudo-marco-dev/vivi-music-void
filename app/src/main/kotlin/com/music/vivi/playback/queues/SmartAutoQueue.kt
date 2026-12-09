/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.playback.queues

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.innertube.pages.NextResult
import com.music.innertube.pages.RadioChip
import com.music.vivi.db.MusicDatabase
import com.music.vivi.models.MediaMetadata
import com.music.vivi.utils.PureMusicConfig
import com.music.vivi.utils.PureMusicFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import java.lang.ref.WeakReference

data class SmartRadioPlan(
    val title: String?,
    val items: List<SongItem>,
    val mediaItemIndex: Int,
    val endpoint: WatchEndpoint,
    val continuation: String?,
    val radioChips: List<RadioChip>,
)

object SmartAutoQueue {
    @Volatile
    private var appContextRef: WeakReference<Context>? = null

    @Volatile
    private var databaseRef: WeakReference<MusicDatabase>? = null

    fun attachHost(context: Context, database: MusicDatabase) {
        appContextRef = WeakReference(context.applicationContext)
        databaseRef = WeakReference(database)
    }

    suspend fun getActiveFilterConfig(): PureMusicConfig {
        val ctx = appContextRef?.get() ?: return PureMusicConfig()
        return runCatching { PureMusicFilter.getConfig(ctx) }.getOrDefault(PureMusicConfig())
    }

    suspend fun refineRadioInitial(
        seed: MediaMetadata?,
        initialResult: NextResult,
    ): SmartRadioPlan = coroutineScope {
        val config = getActiveFilterConfig()
        val seedId = seed?.id ?: initialResult.endpoint.videoId

        // Locate "Similar" or "Related" chip if present and not already active
        val similarChip = initialResult.radioChips.firstOrNull { chip ->
            chip.title.equals("Similar", ignoreCase = true) ||
                chip.title.equals("Related", ignoreCase = true) ||
                chip.title.contains("similar", ignoreCase = true)
        }

        val similarDeferred = async(Dispatchers.IO) {
            if (similarChip != null && !similarChip.isSelected && seedId != null) {
                YouTube.next(
                    WatchEndpoint(
                        videoId = seedId,
                        playlistId = initialResult.endpoint.playlistId ?: "RDAMVM$seedId",
                        params = similarChip.params,
                    )
                ).getOrNull()
            } else null
        }

        val relatedDeferred = async(Dispatchers.IO) {
            initialResult.relatedEndpoint?.let { YouTube.related(it).getOrNull() }
        }

        val eventsDeferred = async(Dispatchers.IO) {
            runCatching { databaseRef?.get()?.events()?.first()?.take(300) }.getOrNull().orEmpty()
        }

        val similarResult = similarDeferred.await()
        val relatedPage = relatedDeferred.await()
        val recentEvents = eventsDeferred.await()

        // Compute skip / completion telemetry per artist & per song
        val artistAffinity = mutableMapOf<String, Int>()
        val songEarlySkips = mutableMapOf<String, Int>()
        recentEvents.forEach { ev ->
            val songId = ev.song.id
            val primaryArtist = ev.song.artists.firstOrNull()?.name?.trim()?.lowercase()
            if (ev.event.playTime >= 60_000L) {
                if (!primaryArtist.isNullOrBlank()) {
                    artistAffinity[primaryArtist] = (artistAffinity[primaryArtist] ?: 0) + 1
                }
            } else if (ev.event.playTime in 1_000L..14_999L) {
                songEarlySkips[songId] = (songEarlySkips[songId] ?: 0) + 1
                if (!primaryArtist.isNullOrBlank()) {
                    artistAffinity[primaryArtist] = (artistAffinity[primaryArtist] ?: 0) - 1
                }
            }
        }

        val relatedIds = relatedPage?.songs?.map { it.id }?.toSet().orEmpty()
        val similarIds = similarResult?.items?.map { it.id }?.toSet().orEmpty()

        val rawUnion = buildList {
            relatedPage?.songs?.let(::addAll)
            similarResult?.items?.let(::addAll)
            addAll(initialResult.items)
        }.distinctBy { it.id }

        val seedTitleNorm = seed?.title?.trim()?.lowercase()
        val filteredPool = PureMusicFilter.filterSongItems(rawUnion, config)
            .filter { candidate ->
                candidate.id != seedId &&
                    (seedTitleNorm == null || candidate.title.trim().lowercase() != seedTitleNorm)
            }

        if (filteredPool.isEmpty()) {
            val fallbackFiltered = PureMusicFilter.filterSongItems(initialResult.items, config)
                .ifEmpty { initialResult.items }
            val idx = initialResult.currentIndex?.coerceIn(0, (fallbackFiltered.size - 1).coerceAtLeast(0)) ?: 0
            return@coroutineScope SmartRadioPlan(
                title = initialResult.title,
                items = fallbackFiltered,
                mediaItemIndex = idx,
                endpoint = initialResult.endpoint,
                continuation = initialResult.continuation,
                radioChips = initialResult.radioChips,
            )
        }

        val seedArtistIds = seed?.artists?.mapNotNull { it.id }?.toSet().orEmpty()
        val seedArtistNames = seed?.artists?.map { it.name.trim().lowercase() }?.toSet().orEmpty()

        fun isSameSeedArtist(item: SongItem): Boolean {
            if (item.artists.any { !it.id.isNullOrBlank() && it.id in seedArtistIds }) return true
            if (item.artists.any { it.name.trim().lowercase() in seedArtistNames }) return true
            return false
        }

        fun scoreCandidate(item: SongItem): Int {
            var score = 0
            val inRelated = item.id in relatedIds
            val inSimilar = item.id in similarIds
            if (inRelated) score += 50
            if (inSimilar) score += 35
            if (inRelated && inSimilar) score += 40
            if (item.musicVideoType == MUSIC_VIDEO_TYPE_ATV) score += 20
            if (item.album != null) score += 10
            val primaryArtist = item.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
            val netAffinity = (artistAffinity[primaryArtist] ?: 0).coerceIn(-2, 3)
            score += netAffinity * 8
            val skips = (songEarlySkips[item.id] ?: 0).coerceAtMost(3)
            score -= skips * 25
            return score
        }

        val ranked = filteredPool.sortedByDescending { scoreCandidate(it) }

        // Phase 1: Pick tracks 1-5 strictly locked to vibe/similarity with at most 1 repeat of the exact seed artist
        val topFive = mutableListOf<SongItem>()
        val deferred = mutableListOf<SongItem>()
        var seedArtistRepeats = 0
        var lastArtistKey: String? = seedArtistNames.firstOrNull()

        for (candidate in ranked) {
            if (topFive.size >= 5) {
                deferred.add(candidate)
                continue
            }
            val sameSeedArtist = isSameSeedArtist(candidate)
            val candidatePrimaryArtist = candidate.artists.firstOrNull()?.name?.trim()?.lowercase()
            val adjacentSameArtist = candidatePrimaryArtist != null && candidatePrimaryArtist == lastArtistKey

            if ((sameSeedArtist && seedArtistRepeats >= 1) || adjacentSameArtist) {
                deferred.add(candidate)
            } else {
                topFive.add(candidate)
                if (sameSeedArtist) seedArtistRepeats++
                lastArtistKey = candidatePrimaryArtist
            }
        }

        // Fill topFive if constraints held back slots
        while (topFive.size < 5 && deferred.isNotEmpty()) {
            val next = deferred.removeAt(0)
            topFive.add(next)
            lastArtistKey = next.artists.firstOrNull()?.name?.trim()?.lowercase()
        }

        // Phase 2: Tracks 6+ smoothly ordered while avoiding adjacent identical primary artists
        val tail = mutableListOf<SongItem>()
        val tailSkipped = mutableListOf<SongItem>()
        for (candidate in deferred) {
            val candidateArtist = candidate.artists.firstOrNull()?.name?.trim()?.lowercase()
            if (candidateArtist != null && candidateArtist == lastArtistKey) {
                tailSkipped.add(candidate)
            } else {
                tail.add(candidate)
                lastArtistKey = candidateArtist
            }
        }
        tail.addAll(tailSkipped)

        val finalQueueSongs = buildList {
            // Preserve the seed track at index 0 if present in initialResult
            val seedItem = initialResult.items.firstOrNull { it.id == seedId }
            if (seedItem != null) add(seedItem)
            addAll(topFive)
            addAll(tail)
        }.distinctBy { it.id }

        val updatedChips = if (similarChip != null && similarResult != null) {
            initialResult.radioChips.map {
                it.copy(isSelected = it.title == similarChip.title)
            }
        } else {
            initialResult.radioChips
        }

        val activeSeedIndex = finalQueueSongs.indexOfFirst { it.id == seedId }.let { if (it >= 0) it else 0 }

        SmartRadioPlan(
            title = similarResult?.title ?: initialResult.title,
            items = finalQueueSongs,
            mediaItemIndex = activeSeedIndex,
            endpoint = similarResult?.endpoint ?: initialResult.endpoint,
            continuation = similarResult?.continuation ?: initialResult.continuation,
            radioChips = updatedChips,
        )
    }

    suspend fun filterAndRefinePage(items: List<SongItem>): List<SongItem> {
        val config = getActiveFilterConfig()
        val filtered = PureMusicFilter.filterSongItems(items, config)
        return if (filtered.isNotEmpty() || config.enabled) filtered else items
    }
}
