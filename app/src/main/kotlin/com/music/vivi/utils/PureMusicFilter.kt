/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.utils

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_UGC
import com.music.innertube.models.YTItem
import com.music.innertube.pages.ChartsPage
import com.music.innertube.pages.HomePage
import com.music.innertube.pages.SearchSummary
import com.music.innertube.pages.SearchSummaryPage
import com.music.vivi.constants.BlockedArtistIdsKey
import com.music.vivi.constants.BlockedArtistNamesKey
import com.music.vivi.constants.HideExplicitKey
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.constants.HideYoutubeShortsKey
import com.music.vivi.constants.PureMusicAllowOfficialRemixesLiveKey
import com.music.vivi.constants.PureMusicBlockCoversKey
import com.music.vivi.constants.PureMusicBlockSpeedEditsKey
import com.music.vivi.constants.PureMusicMaxTrackMinutesKey
import com.music.vivi.constants.PureMusicModeKey
import com.music.vivi.db.entities.LocalItem
import com.music.vivi.db.entities.PlaylistSong
import com.music.vivi.db.entities.Song
import com.music.vivi.models.MediaMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class PureMusicConfig(
    val enabled: Boolean = true,
    val hideExplicit: Boolean = false,
    val hideVideoSongs: Boolean = false,
    val hideYoutubeShorts: Boolean = false,
    val blockSpeedEdits: Boolean = true,
    val blockCovers: Boolean = true,
    val allowOfficialRemixesLive: Boolean = true,
    val maxTrackMinutes: Int = 12,
    val blockedArtistIds: Set<String> = emptySet(),
    val blockedArtistNamesNormalized: Set<String> = emptySet(),
) {
    companion object {
        fun fromPreferences(prefs: Preferences): PureMusicConfig = PureMusicConfig(
            enabled = prefs[PureMusicModeKey] ?: true,
            hideExplicit = prefs[HideExplicitKey] ?: false,
            hideVideoSongs = prefs[HideVideoSongsKey] ?: false,
            hideYoutubeShorts = prefs[HideYoutubeShortsKey] ?: false,
            blockSpeedEdits = prefs[PureMusicBlockSpeedEditsKey] ?: true,
            blockCovers = prefs[PureMusicBlockCoversKey] ?: true,
            allowOfficialRemixesLive = prefs[PureMusicAllowOfficialRemixesLiveKey] ?: true,
            maxTrackMinutes = (prefs[PureMusicMaxTrackMinutesKey] ?: 12).coerceIn(4, 60),
            blockedArtistIds = prefs[BlockedArtistIdsKey].orEmpty(),
            blockedArtistNamesNormalized = prefs[BlockedArtistNamesKey]
                .orEmpty()
                .mapNotNull { it.trim().lowercase().takeIf(String::isNotBlank) }
                .toSet(),
        )
    }
}

object PureMusicFilter {
    private val compilationKeywords = listOf(
        "compilation",
        "full album",
        "nonstop",
        "non-stop",
        "mega mix",
        "megamix",
        "30 min",
        "30min",
        "45 min",
        "60 min",
        "1 hour",
        "1hour",
        "2 hour",
        "2hour",
        "3 hour",
        "10 hour",
        "best songs of",
        "greatest hits mix",
        "medley",
        "hour loop",
        "playlist mix",
        "dj mix",
        "songs that make",
        "music mix 20",
        "music compilation",
    )

    private val lyricKeywords = listOf(
        "lyric video",
        "lyrics video",
        "official lyrics",
        "with lyrics",
        "(lyrics",
        "[lyrics",
        "(lyric",
        "[lyric",
        "(letra",
        "[letra",
        "audio + lyrics",
        "color coded",
        "han/rom/eng",
        "sub español",
        "traducida",
        "| lyrics",
        "- lyrics",
    )

    private val aiAndCoverKeywords = listOf(
        "ai cover",
        "(ai cover",
        "[ai cover",
        "sung by ai",
        "ai voice",
        "ai version",
        "ai generated",
        "rvc cover",
        "cover by",
        "(cover)",
        "[cover]",
        "piano cover",
        "guitar cover",
        "acoustic cover",
        "violin cover",
        "drum cover",
        "ukulele cover",
        "vocal cover",
        "instrumental cover",
        "8-bit cover",
        "tribute to",
        "made famous by",
        "in the style of",
        "karaoke",
    )

    private val speedEditKeywords = listOf(
        "slowed",
        "sped up",
        "speed up",
        "reverb",
        "nightcore",
        "daycore",
        "8d audio",
        "(8d",
        "[8d",
        "bass boosted",
        "bass boost",
        "anti-nightcore",
        "432hz",
        "852hz",
    )

    private val remixOrLiveKeywords = listOf(
        "remix",
        "(live",
        "- live",
        "[live",
        "live at ",
        "live from ",
        "unplugged",
        "acoustic version",
        "sped up",
    )

    private val uploaderBlockHints = listOf(
        "lyrics",
        "lyric",
        "nightcore",
        "slowed",
        "ai cover",
        "karaoke",
        "tribute band",
        "lofi mix",
        "24/7",
    )

    fun observeConfig(context: Context): Flow<PureMusicConfig> =
        context.dataStore.data
            .map { PureMusicConfig.fromPreferences(it) }
            .distinctUntilChanged()

    suspend fun getConfig(context: Context): PureMusicConfig =
        PureMusicConfig.fromPreferences(context.dataStore.data.first())

    suspend fun blockArtist(
        context: Context,
        artistId: String?,
        artistName: String,
    ) {
        val cleanName = artistName.trim()
        val cleanId = artistId?.trim()?.takeIf { it.isNotBlank() }
        if (cleanId == null && cleanName.isBlank()) return
        context.dataStore.edit { prefs ->
            if (cleanId != null) {
                prefs[BlockedArtistIdsKey] = prefs[BlockedArtistIdsKey].orEmpty() + cleanId
            }
            if (cleanName.isNotBlank()) {
                prefs[BlockedArtistNamesKey] = prefs[BlockedArtistNamesKey].orEmpty() + cleanName
            }
        }
    }

    suspend fun unblockArtist(
        context: Context,
        identifier: String,
        isId: Boolean,
    ) {
        context.dataStore.edit { prefs ->
            if (isId) {
                prefs[BlockedArtistIdsKey] = prefs[BlockedArtistIdsKey].orEmpty() - identifier
            } else {
                val targetLower = identifier.trim().lowercase()
                prefs[BlockedArtistNamesKey] = prefs[BlockedArtistNamesKey]
                    .orEmpty()
                    .filterNot { it.trim().lowercase() == targetLower }
                    .toSet()
            }
        }
    }

    suspend fun unblockArtistName(context: Context, name: String) {
        val targetLower = name.trim().lowercase()
        context.dataStore.edit { prefs ->
            prefs[BlockedArtistNamesKey] = prefs[BlockedArtistNamesKey]
                .orEmpty()
                .filterNot { it.trim().lowercase() == targetLower }
                .toSet()
        }
    }

    fun isArtistBlocked(
        artistIds: Iterable<String?>,
        artistNames: Iterable<String>,
        config: PureMusicConfig,
    ): Boolean {
        if (config.blockedArtistIds.isNotEmpty() && artistIds.any { !it.isNullOrBlank() && it in config.blockedArtistIds }) {
            return true
        }
        if (config.blockedArtistNamesNormalized.isNotEmpty() &&
            artistNames.any { name ->
                val norm = name.trim().lowercase()
                norm.isNotBlank() && norm in config.blockedArtistNamesNormalized
            }
        ) {
            return true
        }
        return false
    }

    fun isSongAllowed(song: SongItem, config: PureMusicConfig): Boolean {
        if (config.hideExplicit && song.explicit) return false
        if (config.hideVideoSongs && song.isVideoSong) return false
        if (isArtistBlocked(song.artists.map { it.id }, song.artists.map { it.name }, config)) {
            return false
        }
        if (!config.enabled) return true

        if (song.musicVideoType == MUSIC_VIDEO_TYPE_UGC) return false
        if (song.musicVideoType == MUSIC_VIDEO_TYPE_OMV) return false

        val hasRealAlbum = song.album != null && song.album!!.id.isNotBlank()
        val hasStudioAtv = song.musicVideoType == MUSIC_VIDEO_TYPE_ATV

        return isTitleAndMetaMusicPure(
            title = song.title,
            artistNames = song.artists.map { it.name },
            durationSeconds = song.duration,
            hasAlbumOrStudioTag = hasRealAlbum || hasStudioAtv,
            config = config,
        )
    }

    fun isSongAllowed(song: Song, config: PureMusicConfig): Boolean {
        if (config.hideExplicit && song.song.explicit) return false
        if ((config.enabled || config.hideVideoSongs) && song.song.isVideo) return false
        if (isArtistBlocked(song.artists.map { it.id }, song.artists.map { it.name }, config)) {
            return false
        }
        if (!config.enabled) return true

        val durationOpt = song.song.duration.takeIf { it > 0 }
        val hasAlbum = !song.song.albumId.isNullOrBlank() || !song.song.albumName.isNullOrBlank()
        return isTitleAndMetaMusicPure(
            title = song.song.title,
            artistNames = song.artists.map { it.name },
            durationSeconds = durationOpt,
            hasAlbumOrStudioTag = hasAlbum,
            config = config,
        )
    }

    fun isMediaMetadataAllowed(meta: MediaMetadata, config: PureMusicConfig): Boolean {
        if (config.hideExplicit && meta.explicit) return false
        if (config.hideVideoSongs && meta.isVideoSong) return false
        if (isArtistBlocked(meta.artists.map { it.id }, meta.artists.map { it.name }, config)) {
            return false
        }
        if (!config.enabled) return true

        if (meta.musicVideoType == MUSIC_VIDEO_TYPE_UGC || meta.musicVideoType == MUSIC_VIDEO_TYPE_OMV) {
            return false
        }
        val durationOpt = meta.duration.takeIf { it > 0 }
        val hasAlbumOrStudio = meta.album != null || meta.musicVideoType == MUSIC_VIDEO_TYPE_ATV
        return isTitleAndMetaMusicPure(
            title = meta.title,
            artistNames = meta.artists.map { it.name },
            durationSeconds = durationOpt,
            hasAlbumOrStudioTag = hasAlbumOrStudio,
            config = config,
        )
    }

    fun isItemAllowed(item: YTItem, config: PureMusicConfig): Boolean {
        if (config.hideExplicit && item.explicit) return false
        if (config.hideYoutubeShorts && item is PlaylistItem && item.id.startsWith("SS")) return false
        return when (item) {
            is SongItem -> isSongAllowed(item, config)
            is AlbumItem -> {
                if (isArtistBlocked(
                        item.artists.orEmpty().map { it.id },
                        item.artists.orEmpty().map { it.name },
                        config,
                    )
                ) return false
                if (!config.enabled) return true
                val lower = item.title.lowercase()
                !hasAnyKeyword(lower, compilationKeywords.filter { it != "full album" }) &&
                    (!config.blockCovers || !hasAnyKeyword(lower, aiAndCoverKeywords))
            }
            is ArtistItem -> {
                !isArtistBlocked(listOf(item.id, item.channelId), listOf(item.title), config)
            }
            is PlaylistItem -> {
                val author = item.author
                if (author != null && isArtistBlocked(listOf(author.id), listOf(author.name), config)) {
                    return false
                }
                if (config.enabled && item.id.startsWith("SS")) return false
                true
            }
        }
    }

    fun isLocalItemAllowed(item: LocalItem, config: PureMusicConfig): Boolean = when (item) {
        is Song -> isSongAllowed(item, config)
        is com.music.vivi.db.entities.Album -> {
            if (config.hideExplicit && item.album.explicit) return false
            !isArtistBlocked(item.artists.map { it.id }, item.artists.map { it.name }, config)
        }
        is com.music.vivi.db.entities.Artist -> {
            !isArtistBlocked(listOf(item.id, item.artist.channelId), listOf(item.artist.name), config)
        }
        is com.music.vivi.db.entities.Playlist -> true
    }

    fun filterSongItems(items: List<SongItem>, config: PureMusicConfig): List<SongItem> =
        items.filter { isSongAllowed(it, config) }

    fun filterYTItems(items: List<YTItem>, config: PureMusicConfig): List<YTItem> =
        items.filter { isItemAllowed(it, config) }

    fun filterLocalSongs(songs: List<Song>, config: PureMusicConfig): List<Song> =
        songs.filter { isSongAllowed(it, config) }

    fun filterPlaylistSongs(songs: List<PlaylistSong>, config: PureMusicConfig): List<PlaylistSong> =
        songs.filter { isSongAllowed(it.song, config) }

    fun filterLocalItems(items: List<LocalItem>, config: PureMusicConfig): List<LocalItem> =
        items.filter { isLocalItemAllowed(it, config) }

    fun filterHomePage(page: HomePage, config: PureMusicConfig): HomePage {
        val filteredSections = page.sections.mapNotNull { section ->
            if (config.enabled && (section.title.equals("Videos", ignoreCase = true) ||
                    section.title.equals("Music videos", ignoreCase = true) ||
                    section.title.equals("Music videos for you", ignoreCase = true))
            ) {
                return@mapNotNull null
            }
            val clean = filterYTItems(section.items, config)
            if (clean.isEmpty()) null else section.copy(items = clean)
        }
        return page.copy(sections = filteredSections)
    }

    fun filterSearchSummaryPage(page: SearchSummaryPage, config: PureMusicConfig): SearchSummaryPage {
        val filtered = page.summaries.mapNotNull { summary ->
            if (config.enabled && (summary.title.equals("Videos", ignoreCase = true) ||
                    summary.title.equals("Episodes", ignoreCase = true) ||
                    summary.title.equals("Podcasts", ignoreCase = true))
            ) {
                return@mapNotNull null
            }
            val clean = filterYTItems(summary.items, config)
            if (clean.isEmpty()) null else SearchSummary(title = summary.title, items = clean)
        }
        return SearchSummaryPage(filtered)
    }

    fun filterChartsPage(page: ChartsPage, config: PureMusicConfig): ChartsPage {
        val filteredSections = page.sections.mapNotNull { section ->
            if (config.enabled && (section.title.contains("music video", ignoreCase = true) ||
                    section.title.equals("Top music videos", ignoreCase = true))
            ) {
                return@mapNotNull null
            }
            val clean = filterYTItems(section.items, config)
            if (clean.isEmpty()) null else section.copy(items = clean)
        }
        return page.copy(sections = filteredSections)
    }

    private fun isTitleAndMetaMusicPure(
        title: String,
        artistNames: List<String>,
        durationSeconds: Int?,
        hasAlbumOrStudioTag: Boolean,
        config: PureMusicConfig,
    ): Boolean {
        val lowerTitle = title.lowercase()

        // 1. Duration & Compilation check (blocks 30-min/1-hr mixes/compilations)
        val hardMaxSeconds = config.maxTrackMinutes * 60
        if (durationSeconds != null && durationSeconds > hardMaxSeconds) {
            // Even progressive epics rarely exceed 22 minutes; compilation keywords are never exempt
            if (!hasAlbumOrStudioTag || durationSeconds > 22 * 60) {
                return false
            }
        }
        if (hasAnyKeyword(lowerTitle, compilationKeywords)) {
            return false
        }

        // 2. Speed/TikTok edits (slowed + reverb, sped up, nightcore, 8D)
        if (config.blockSpeedEdits && hasAnyKeyword(lowerTitle, speedEditKeywords)) {
            return false
        }

        // 3. Lyric videos, AI covers, karaoke & unofficial covers
        if (config.blockCovers) {
            if (hasAnyKeyword(lowerTitle, lyricKeywords)) return false
            if (hasAnyKeyword(lowerTitle, aiAndCoverKeywords)) return false
            if (artistNames.any { artist ->
                    val a = artist.lowercase()
                    uploaderBlockHints.any { hint -> a.contains(hint) }
                }
            ) {
                return false
            }
        }

        // 4. Optional strict studio mode rejecting Remixes & Live versions
        if (!config.allowOfficialRemixesLive && hasAnyKeyword(lowerTitle, remixOrLiveKeywords)) {
            return false
        }

        return true
    }

    private fun hasAnyKeyword(lowerText: String, keywords: List<String>): Boolean =
        keywords.any { lowerText.contains(it) }
}
