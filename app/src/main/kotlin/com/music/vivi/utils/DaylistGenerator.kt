/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.music.innertube.YouTube
import com.music.innertube.models.Album
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.vivi.constants.DaylistCacheJsonKey
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.Song
import com.music.vivi.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.random.Random

enum class DaylistTimeSlot(
    val displayName: String,
    val lowercaseName: String,
    val startHour: Int,
    val endHourExclusive: Int,
    val nextUpdateHour: Int,
    val gradientHex: List<Long>,
) {
    EARLY_MORNING(
        displayName = "Early Morning",
        lowercaseName = "early morning",
        startHour = 4,
        endHourExclusive = 8,
        nextUpdateHour = 8,
        gradientHex = listOf(0xFF4A2545, 0xFFB85D78, 0xFFF2A679),
    ),
    MORNING(
        displayName = "Morning",
        lowercaseName = "morning",
        startHour = 8,
        endHourExclusive = 12,
        nextUpdateHour = 12,
        gradientHex = listOf(0xFF1D4E89, 0xFF3E8EBF, 0xFFF6C667),
    ),
    AFTERNOON(
        displayName = "Afternoon",
        lowercaseName = "afternoon",
        startHour = 12,
        endHourExclusive = 17,
        nextUpdateHour = 17,
        gradientHex = listOf(0xFF0F4C81, 0xFF2B8CBE, 0xFF56C596),
    ),
    EVENING(
        displayName = "Evening",
        lowercaseName = "evening",
        startHour = 17,
        endHourExclusive = 21,
        nextUpdateHour = 21,
        gradientHex = listOf(0xFF3C1E5E, 0xFFA43B76, 0xFFE87A4B),
    ),
    NIGHT(
        displayName = "Night",
        lowercaseName = "night",
        startHour = 21,
        endHourExclusive = 24,
        nextUpdateHour = 0,
        gradientHex = listOf(0xFF141B41, 0xFF306BAC, 0xFF6F9CEB),
    ),
    LATE_NIGHT(
        displayName = "Late Night",
        lowercaseName = "late night",
        startHour = 0,
        endHourExclusive = 4,
        nextUpdateHour = 4,
        gradientHex = listOf(0xFF120C28, 0xFF2B1E5C, 0xFF6B3FA0),
    );

    fun matchesHour(hour: Int): Boolean = hour in startHour until endHourExclusive

    fun nextUpdateFormatted(): String = String.format(Locale.US, "%02d:00", nextUpdateHour)

    companion object {
        fun forHour(hour: Int): DaylistTimeSlot =
            entries.firstOrNull { it.matchesHour(hour) } ?: LATE_NIGHT
    }
}

@Serializable
data class DaylistArtistRef(
    val id: String? = null,
    val name: String,
)

@Serializable
data class DaylistTrack(
    val id: String,
    val title: String,
    val artists: List<DaylistArtistRef>,
    val albumId: String? = null,
    val albumName: String? = null,
    val durationSec: Int? = null,
    val thumbnailUrl: String,
    val explicit: Boolean = false,
) {
    fun toSongItem(): SongItem = SongItem(
        id = id,
        title = title,
        artists = artists.map { Artist(name = it.name, id = it.id) },
        album = albumId?.let { Album(name = albumName.orEmpty(), id = it) },
        duration = durationSec,
        thumbnail = thumbnailUrl,
        explicit = explicit,
        endpoint = WatchEndpoint(videoId = id),
    )

    fun toMediaMetadata(): MediaMetadata = MediaMetadata(
        id = id,
        title = title,
        artists = artists.map { MediaMetadata.Artist(id = it.id, name = it.name) },
        duration = durationSec ?: -1,
        thumbnailUrl = thumbnailUrl,
        album = albumId?.let { MediaMetadata.Album(id = it, title = albumName.orEmpty()) },
        explicit = explicit,
    )

    companion object {
        fun fromLocalSong(song: Song): DaylistTrack? {
            val thumb = song.song.thumbnailUrl ?: return null
            return DaylistTrack(
                id = song.id,
                title = song.song.title,
                artists = song.artists.map { DaylistArtistRef(id = it.id, name = it.name) },
                albumId = song.song.albumId,
                albumName = song.song.albumName,
                durationSec = song.song.duration.takeIf { it > 0 },
                thumbnailUrl = thumb,
                explicit = song.song.explicit,
            )
        }

        fun fromSongItem(item: SongItem): DaylistTrack = DaylistTrack(
            id = item.id,
            title = item.title,
            artists = item.artists.map { DaylistArtistRef(id = it.id, name = it.name) },
            albumId = item.album?.id,
            albumName = item.album?.name,
            durationSec = item.duration,
            thumbnailUrl = item.thumbnail,
            explicit = item.explicit,
        )
    }
}

@Serializable
data class DaylistSnapshot(
    val slotKey: String,
    val slotName: String,
    val slotDisplayName: String,
    val nextUpdateTime: String,
    val vibeTitle: String,
    val tags: List<String>,
    val gradientHex: List<Long>,
    val tracks: List<DaylistTrack>,
    val generatedAtEpochMs: Long,
)

object DaylistGenerator {
    private val json = Json { ignoreUnknownKeys = true }

    private val slotAdjectives = mapOf(
        DaylistTimeSlot.EARLY_MORNING to listOf("sunrise", "dawn", "quiet coffee", "first light", "dewy"),
        DaylistTimeSlot.MORNING to listOf("sunlit", "morning walk", "bright start", "golden", "fresh air"),
        DaylistTimeSlot.AFTERNOON to listOf("sun-soaked", "midday focus", "cruising", "warm-up", "breezy"),
        DaylistTimeSlot.EVENING to listOf("golden hour", "sunset", "twilight", "after-hours", "velvet"),
        DaylistTimeSlot.NIGHT to listOf("neon", "starlight", "deep focus", "night drive", "after dark"),
        DaylistTimeSlot.LATE_NIGHT to listOf("midnight", "dreamy", "3am thoughts", "low-lit", "hypnotic"),
    )

    private val slotNouns = mapOf(
        DaylistTimeSlot.EARLY_MORNING to listOf("glow", "awakening", "haze", "prelude"),
        DaylistTimeSlot.MORNING to listOf("groove", "momentum", "lift", "spark"),
        DaylistTimeSlot.AFTERNOON to listOf("flow", "cruise", "wave", "energy"),
        DaylistTimeSlot.EVENING to listOf("unwind", "drift", "chill", "pulse"),
        DaylistTimeSlot.NIGHT to listOf("vibes", "session", "escape", "echoes"),
        DaylistTimeSlot.LATE_NIGHT to listOf("drift", "reverie", "float", "static"),
    )

    fun currentSlotAndKey(now: LocalDateTime = LocalDateTime.now()): Pair<DaylistTimeSlot, String> {
        val slot = DaylistTimeSlot.forHour(now.hour)
        val key = "${now.toLocalDate()}:${slot.name}"
        return slot to key
    }

    suspend fun loadOrGenerate(
        context: Context,
        database: MusicDatabase,
        forceRefresh: Boolean = false,
    ): DaylistSnapshot {
        val now = LocalDateTime.now()
        val (slot, slotKey) = currentSlotAndKey(now)
        val config = PureMusicFilter.getConfig(context)

        if (!forceRefresh) {
            val cachedJson = context.dataStore.data.first()[DaylistCacheJsonKey]
            if (!cachedJson.isNullOrBlank()) {
                val cached = runCatching { json.decodeFromString<DaylistSnapshot>(cachedJson) }.getOrNull()
                if (cached != null && cached.slotKey == slotKey && cached.tracks.isNotEmpty()) {
                    // Re-verify against live PureMusicConfig (e.g., blocked artists)
                    val filteredTracks = cached.tracks.filter { track ->
                        PureMusicFilter.isSongAllowed(track.toSongItem(), config)
                    }
                    if (filteredTracks.size >= 15) {
                        return cached.copy(tracks = filteredTracks)
                    }
                }
            }
        }

        val generated = generateSnapshot(database, config, now, slot, slotKey, forceRefresh)
        context.dataStore.edit { prefs ->
            prefs[DaylistCacheJsonKey] = json.encodeToString(generated)
        }
        return generated
    }

    private suspend fun generateSnapshot(
        database: MusicDatabase,
        config: PureMusicConfig,
        now: LocalDateTime,
        slot: DaylistTimeSlot,
        slotKey: String,
        forceRefresh: Boolean,
    ): DaylistSnapshot = coroutineScope {
        val seedBase = if (forceRefresh) System.currentTimeMillis() else slotKey.hashCode().toLong()
        val rng = Random(seedBase)

        val allEvents = runCatching { database.events().first() }.getOrNull().orEmpty()
        val targetDow: DayOfWeek = now.dayOfWeek

        // Tier 1: Events matching exact (DayOfWeek + TimeSlot)
        val exactSlotSongs = allEvents
            .asSequence()
            .filter { ev ->
                ev.event.timestamp.dayOfWeek == targetDow &&
                    DaylistTimeSlot.forHour(ev.event.timestamp.hour) == slot
            }
            .map { it.song }
            .toList()
            .let { PureMusicFilter.filterLocalSongs(it, config) }

        // Tier 2: Events matching TimeSlot on any day of the week
        val anyDaySlotSongs = allEvents
            .asSequence()
            .filter { ev -> DaylistTimeSlot.forHour(ev.event.timestamp.hour) == slot }
            .map { it.song }
            .toList()
            .let { PureMusicFilter.filterLocalSongs(it, config) }

        // Tier 3: General favorites & most played fallback
        val likedSongs = runCatching { database.likedSongsByCreateDateAsc().first() }
            .getOrNull().orEmpty()
            .let { PureMusicFilter.filterLocalSongs(it, config) }
        val mostPlayed = runCatching {
            database.mostPlayedSongs(System.currentTimeMillis() - 86400000L * 90, limit = 60).first()
        }.getOrNull().orEmpty()
            .let { PureMusicFilter.filterLocalSongs(it, config) }

        // Rank & merge familiar tracks (~65% = 32 tracks out of 50)
        val familiarPool = buildList {
            addAll(exactSlotSongs.shuffled(rng))
            addAll(anyDaySlotSongs.shuffled(rng))
            addAll(mostPlayed.shuffled(rng))
            addAll(likedSongs.shuffled(rng))
        }.distinctBy { it.id }

        val familiarTracks = familiarPool
            .mapNotNull { DaylistTrack.fromLocalSong(it) }
            .take(32)

        // Seeds for ~35% (~18 tracks) fresh YouTube Music discovery
        val discoverySeeds = familiarPool.take(4)
        val discoveredItems = mutableListOf<SongItem>()

        if (discoverySeeds.isNotEmpty()) {
            val fetchedLists = discoverySeeds.map { seed ->
                async(Dispatchers.IO) {
                    val found = mutableListOf<SongItem>()
                    val nextRes = YouTube.next(WatchEndpoint(videoId = seed.id, playlistId = "RDAMVM${seed.id}")).getOrNull()
                    if (nextRes != null) {
                        found.addAll(nextRes.items)
                        nextRes.relatedEndpoint?.let { rel ->
                            YouTube.related(rel).getOrNull()?.songs?.let { found.addAll(it) }
                        }
                    }
                    PureMusicFilter.filterSongItems(found, config)
                }
            }.awaitAll()

            fetchedLists.flatten()
                .distinctBy { it.id }
                .let { discoveredItems.addAll(it) }
        }

        // Cold-start fallback if account has very sparse local history
        if (familiarTracks.size + discoveredItems.size < 20) {
            val coldQuery = when (slot) {
                DaylistTimeSlot.EARLY_MORNING -> "morning acoustic indie chill songs"
                DaylistTimeSlot.MORNING -> "feel good morning pop hits"
                DaylistTimeSlot.AFTERNOON -> "afternoon upbeat alternative hits"
                DaylistTimeSlot.EVENING -> "evening r&b chill vibes"
                DaylistTimeSlot.NIGHT -> "night drive synthwave indie"
                DaylistTimeSlot.LATE_NIGHT -> "late night lo-fi mellow songs"
            }
            YouTube.search(coldQuery, YouTube.SearchFilter.FILTER_SONG).onSuccess { res ->
                discoveredItems.addAll(
                    PureMusicFilter.filterSongItems(res.items.filterIsInstance<SongItem>(), config)
                )
            }
        }

        val familiarIds = familiarTracks.map { it.id }.toSet()
        val freshDiscoveryTracks = discoveredItems
            .filter { it.id !in familiarIds }
            .distinctBy { it.id }
            .shuffled(rng)
            .take((50 - familiarTracks.size).coerceAtLeast(18))
            .map { DaylistTrack.fromSongItem(it) }

        // Blend ~65% familiar + ~35% discovery cleanly while avoiding adjacent identical primary artists
        val combined = interleaveAvoidingAdjacentArtist(
            (familiarTracks + freshDiscoveryTracks).distinctBy { it.id },
            rng,
        ).take(50)

        val (vibeTitle, tags) = synthesizeVibeTitleAndTags(
            now = now,
            slot = slot,
            tracks = combined,
            rng = rng,
        )

        DaylistSnapshot(
            slotKey = slotKey,
            slotName = slot.name,
            slotDisplayName = slot.displayName,
            nextUpdateTime = slot.nextUpdateFormatted(),
            vibeTitle = vibeTitle,
            tags = tags,
            gradientHex = slot.gradientHex,
            tracks = combined,
            generatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    private fun interleaveAvoidingAdjacentArtist(
        tracks: List<DaylistTrack>,
        rng: Random,
    ): List<DaylistTrack> {
        val pool = tracks.shuffled(rng).toMutableList()
        val result = mutableListOf<DaylistTrack>()
        var lastArtist: String? = null
        while (pool.isNotEmpty()) {
            val nextIdx = pool.indexOfFirst {
                it.artists.firstOrNull()?.name?.trim()?.lowercase() != lastArtist
            }.let { if (it >= 0) it else 0 }
            val chosen = pool.removeAt(nextIdx)
            result.add(chosen)
            lastArtist = chosen.artists.firstOrNull()?.name?.trim()?.lowercase()
        }
        return result
    }

    private fun synthesizeVibeTitleAndTags(
        now: LocalDateTime,
        slot: DaylistTimeSlot,
        tracks: List<DaylistTrack>,
        rng: Random,
    ): Pair<String, List<String>> {
        val adj = slotAdjectives[slot]?.random(rng) ?: slot.lowercaseName
        val noun = slotNouns[slot]?.random(rng) ?: "mix"
        val dayName = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH).lowercase()

        val inferredTraits = inferVibeKeywords(tracks, slot)
        val traitA = inferredTraits.getOrNull(0) ?: "mellow"
        val traitB = inferredTraits.getOrNull(1) ?: noun

        val title = "$adj $traitA $traitB $dayName ${slot.lowercaseName}"
            .replace(Regex("\\s+"), " ")
            .trim()
            .lowercase()

        val tags = listOf(adj, traitA, traitB)
            .distinct()
            .take(3)

        return title to tags
    }

    private fun inferVibeKeywords(
        tracks: List<DaylistTrack>,
        slot: DaylistTimeSlot,
    ): List<String> {
        val textBlob = tracks.joinToString(" ") {
            "${it.title} ${it.artists.joinToString(" ") { a -> a.name }} ${it.albumName.orEmpty()}"
        }.lowercase()

        val traits = mutableListOf<String>()
        if (textBlob.contains("acoustic") || textBlob.contains("unplugged")) traits += "acoustic"
        if (textBlob.contains("remix") || textBlob.contains("club") || textBlob.contains("dance")) traits += "electronic"
        if (textBlob.contains("lofi") || textBlob.contains("lo-fi") || textBlob.contains("chill")) traits += "chill"
        if (textBlob.contains("synth") || textBlob.contains("dream") || textBlob.contains("neon")) traits += "synthwave"
        if (textBlob.contains("indie") || textBlob.contains("bedroom")) traits += "indie"
        if (textBlob.contains("soul") || textBlob.contains("r&b")) traits += "soulful"
        if (textBlob.contains("rock") || textBlob.contains("punk")) traits += "alt-rock"
        if (textBlob.contains("jazz") || textBlob.contains("piano")) traits += "jazzy"

        val fallbacks = when (slot) {
            DaylistTimeSlot.EARLY_MORNING -> listOf("mellow", "acoustic", "warm")
            DaylistTimeSlot.MORNING -> listOf("upbeat", "indie", "bright")
            DaylistTimeSlot.AFTERNOON -> listOf("smooth", "groove", "alt-pop")
            DaylistTimeSlot.EVENING -> listOf("moody", "chill", "soulful")
            DaylistTimeSlot.NIGHT -> listOf("atmospheric", "nocturnal", "synthwave")
            DaylistTimeSlot.LATE_NIGHT -> listOf("lo-fi", "dreamy", "introspective")
        }
        return (traits + fallbacks).distinct()
    }
}
