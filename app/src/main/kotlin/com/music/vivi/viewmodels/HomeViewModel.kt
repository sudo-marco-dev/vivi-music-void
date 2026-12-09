/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.viewmodels

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import kotlinx.coroutines.flow.combine
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.ExplorePage
import com.music.innertube.pages.HomePage
import com.music.innertube.utils.completed
import com.music.vivi.constants.HideExplicitKey
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.constants.HideYoutubeShortsKey
import com.music.vivi.constants.InnerTubeCookieKey
import com.music.vivi.constants.QuickPicks
import com.music.vivi.constants.QuickPicksKey
import com.music.vivi.constants.ShowWrappedCardKey
import com.music.vivi.constants.WrappedSeenKey
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.LocalItem
import com.music.vivi.db.entities.Song
import com.music.vivi.db.entities.SpeedDialItem
import com.music.vivi.extensions.filterVideoSongs
import com.music.vivi.extensions.toEnum
import com.music.vivi.models.SimilarRecommendation
import com.music.vivi.ui.screens.wrapped.WrappedAudioService
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.WrappedManager
import com.music.vivi.utils.SyncUtils
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.get
import com.music.vivi.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import kotlin.random.Random
import com.music.vivi.github.news.network.AnnouncementRepository
import com.music.vivi.models.toMediaMetadata

data class DailyDiscoverItem(
    val seed: Song,
    val recommendation: YTItem,
    val relatedEndpoint: BrowseEndpoint?
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
    val syncUtils: SyncUtils,
    val wrappedManager: WrappedManager,
    private val wrappedAudioService: WrappedAudioService,
    val announcementRepository: AnnouncementRepository,
) : ViewModel() {
    val isRefreshing = MutableStateFlow(false)
    val isLoading = MutableStateFlow(false)
    val isRandomizing = MutableStateFlow(false)
    val announcement = announcementRepository.currentAnnouncement

    private val quickPicksEnum = context.dataStore.data.map {
        it[QuickPicksKey].toEnum(QuickPicks.QUICK_PICKS)
    }.distinctUntilChanged()

    val quickPicks = MutableStateFlow<List<Song>?>(null)
    val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
    val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
    val keepListening = MutableStateFlow<List<LocalItem>?>(null)
    val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
    val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
    val homePage = MutableStateFlow<HomePage?>(null)
    val explorePage = MutableStateFlow<ExplorePage?>(null)
    val communityPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
    val coversAndRemixes = MutableStateFlow<HomePage.Section?>(null)
    val selectedChip = MutableStateFlow<HomePage.Chip?>(null)
    private val previousHomePage = MutableStateFlow<HomePage?>(null)

    val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
    val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

    val speedDialItems: StateFlow<List<YTItem>> =
        combine(
            database.speedDialDao.getAll(),
            keepListening,
            quickPicks
        ) { pinned, keepListening, quick ->
            val pinnedItems = pinned.map { it.toYTItem() }
            val filled = pinnedItems.toMutableList()
            val targetSize = 27

            if (filled.size < targetSize) {
                // Keep Listening (History/Heavy Rotation)
                keepListening?.let { k ->
                    val needed = targetSize - filled.size
                    val available = k.filter { item ->
                        filled.none { p -> p.id == item.id }
                    }.mapNotNull { item ->
                        when (item) {
                            is Song -> SongItem(
                                id = item.id,
                                title = item.title,
                                artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                thumbnail = item.thumbnailUrl ?: "",
                                explicit = false
                            )
                            is Album -> AlbumItem(
                                browseId = item.id,
                                playlistId = item.album.playlistId ?: "",
                                title = item.title,
                                artists = item.artists.map { Artist(name = it.name, id = it.id) },
                                year = item.album.year,
                                thumbnail = item.thumbnailUrl ?: ""
                            )
                            is com.music.vivi.db.entities.Artist -> ArtistItem(
                                id = item.id,
                                title = item.title,
                                thumbnail = item.thumbnailUrl,
                                shuffleEndpoint = null,
                                radioEndpoint = null
                            )
                            else -> null
                        }
                    }
                    filled.addAll(available.take(needed))
                }
            }

            if (filled.size < targetSize) {
                // Quick Picks
                quick?.let { q ->
                    val needed = targetSize - filled.size
                    val available = q.filter { song ->
                        filled.none { p -> p.id == song.id }
                    }.map { song ->
                        SongItem(
                            id = song.id,
                            title = song.title,
                            artists = song.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = song.thumbnailUrl ?: "",
                            explicit = false
                        )
                    }
                    filled.addAll(available.take(needed))
                }
            }

            filled.take(targetSize)
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val pinnedSpeedDialItems: StateFlow<List<SpeedDialItem>> =
        database.speedDialDao.getAll()
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    suspend fun getRandomItem(): YTItem? {
        try {
            isRandomizing.value = true
            // Visual feedback for the animation
            kotlinx.coroutines.delay(1000)

            val userSongs = mutableListOf<YTItem>()
            val otherSources = mutableListOf<YTItem>()

            quickPicks.value?.let { songs ->
                userSongs.addAll(songs.map { song ->
                    SongItem(
                        id = song.id,
                        title = song.title,
                        artists = song.artists.map { Artist(name = it.name, id = it.id) },
                        thumbnail = song.thumbnailUrl ?: "",
                        explicit = false
                    )
                })
            }

            keepListening.value?.let { items ->
                items.forEach { item ->
                    when (item) {
                        is Song -> userSongs.add(SongItem(
                            id = item.id,
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            thumbnail = item.thumbnailUrl ?: "",
                            explicit = false
                        ))
                        is Album -> otherSources.add(AlbumItem(
                            browseId = item.id,
                            playlistId = item.album.playlistId ?: "",
                            title = item.title,
                            artists = item.artists.map { Artist(name = it.name, id = it.id) },
                            year = item.album.year,
                            thumbnail = item.thumbnailUrl ?: ""
                        ))
                        is com.music.vivi.db.entities.Artist -> otherSources.add(ArtistItem(
                            id = item.id,
                            title = item.title,
                            thumbnail = item.thumbnailUrl,
                            shuffleEndpoint = null,
                            radioEndpoint = null
                        ))
                        else -> {}
                    }
                }
            }

            otherSources.addAll(allYtItems.value)

            // Probability: 80% User Songs, 20% Other Sources
            val item = if (userSongs.isNotEmpty() && (otherSources.isEmpty() || Random.nextFloat() < 0.8f)) {
                userSongs.distinctBy { it.id }.shuffled().firstOrNull()
            } else {
                otherSources.distinctBy { it.id }.shuffled().firstOrNull()
            } ?: userSongs.firstOrNull() ?: otherSources.firstOrNull()

            return item
        } finally {
            isRandomizing.value = false
        }
    }

    val accountName = MutableStateFlow("Guest")
    val accountImageUrl = MutableStateFlow<String?>(null)

    val showWrappedCard: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        val showWrappedPref = prefs[ShowWrappedCardKey] ?: false
        val seen = (prefs[WrappedSeenKey] ?: 0) >= WrappedConstants.YEAR
        val isBeforeDate = LocalDate.now().isBefore(
            LocalDate.of(WrappedConstants.YEAR + 1, 2, 1)
        )

        isBeforeDate && (!seen || showWrappedPref)
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    val wrappedSeen: StateFlow<Boolean> = context.dataStore.data.map { prefs ->
        (prefs[WrappedSeenKey] ?: 0) >= WrappedConstants.YEAR
    }.stateIn(viewModelScope, SharingStarted.Lazily, false)

    fun togglePin(item: YTItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val speedDialItem = SpeedDialItem.fromYTItem(item)
            val isPinned = database.speedDialDao.isPinned(speedDialItem.id).first()
            if (isPinned) {
                database.speedDialDao.delete(speedDialItem.id)
            } else {
                database.speedDialDao.insert(speedDialItem)
            }
        }
    }

    fun markWrappedAsSeen() {
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.edit {
                it[WrappedSeenKey] = WrappedConstants.YEAR
            }
        }
    }
    // Track last processed cookie to avoid unnecessary updates
    private var lastProcessedCookie: String? = null
    // Track if we're currently processing account data
    private var isProcessingAccountData = false

    private suspend fun getDailyDiscover() {
        android.util.Log.d("DailyDiscover", "getDailyDiscover started")
        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
        val likedSongs = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
            database.likedSongsByCreateDateAsc().first(),
            config,
        )

        var seeds = likedSongs.shuffled().distinctBy { it.id }.take(5)
        android.util.Log.d("DailyDiscover", "Liked seeds count: ${seeds.size}")

        if (seeds.isEmpty()) {
            // First fallback: Recent listening history
            seeds = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                database.events().first().map { it.song },
                config,
            ).shuffled().distinctBy { it.id }.take(5)
            android.util.Log.d("DailyDiscover", "History seeds count: ${seeds.size}")
        }

        if (seeds.isEmpty()) {
            // Final fallback: Use backend to request generic top songs to seed a discovery mix for new users
            val fallbackSeeds = mutableListOf<Song>()
            android.util.Log.d("DailyDiscover", "Requesting top songs from backend as fallback seeds")
            com.music.innertube.YouTube.searchSummary("top songs").onSuccess { result ->
                val songs = result.summaries.flatMap { it.items }.filterIsInstance<com.music.innertube.models.SongItem>()
                android.util.Log.d("DailyDiscover", "Backend search returned ${songs.size} SongItems")
                com.music.vivi.utils.PureMusicFilter.filterSongItems(songs, config).shuffled().take(5).forEach { song ->
                    fallbackSeeds.add(
                        Song(
                            song = com.music.vivi.db.entities.SongEntity(
                                id = song.id,
                                title = song.title,
                                duration = -1,
                                thumbnailUrl = song.thumbnail
                            ),
                            artists = song.artists.map { com.music.vivi.db.entities.ArtistEntity(id = it.id ?: "", name = it.name) }
                        )
                    )
                }
            }.onFailure {
                android.util.Log.e("DailyDiscover", "Backend search failed", it)
            }
            seeds = fallbackSeeds
            android.util.Log.d("DailyDiscover", "Final fallback seeds count: ${seeds.size}")
        }

        if (seeds.isEmpty()) {
            android.util.Log.e("DailyDiscover", "All seed sources empty, aborting")
            return // Last resort fail safe
        }

        // Use a synchronized list to collect results safely from concurrent coroutines
        val items = java.util.Collections.synchronizedList(mutableListOf<DailyDiscoverItem>())

        kotlinx.coroutines.coroutineScope {
            seeds.map { seed ->
                launch(Dispatchers.IO) {
                    val nextResult = com.music.innertube.YouTube.next(com.music.innertube.models.WatchEndpoint(videoId = seed.id)).getOrNull()
                    if (nextResult != null && nextResult.items.isNotEmpty()) {
                        val recommendations = com.music.vivi.utils.PureMusicFilter
                            .filterSongItems(nextResult.items, config)
                            .shuffled()

                        // Simple check to avoid immediate duplicate of seed
                        val recommendation = recommendations.firstOrNull { rec ->
                            rec.id != seed.id
                        }

                        if (recommendation != null) {
                            items.add(
                                DailyDiscoverItem(
                                    seed = seed,
                                    recommendation = recommendation,
                                    relatedEndpoint = nextResult.relatedEndpoint
                                )
                            )
                        }
                    } else {
                        android.util.Log.d("DailyDiscover", "No next endpoint or items for seed ${seed.id}")
                    }
                }
            }.forEach { it.join() }
        }

        val finalizedItems = items.toList().distinctBy { it.recommendation.id }.shuffled()
        android.util.Log.d("DailyDiscover", "Finalized dailyDiscover items size: ${finalizedItems.size}")
        dailyDiscover.value = finalizedItems
    }

    /**
     * Phase 1 quick picks: purely local DB, zero network calls.
     * Publishes immediately so the UI always has something to show on launch.
     */
    private suspend fun getQuickPicksLocal() {
        val t0 = System.currentTimeMillis()
        android.util.Log.d("QP_TIMING", "[Phase1] getQuickPicksLocal() START")

        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
        android.util.Log.d("QP_TIMING", "[Phase1] prefs read in ${System.currentTimeMillis() - t0}ms")

        when (quickPicksEnum.first()) {
            QuickPicks.QUICK_PICKS -> {
                val tRelated = System.currentTimeMillis()
                val relatedSongs = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                    database.quickPicks().first(),
                    config,
                )
                android.util.Log.d("QP_TIMING", "[Phase1] quickPicks DB query: ${System.currentTimeMillis() - tRelated}ms | count=${relatedSongs.size}")

                val tForgotten = System.currentTimeMillis()
                val forgotten = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                    database.forgottenFavorites().first(),
                    config,
                ).take(8)
                android.util.Log.d("QP_TIMING", "[Phase1] forgottenFavorites DB query: ${System.currentTimeMillis() - tForgotten}ms | count=${forgotten.size}")

                // Only local sources — no network calls here
                var combined = (relatedSongs + forgotten)
                    .distinctBy { it.id }
                    .shuffled()
                    .take(20)

                // Fallback Tier 1: liked songs
                if (combined.isEmpty()) {
                    val likedSongs = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                        database.likedSongsByCreateDateAsc().first(),
                        config,
                    ).shuffled().take(20)
                    combined = likedSongs
                }

                // Fallback Tier 2: most-played songs
                if (combined.isEmpty()) {
                    val fromTimeStamp = System.currentTimeMillis() - 86400000L * 365 // past year
                    val mostPlayed = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                        database.mostPlayedSongs(fromTimeStamp, limit = 30).first(),
                        config,
                    ).shuffled().take(20)
                    combined = mostPlayed
                }

                // Fallback Tier 3: any song in library
                if (combined.isEmpty()) {
                    val librarySongs = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                        database.songsByCreateDateAsc().first(),
                        config,
                    ).shuffled().take(20)
                    combined = librarySongs
                }

                quickPicks.value = combined.ifEmpty { relatedSongs.shuffled().take(20) }
                android.util.Log.d("QP_TIMING", "[Phase1] quickPicks.value SET with ${quickPicks.value?.size} items — total elapsed ${System.currentTimeMillis() - t0}ms")
            }
            QuickPicks.LAST_LISTEN -> {
                val song = database.events().first().firstOrNull()?.song
                if (song != null && database.hasRelatedSongs(song.id)) {
                    quickPicks.value = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
                        database.getRelatedSongs(song.id).first(),
                        config,
                    ).shuffled().take(20)
                }
            }
        }
        android.util.Log.d("QP_TIMING", "[Phase1] getQuickPicksLocal() END — total ${System.currentTimeMillis() - t0}ms")
    }

    /**
     * Phase 2 quick picks enrichment: fetches YouTube-similar songs and merges
     * them into the already-displayed local quick picks list, silently in background.
     */
    private suspend fun enrichQuickPicksFromNetwork() {
        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
        if (quickPicksEnum.first() != QuickPicks.QUICK_PICKS) return

        val recentSong = database.events().first().firstOrNull()?.song ?: return
        val ytSimilarSongs = mutableListOf<Song>()
        val endpoint = YouTube.next(WatchEndpoint(videoId = recentSong.id)).getOrNull()?.relatedEndpoint ?: return

        YouTube.related(endpoint).onSuccess { page ->
            com.music.vivi.utils.PureMusicFilter.filterSongItems(page.songs, config).take(10).forEach { ytSong ->
                val localSong = database.song(ytSong.id).first() ?: run {
                    database.insert(ytSong.toMediaMetadata())
                    database.song(ytSong.id).first()
                }
                if (localSong != null && com.music.vivi.utils.PureMusicFilter.isSongAllowed(localSong, config)) {
                    ytSimilarSongs.add(localSong)
                }
            }
        }

        if (ytSimilarSongs.isNotEmpty()) {
            val existing = quickPicks.value.orEmpty()
            quickPicks.value = (existing + ytSimilarSongs)
                .distinctBy { it.id }
                .shuffled()
                .take(20)
        }
    }

    private suspend fun getCommunityPlaylists() {
        val fromTimeStamp = System.currentTimeMillis() - 86400000L * 7 * 4
        var artistSeeds = database.mostPlayedArtists(fromTimeStamp, limit = 10).first()
            .filter { it.artist.isYouTubeArtist }
            .map { it.artist.name }
        if (artistSeeds.isEmpty()) {
            artistSeeds = database.artistsByCreateDateAsc().first().take(5).map { it.artist.name }
        }

        var songSeeds = database.mostPlayedSongs(fromTimeStamp, limit = 5).first()
        if (songSeeds.isEmpty()) {
            songSeeds = database.likedSongsByCreateDateAsc().first().take(5)
        }

        val candidatePlaylists = java.util.Collections.synchronizedList(mutableListOf<PlaylistItem>())

        val queries = mutableListOf<String>()
        if (artistSeeds.isNotEmpty()) {
            queries.addAll(artistSeeds.shuffled().take(3).map { "$it playlist" })
        }
        if (songSeeds.isNotEmpty()) {
            queries.addAll(songSeeds.shuffled().take(2).map { it.title })
        }

        kotlinx.coroutines.coroutineScope {
            queries.map { query ->
                launch(Dispatchers.IO) {
                    YouTube.search(query, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST).onSuccess { result ->
                        result.items.filterIsInstance<PlaylistItem>().forEach { playlist ->
                            if (playlist.author?.name != "YouTube Music" &&
                                playlist.author?.name != "YouTube" &&
                                playlist.author?.name != "Playlist" &&
                                !playlist.id.startsWith("RD") &&
                                !playlist.id.startsWith("OLAK")
                            ) {
                                candidatePlaylists.add(playlist)
                            }
                        }
                    }
                }
            }

            songSeeds.shuffled().take(2).map { seed ->
                launch(Dispatchers.IO) {
                    val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
                    if (endpoint != null) {
                        YouTube.related(endpoint).onSuccess { page ->
                            page.playlists.forEach { playlist ->
                                if (playlist.author?.name != "YouTube Music" &&
                                    playlist.author?.name != "YouTube" &&
                                    playlist.author?.name != "Playlist" &&
                                    !playlist.id.startsWith("RD") &&
                                    !playlist.id.startsWith("OLAK")
                                ) {
                                    candidatePlaylists.add(playlist)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (candidatePlaylists.size < 20) {
            val fallbackQueries = listOf("top playlist", "hits playlist", "best music playlist", "chill playlist").shuffled()
            for (fallbackQuery in fallbackQueries) {
                if (candidatePlaylists.size >= 25) break
                YouTube.search(fallbackQuery, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST).onSuccess { result ->
                    result.items.filterIsInstance<PlaylistItem>().forEach { playlist ->
                        if (playlist.author?.name != "YouTube Music" &&
                            playlist.author?.name != "YouTube" &&
                            playlist.author?.name != "Playlist" &&
                            !playlist.id.startsWith("RD") &&
                            !playlist.id.startsWith("OLAK")
                        ) {
                            candidatePlaylists.add(playlist)
                        }
                    }
                }
            }
        }

        if (candidatePlaylists.isEmpty()) {
            YouTube.searchSummary("top playlists").getOrNull()?.let { result ->
                candidatePlaylists.addAll(
                    result.summaries.flatMap { it.items }.filterIsInstance<PlaylistItem>()
                        .filter { it.author?.name != "YouTube Music" && it.author?.name != "YouTube" && it.author?.name != "Playlist" && !it.id.startsWith("RD") && !it.id.startsWith("OLAK") }
                )
            }
        }

        communityPlaylists.value = candidatePlaylists.distinctBy { it.id }.shuffled().take(25)
    }

    /**
     * Phase 1: Reads all local DB data and immediately drops the loading indicator.
     * Guarantees the UI shows real content before any network call is made.
     */
    private suspend fun loadLocalDataPhase() {
        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)

        // DB-only — no network, publishes quickPicks instantly
        getQuickPicksLocal()

        forgottenFavorites.value = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
            database.forgottenFavorites().first(),
            config,
        ).shuffled().take(20)

        val fromTimeStamp = System.currentTimeMillis() - 86400000L * 7 * 2
        val keepListeningSongs = com.music.vivi.utils.PureMusicFilter.filterLocalSongs(
            database.mostPlayedSongs(fromTimeStamp, limit = 20, offset = 5).first(),
            config,
        ).shuffled().take(10)
        val keepListeningAlbums = database.mostPlayedAlbums(fromTimeStamp, limit = 8, offset = 2).first()
            .filter {
                it.album.thumbnailUrl != null &&
                    com.music.vivi.utils.PureMusicFilter.isLocalItemAllowed(it, config)
            }.shuffled().take(5)
        val keepListeningArtists = database.mostPlayedArtists(fromTimeStamp).first()
            .filter {
                it.artist.isYouTubeArtist && it.artist.thumbnailUrl != null &&
                    com.music.vivi.utils.PureMusicFilter.isLocalItemAllowed(it, config)
            }.shuffled().take(5)
        keepListening.value = (keepListeningSongs + keepListeningAlbums + keepListeningArtists).shuffled()

        allLocalItems.value = (quickPicks.value.orEmpty() + forgottenFavorites.value.orEmpty() + keepListening.value.orEmpty())
            .filter { it is Song || it is Album }
    }

    /**
     * Fetches all three recommendation sources (artists, songs, albums) concurrently
     * using async/awaitAll.
     */
    private suspend fun loadSimilarRecommendations() {
        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
        val fromTimeStamp = System.currentTimeMillis() - 86400000L * 7 * 2

        coroutineScope {
            val artistDeferreds = database.mostPlayedArtists(fromTimeStamp, limit = 15).first()
                .filter { it.artist.isYouTubeArtist && com.music.vivi.utils.PureMusicFilter.isLocalItemAllowed(it, config) }
                .shuffled().take(4)
                .map { artist ->
                    async(Dispatchers.IO) {
                        val items = mutableListOf<YTItem>()
                        YouTube.artist(artist.id).onSuccess { page ->
                            page.sections.takeLast(3).forEach { section -> items += section.items }
                        }
                        SimilarRecommendation(
                            title = artist,
                            items = com.music.vivi.utils.PureMusicFilter.filterYTItems(items.distinctBy { item -> item.id }, config)
                                .shuffled()
                                .take(12)
                                .ifEmpty { return@async null }
                        )
                    }
                }

            val songDeferreds = database.mostPlayedSongs(fromTimeStamp, limit = 15).first()
                .filter { it.album != null && com.music.vivi.utils.PureMusicFilter.isSongAllowed(it, config) }
                .shuffled().take(3)
                .map { song ->
                    async(Dispatchers.IO) {
                        val endpoint = YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint
                            ?: return@async null
                        val page = YouTube.related(endpoint).getOrNull() ?: return@async null
                        SimilarRecommendation(
                            title = song,
                            items = com.music.vivi.utils.PureMusicFilter.filterYTItems(
                                (page.songs.shuffled().take(10) +
                                    page.albums.shuffled().take(5) +
                                    page.artists.shuffled().take(3) +
                                    page.playlists.shuffled().take(3))
                                    .distinctBy { it.id },
                                config,
                            ).shuffled().ifEmpty { return@async null }
                        )
                    }
                }

            val albumDeferreds = database.mostPlayedAlbums(fromTimeStamp, limit = 10).first()
                .filter { it.album.thumbnailUrl != null && com.music.vivi.utils.PureMusicFilter.isLocalItemAllowed(it, config) }
                .shuffled().take(2)
                .map { album ->
                    async(Dispatchers.IO) {
                        val items = mutableListOf<YTItem>()
                        YouTube.album(album.id).onSuccess { page ->
                            page.otherVersions.let { items += it }
                        }
                        album.artists.firstOrNull()?.id?.let { artistId ->
                            YouTube.artist(artistId).onSuccess { page ->
                                page.sections.lastOrNull()?.items?.let { items += it }
                            }
                        }
                        SimilarRecommendation(
                            title = album,
                            items = com.music.vivi.utils.PureMusicFilter.filterYTItems(items.distinctBy { it.id }, config)
                                .shuffled()
                                .take(10)
                                .ifEmpty { return@async null }
                        )
                    }
                }

            val results = (artistDeferreds + songDeferreds + albumDeferreds).awaitAll()
            similarRecommendations.value = results.filterNotNull().shuffled()
        }
    }

    /**
     * Phase 2: Fires all network sections concurrently.
     */
    private suspend fun loadNetworkDataPhase() {
        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)

        coroutineScope {
            launch(Dispatchers.IO) { enrichQuickPicksFromNetwork() }
            launch(Dispatchers.IO) { getDailyDiscover() }
            launch(Dispatchers.IO) { getCommunityPlaylists() }
            launch(Dispatchers.IO) { loadSimilarRecommendations() }
            launch(Dispatchers.IO) {
                YouTube.home().onSuccess { initialPage ->
                    val initialCnrSection = initialPage.sections.find { it.title.contains("cover", true) && it.title.contains("remix", true) }
                    if (initialCnrSection != null && !config.blockCovers) {
                        val filteredItems = com.music.vivi.utils.PureMusicFilter.filterYTItems(initialCnrSection.items, config)
                        if (filteredItems.isNotEmpty()) {
                            coversAndRemixes.value = initialCnrSection.copy(items = filteredItems)
                        }
                    } else if (!config.blockCovers) {
                        launch(Dispatchers.IO) { loadFallbackCoversAndRemixes() }
                    } else {
                        coversAndRemixes.value = null
                    }

                    val filteredHome = com.music.vivi.utils.PureMusicFilter.filterHomePage(initialPage, config)
                    homePage.value = filteredHome.copy(
                        sections = filteredHome.sections.filterNot { it.title.equals(initialCnrSection?.title, ignoreCase = true) }
                    )

                    launch(Dispatchers.IO) {
                        var currentContinuation = initialPage.continuation
                        var fetchCount = 0

                        while (currentContinuation != null && fetchCount < 2) {
                            val nextSectionsResponse = YouTube.home(currentContinuation).getOrNull() ?: break

                            val nextCnrSection = nextSectionsResponse.sections.find { it.title.contains("cover", true) && it.title.contains("remix", true) }
                            if (nextCnrSection != null && coversAndRemixes.value == null && !config.blockCovers) {
                                val filteredItems = com.music.vivi.utils.PureMusicFilter.filterYTItems(nextCnrSection.items, config)
                                if (filteredItems.isNotEmpty()) coversAndRemixes.value = nextCnrSection.copy(items = filteredItems)
                            }

                            val filteredNext = com.music.vivi.utils.PureMusicFilter.filterHomePage(nextSectionsResponse, config)
                            homePage.value = filteredNext.copy(
                                chips = homePage.value?.chips,
                                sections = (homePage.value?.sections.orEmpty() + filteredNext.sections)
                                    .filterNot { it.title.equals(nextCnrSection?.title, ignoreCase = true) }
                            )

                            currentContinuation = nextSectionsResponse.continuation
                            fetchCount++
                        }
                    }
                }.onFailure { reportException(it) }
            }
            launch(Dispatchers.IO) {
                YouTube.explore().onSuccess { page ->
                    explorePage.value = page.copy(
                        newReleaseAlbums = com.music.vivi.utils.PureMusicFilter.filterYTItems(page.newReleaseAlbums, config).filterIsInstance<com.music.innertube.models.AlbumItem>()
                    )
                }.onFailure { reportException(it) }
            }
            if (YouTube.cookie != null) {
                launch(Dispatchers.IO) { loadAccountPlaylists() }
            }
        }

        allYtItems.value = similarRecommendations.value?.flatMap { it.items }.orEmpty() +
                homePage.value?.sections?.flatMap { it.items }.orEmpty()
    }

    private suspend fun load() {
        isLoading.value = true
        loadLocalDataPhase()
        isLoading.value = false
        loadNetworkDataPhase()
    }

    private val _isLoadingMore = MutableStateFlow(false)
    private suspend fun loadFallbackCoversAndRemixes() {
        val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
        if (config.blockCovers) {
            coversAndRemixes.value = null
            return
        }
        YouTube.searchSummary("music covers and remixes").onSuccess { result ->
            val songs = result.summaries.find { it.title == "Songs" }?.items?.filterIsInstance<SongItem>().orEmpty()
            val combined = com.music.vivi.utils.PureMusicFilter.filterSongItems(songs, config)
                .filter { !it.musicVideoType.toString().contains("PODCAST", ignoreCase = true) }
                .distinctBy { it.id }
                .shuffled()

            if (combined.isNotEmpty()) {
                coversAndRemixes.value = HomePage.Section(
                    title = "Covers and remixes",
                    label = null,
                    thumbnail = null,
                    endpoint = null,
                    items = combined.take(20)
                )
            }
        }.onFailure { reportException(it) }
    }

    fun loadMoreYouTubeItems(continuation: String?) {
        if (continuation == null || _isLoadingMore.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isLoadingMore.value = true
            val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
            val nextSections = YouTube.home(continuation).getOrNull() ?: run {
                _isLoadingMore.value = false
                return@launch
            }

            val cnrSection = nextSections.sections.find { it.title.contains("cover", true) && it.title.contains("remix", true) }
            if (cnrSection != null && coversAndRemixes.value == null && !config.blockCovers) {
                val filteredItems = com.music.vivi.utils.PureMusicFilter.filterYTItems(cnrSection.items, config)
                if (filteredItems.isNotEmpty()) {
                    coversAndRemixes.value = cnrSection.copy(items = filteredItems)
                }
            }

            val filteredNext = com.music.vivi.utils.PureMusicFilter.filterHomePage(nextSections, config)
            homePage.value = filteredNext.copy(
                chips = homePage.value?.chips,
                sections = (homePage.value?.sections.orEmpty() + filteredNext.sections)
                    .filterNot { it.title.equals(cnrSection?.title, ignoreCase = true) }
            )
            _isLoadingMore.value = false
        }
    }

    fun toggleChip(chip: HomePage.Chip?) {
        if (chip == null || chip == selectedChip.value && previousHomePage.value != null) {
            homePage.value = previousHomePage.value
            previousHomePage.value = null
            selectedChip.value = null
            return
        }

        if (selectedChip.value == null) {
            previousHomePage.value = homePage.value
        }

        viewModelScope.launch(Dispatchers.IO) {
            val config = com.music.vivi.utils.PureMusicFilter.getConfig(context)
            val nextSections = YouTube.home(params = chip.endpoint?.params).getOrNull() ?: return@launch
            val filtered = com.music.vivi.utils.PureMusicFilter.filterHomePage(nextSections, config)

            homePage.value = filtered.copy(
                chips = homePage.value?.chips,
            )
            selectedChip.value = chip
        }
    }

    private suspend fun loadAccountPlaylists() {
        val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
        YouTube.library("FEmusic_liked_playlists").completed().onSuccess {
            accountPlaylists.value = it.items.filterIsInstance<PlaylistItem>()
                .filterNot { it.id == "SE" }
                .filterYoutubeShorts(hideYoutubeShorts)
        }.onFailure {
            reportException(it)
        }
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                isRefreshing.value = true
                load()
            } finally {
                isRefreshing.value = false
            }
        }
        // Run sync when user manually refreshes
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }
        viewModelScope.launch(Dispatchers.IO) {
            announcementRepository.refreshAnnouncement(context, force = true)
        }
    }

    fun dismissAnnouncement(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            announcementRepository.dismissAnnouncement(context, id)
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            announcementRepository.refreshAnnouncement(context)
        }

        viewModelScope.launch(Dispatchers.IO) {
            android.util.Log.d("QP_TIMING", "init: ViewModel created — waiting for cookie")
            val cookie = context.dataStore.data.map { it[InnerTubeCookieKey] }.firstOrNull()
            if (!cookie.isNullOrEmpty()) {
                YouTube.cookie = cookie
            }
            val tInit = System.currentTimeMillis()
            load()
            android.util.Log.d("QP_TIMING", "init: load() fully completed in ${System.currentTimeMillis() - tInit}ms")
        }

        // Dynamically update Quick Picks whenever a new listening event is recorded
        viewModelScope.launch(Dispatchers.IO) {
            database.events()
                .drop(1)
                .mapNotNull { it.firstOrNull()?.event?.id }
                .distinctUntilChanged()
                .collect {
                    loadLocalDataPhase()
                    enrichQuickPicksFromNetwork()
                }
        }

        // Dynamically update Quick Picks if the user switches Quick Picks preference
        viewModelScope.launch(Dispatchers.IO) {
            quickPicksEnum
                .drop(1)
                .collect {
                    loadLocalDataPhase()
                    enrichQuickPicksFromNetwork()
                }
        }

        // Run sync in separate coroutine with cooldown to avoid blocking UI
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }

        // Prepare wrapped data in background
        viewModelScope.launch(Dispatchers.IO) {
            showWrappedCard.collect { shouldShow ->
                if (shouldShow && !wrappedManager.state.value.isDataReady) {
                    try {
                        wrappedManager.prepare()
                        val state = wrappedManager.state.first { it.isDataReady }
                        val trackMap = state.trackMap
                        if (trackMap.isNotEmpty()) {
                            val firstTrackId = trackMap.entries.first().value
                            wrappedAudioService.prepareTrack(firstTrackId)
                        }
                    } catch (e: Exception) {
                        reportException(e)
                    }
                }
            }
        }

        // Listen for cookie changes and reload account data
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[InnerTubeCookieKey] }
                .collect { cookie ->
                    // Avoid processing if already processing
                    if (isProcessingAccountData) return@collect

                    // Always process cookie changes, even if same value (for logout/login scenarios)
                    lastProcessedCookie = cookie
                    isProcessingAccountData = true

                    try {
                        if (cookie != null && cookie.isNotEmpty()) {

                            // Update YouTube.cookie manually to ensure it's set
                            YouTube.cookie = cookie

                            // Fetch new account data
                            YouTube.accountInfo().onSuccess { info ->
                                accountName.value = info.name
                                accountImageUrl.value = info.thumbnailUrl
                            }.onFailure {
                                reportException(it)
                            }
                        } else {
                            accountName.value = "Guest"
                            accountImageUrl.value = null
                            accountPlaylists.value = null
                        }
                    } finally {
                        isProcessingAccountData = false
                    }
                }
        }

        // Reactively refresh Home feeds when PureMusicConfig / blocked artists change
        viewModelScope.launch(Dispatchers.IO) {
            com.music.vivi.utils.PureMusicFilter.observeConfig(context)
                .drop(1)
                .collect {
                    load()
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wrappedAudioService.release()
    }
}
