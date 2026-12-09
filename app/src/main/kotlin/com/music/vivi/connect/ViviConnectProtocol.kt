/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

import com.music.innertube.models.SongItem
import com.music.vivi.models.MediaMetadata
import kotlinx.serialization.Serializable
import java.security.MessageDigest

object ViviConnectDefaults {
    const val SERVICE_TYPE = "_vivimusic._tcp."
    const val DEFAULT_HTTP_PORT = 43821
    const val UDP_DISCOVERY_PORT = 43822
    const val PROTOCOL_VERSION = 1
    private const val ACCOUNT_SALT = "vivimusic-lan-connect-salt-v1"

    fun computeAccountFingerprint(email: String?, channelHandle: String?): String {
        val normalized = (email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: channelHandle?.trim()?.lowercase()?.takeIf { it.isNotBlank() })
            ?: return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$ACCOUNT_SALT:$normalized".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}

@Serializable
data class ConnectArtistInfo(
    val id: String? = null,
    val name: String,
)

@Serializable
data class ConnectQueueItem(
    val id: String,
    val title: String,
    val artists: List<ConnectArtistInfo> = emptyList(),
    val albumId: String? = null,
    val albumName: String? = null,
    val durationSec: Int = 0,
    val thumbnailUrl: String? = null,
    val explicit: Boolean = false,
) {
    fun toMediaMetadata(): MediaMetadata = MediaMetadata(
        id = id,
        title = title,
        artists = artists.map { MediaMetadata.Artist(id = it.id, name = it.name) },
        duration = durationSec,
        thumbnailUrl = thumbnailUrl,
        album = albumId?.let { MediaMetadata.Album(id = it, title = albumName.orEmpty()) }
            ?: albumName?.let { MediaMetadata.Album(id = "", title = it) },
        explicit = explicit,
    )

    companion object {
        fun fromMediaMetadata(meta: MediaMetadata): ConnectQueueItem = ConnectQueueItem(
            id = meta.id,
            title = meta.title,
            artists = meta.artists.map { ConnectArtistInfo(id = it.id, name = it.name) },
            albumId = meta.album?.id,
            albumName = meta.album?.title,
            durationSec = meta.duration,
            thumbnailUrl = meta.thumbnailUrl,
            explicit = meta.explicit,
        )

        fun fromSongItem(song: SongItem): ConnectQueueItem = ConnectQueueItem(
            id = song.id,
            title = song.title,
            artists = song.artists.map { ConnectArtistInfo(id = it.id, name = it.name) },
            albumId = song.album?.id,
            albumName = song.album?.name,
            durationSec = song.duration ?: 0,
            thumbnailUrl = song.thumbnail,
            explicit = song.explicit,
        )
    }
}

@Serializable
data class ConnectStateSnapshot(
    val deviceId: String = "",
    val deviceName: String = "",
    val deviceType: String = "PHONE",
    val trackId: String? = null,
    val title: String = "",
    val artists: String = "",
    val album: String? = null,
    val thumbnailUrl: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val timestampEpochMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val isLiked: Boolean = false,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isVolumeFixedOutput: Boolean = false,
    val queueTitle: String? = null,
    val currentIndex: Int = -1,
    val queue: List<ConnectQueueItem> = emptyList(),
)

@Serializable
data class ConnectSearchResult(
    val id: String,
    val title: String,
    val artists: String,
    val durationSec: Int = 0,
    val thumbnailUrl: String? = null,
    val explicit: Boolean = false,
)

@Serializable
data class ConnectServerEnvelope(
    val type: String, // "AUTH_OK", "AUTH_REQUIRED", "AUTH_ERROR", "STATE", "SEARCH_RESULTS"
    val requiresPin: Boolean = false,
    val message: String? = null,
    val state: ConnectStateSnapshot? = null,
    val searchResults: List<ConnectSearchResult> = emptyList(),
)

@Serializable
data class ConnectCommand(
    val type: String,
    val clientDeviceId: String? = null,
    val clientName: String? = null,
    val accountHash: String? = null,
    val pin: String? = null,
    val token: String? = null,
    val positionMs: Long = 0L,
    val volume: Float = 1f,
    val enabled: Boolean = false,
    val index: Int = 0,
    val fromIndex: Int = 0,
    val toIndex: Int = 0,
    val song: ConnectQueueItem? = null,
    val songs: List<ConnectQueueItem> = emptyList(),
    val queueTitle: String? = null,
    val query: String? = null,
)

@Serializable
data class LanBeaconPacket(
    val protocol: Int = ViviConnectDefaults.PROTOCOL_VERSION,
    val deviceId: String,
    val deviceName: String,
    val deviceType: String,
    val port: Int,
    val accountHash: String = "",
    val hostIp: String = "",
)

data class DiscoveredConnectDevice(
    val deviceId: String,
    val deviceName: String,
    val deviceType: String,
    val host: String,
    val port: Int,
    val accountHash: String,
    val isSameAccount: Boolean,
    val lastSeenEpochMs: Long,
)
