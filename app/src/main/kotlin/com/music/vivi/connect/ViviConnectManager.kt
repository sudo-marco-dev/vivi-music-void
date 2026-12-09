/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.preferences.core.edit
import androidx.media3.common.Player
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.vivi.constants.AccountChannelHandleKey
import com.music.vivi.constants.AccountEmailKey
import com.music.vivi.constants.ViviConnectDeviceIdKey
import com.music.vivi.constants.ViviConnectDeviceNameKey
import com.music.vivi.constants.ViviConnectHostEnabledKey
import com.music.vivi.constants.ViviConnectTrustedDevicesKey
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.SongEntity
import com.music.vivi.extensions.getQueueWindows
import com.music.vivi.extensions.metadata
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.MediaMetadata
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.ui.desktop.isSamsungDexMode
import com.music.vivi.utils.PureMusicFilter
import com.music.vivi.utils.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

val LocalViviConnectManager = staticCompositionLocalOf<ViviConnectManager?> { null }

interface ViviConnectServiceHost {
    fun buildSnapshot(deviceId: String, deviceName: String, deviceType: String): ConnectStateSnapshot
    fun executeRemoteHostCommand(cmd: ConnectCommand)
    fun pauseForRemoteControl()
    fun playTransferredQueue(items: List<MediaMetadata>, startIndex: Int, positionMs: Long, title: String?)
}

@Singleton
class ViviConnectManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val okHttpClient = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    private var serviceHost: ViviConnectServiceHost? = null
    private var server: ViviConnectServer? = null
    private var discovery: ViviConnectDiscovery? = null
    private var activeClientWs: WebSocket? = null

    @Volatile
    private var selfDeviceId: String = ""

    @Volatile
    private var accountHash: String = ""

    @Volatile
    private var trustedDeviceIds: Set<String> = emptySet()

    private fun isDesktopHost(): Boolean =
        isSamsungDexMode(context) || context.resources.configuration.smallestScreenWidthDp >= 600

    private val _isHostEnabled = MutableStateFlow(isDesktopHost())
    val isHostEnabled: StateFlow<Boolean> = _isHostEnabled.asStateFlow()

    private val _isHostRunning = MutableStateFlow(false)
    val isHostRunning: StateFlow<Boolean> = _isHostRunning.asStateFlow()

    private val _deviceName = MutableStateFlow(ViviConnectDiscovery.defaultDeviceName())
    val deviceName: StateFlow<String> = _deviceName.asStateFlow()

    private val _pairingPin = MutableStateFlow("%04d".format(Random.nextInt(1000, 10000)))
    val pairingPin: StateFlow<String> = _pairingPin.asStateFlow()

    private val _qrToken = MutableStateFlow(UUID.randomUUID().toString().replace("-", "").take(10))
    val qrToken: StateFlow<String> = _qrToken.asStateFlow()

    private val _webRemoteUrl = MutableStateFlow<String?>(null)
    val webRemoteUrl: StateFlow<String?> = _webRemoteUrl.asStateFlow()

    private val _connectedClientsCount = MutableStateFlow(0)
    val connectedClientsCount: StateFlow<Int> = _connectedClientsCount.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredConnectDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredConnectDevice>> = _discoveredDevices.asStateFlow()

    private val _isControllingRemote = MutableStateFlow(false)
    val isControllingRemote: StateFlow<Boolean> = _isControllingRemote.asStateFlow()

    private val _connectedRemoteDevice = MutableStateFlow<DiscoveredConnectDevice?>(null)
    val connectedRemoteDevice: StateFlow<DiscoveredConnectDevice?> = _connectedRemoteDevice.asStateFlow()

    private val _remoteSnapshot = MutableStateFlow<ConnectStateSnapshot?>(null)
    val remoteSnapshot: StateFlow<ConnectStateSnapshot?> = _remoteSnapshot.asStateFlow()

    private val _isConnecting = MutableStateFlow(false)
    val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

    private val _pinPromptDevice = MutableStateFlow<DiscoveredConnectDevice?>(null)
    val pinPromptDevice: StateFlow<DiscoveredConnectDevice?> = _pinPromptDevice.asStateFlow()

    private val _connectionError = MutableStateFlow<String?>(null)
    val connectionError: StateFlow<String?> = _connectionError.asStateFlow()

    private var discoveryObserversCount = 0

    init {
        scope.launch {
            val prefs = context.dataStore.data.first()
            val storedId = prefs[ViviConnectDeviceIdKey] ?: UUID.randomUUID().toString().also { newId ->
                context.dataStore.edit { it[ViviConnectDeviceIdKey] = newId }
            }
            selfDeviceId = storedId

            val isDesktopHint = isDesktopHost()
            val hostPref = prefs[ViviConnectHostEnabledKey] ?: isDesktopHint
            _isHostEnabled.value = hostPref
            _deviceName.value = prefs[ViviConnectDeviceNameKey]?.takeIf { it.isNotBlank() }
                ?: ViviConnectDiscovery.defaultDeviceName()
            trustedDeviceIds = prefs[ViviConnectTrustedDevicesKey].orEmpty()

            discovery = ViviConnectDiscovery(
                context = context,
                scope = scope,
                selfDeviceId = storedId,
                accountHashProvider = { accountHash },
            ).also { disc ->
                launch {
                    disc.discoveredDevices.collect { list ->
                        _discoveredDevices.value = list
                    }
                }
            }

            if (hostPref && serviceHost != null) {
                startHostInternal()
            }
        }

        // Reactively update Same-Account Auto-Bind fingerprint whenever YouTube account prefs change
        scope.launch {
            context.dataStore.data
                .map { prefs ->
                    ViviConnectDefaults.computeAccountFingerprint(
                        email = prefs[AccountEmailKey],
                        channelHandle = prefs[AccountChannelHandleKey],
                    )
                }
                .distinctUntilChanged()
                .collect { hash ->
                    accountHash = hash
                    if (_isHostRunning.value) {
                        restartAdvertising()
                    }
                }
        }
    }

    fun attachServiceHost(host: ViviConnectServiceHost) {
        serviceHost = host
        if (_isHostEnabled.value && selfDeviceId.isNotBlank()) {
            scope.launch { startHostInternal() }
        }
    }

    fun detachServiceHost() {
        stopHostInternal()
        serviceHost = null
    }

    fun setHostEnabled(enabled: Boolean) {
        _isHostEnabled.value = enabled
        scope.launch {
            context.dataStore.edit { it[ViviConnectHostEnabledKey] = enabled }
            if (enabled) {
                startHostInternal()
            } else {
                stopHostInternal()
            }
        }
    }

    fun startDiscoverySession() {
        discoveryObserversCount++
        discovery?.startDiscovery()
    }

    fun stopDiscoverySession() {
        discoveryObserversCount = (discoveryObserversCount - 1).coerceAtLeast(0)
        if (discoveryObserversCount == 0) {
            discovery?.stopDiscovery()
        }
    }

    fun refreshWebRemoteUrl() {
        val port = server?.listeningPort ?: ViviConnectDefaults.DEFAULT_HTTP_PORT
        val ip = ViviConnectDiscovery.resolveLocalLanIp()
        _webRemoteUrl.value = if (ip != null && _isHostRunning.value) {
            "http://$ip:$port/?t=${_qrToken.value}"
        } else null
    }

    fun broadcastHostState() {
        val s = server ?: return
        val h = serviceHost ?: return
        if (!_isHostRunning.value || _isControllingRemote.value) return
        val deviceType = if (isDesktopHost()) "DESKTOP" else "PHONE"
        scope.launch(Dispatchers.Main) {
            val snap = h.buildSnapshot(
                deviceId = selfDeviceId,
                deviceName = _deviceName.value,
                deviceType = deviceType,
            )
            scope.launch(Dispatchers.IO) {
                s.broadcastState(snap)
            }
        }
    }

    fun connectToDevice(device: DiscoveredConnectDevice, pin: String? = null) {
        _connectionError.value = null
        _isConnecting.value = true
        activeClientWs?.cancel()
        activeClientWs = null

        val url = "ws://${device.host}:${device.port}/ws"
        val request = Request.Builder().url(url).build()

        activeClientWs = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val authCmd = ConnectCommand(
                    type = "AUTH",
                    clientDeviceId = selfDeviceId,
                    clientName = _deviceName.value,
                    accountHash = accountHash,
                    pin = pin,
                )
                webSocket.send(json.encodeToString(authCmd))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val env = runCatching { json.decodeFromString<ConnectServerEnvelope>(text) }.getOrNull() ?: return
                when (env.type) {
                    "AUTH_REQUIRED" -> {
                        _isConnecting.value = false
                        _pinPromptDevice.value = device
                    }
                    "AUTH_ERROR" -> {
                        _isConnecting.value = false
                        _pinPromptDevice.value = device
                        _connectionError.value = env.message ?: "Incorrect PIN"
                    }
                    "AUTH_OK" -> {
                        _isConnecting.value = false
                        _pinPromptDevice.value = null
                        _connectionError.value = null
                        _connectedRemoteDevice.value = device
                        _remoteSnapshot.value = env.state
                        _isControllingRemote.value = true
                        scope.launch(Dispatchers.Main) {
                            serviceHost?.pauseForRemoteControl()
                        }
                    }
                    "STATE" -> {
                        env.state?.let { _remoteSnapshot.value = it }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Timber.tag(TAG).w(t, "WebSocket failure to ${device.host}:${device.port}")
                _isConnecting.value = false
                _connectionError.value = t.message ?: "Connection failed"
                if (_connectedRemoteDevice.value?.deviceId == device.deviceId) {
                    disconnectRemote()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _isConnecting.value = false
                if (_connectedRemoteDevice.value?.deviceId == device.deviceId) {
                    disconnectRemote()
                }
            }
        })
    }

    fun connectManual(hostIp: String, port: Int, pin: String? = null) {
        val cleanHost = hostIp.trim()
        if (cleanHost.isBlank()) return
        val synthetic = DiscoveredConnectDevice(
            deviceId = "manual-$cleanHost:$port",
            deviceName = cleanHost,
            deviceType = "DESKTOP",
            host = cleanHost,
            port = port,
            accountHash = "",
            isSameAccount = false,
            lastSeenEpochMs = System.currentTimeMillis(),
        )
        connectToDevice(synthetic, pin)
    }

    fun dismissPinPrompt() {
        _pinPromptDevice.value = null
        _connectionError.value = null
        activeClientWs?.cancel()
        activeClientWs = null
    }

    fun disconnectRemote() {
        activeClientWs?.close(1000, "User disconnected")
        activeClientWs = null
        _isControllingRemote.value = false
        _connectedRemoteDevice.value = null
        _remoteSnapshot.value = null
        _isConnecting.value = false
    }

    fun transferPlaybackHere() {
        val snap = _remoteSnapshot.value ?: return
        val queueItems = snap.queue.map { it.toMediaMetadata() }
        val startIdx = snap.currentIndex.coerceIn(0, (queueItems.size - 1).coerceAtLeast(0))
        val posMs = estimateInterpolatedPosition(snap)

        sendCommand(ConnectCommand(type = "PAUSE"))
        disconnectRemote()

        if (queueItems.isNotEmpty()) {
            scope.launch(Dispatchers.Main) {
                serviceHost?.playTransferredQueue(
                    items = queueItems,
                    startIndex = startIdx,
                    positionMs = posMs,
                    title = snap.queueTitle,
                )
            }
        }
    }

    fun sendCommand(command: ConnectCommand) {
        val ws = activeClientWs ?: return
        ws.send(json.encodeToString(command))
    }

    fun estimateInterpolatedPosition(snap: ConnectStateSnapshot? = _remoteSnapshot.value): Long {
        if (snap == null) return 0L
        val base = snap.positionMs
        val delta = if (snap.isPlaying && snap.timestampEpochMs > 0L) {
            (System.currentTimeMillis() - snap.timestampEpochMs).coerceAtLeast(0L)
        } else 0L
        return if (snap.durationMs > 0L) {
            (base + delta).coerceIn(0L, snap.durationMs)
        } else {
            (base + delta).coerceAtLeast(0L)
        }
    }

    private suspend fun startHostInternal() {
        if (server != null && _isHostRunning.value) return
        val deviceType = if (isDesktopHost()) "DESKTOP" else "PHONE"

        val srv = ViviConnectServer(
            scope = scope,
            selfDeviceId = selfDeviceId,
            deviceNameProvider = { _deviceName.value },
            deviceTypeProvider = { deviceType },
            accountHashProvider = { accountHash },
            pairingPinProvider = { _pairingPin.value },
            qrTokenProvider = { _qrToken.value },
            snapshotProvider = {
                serviceHost?.buildSnapshot(selfDeviceId, _deviceName.value, deviceType)
                    ?: ConnectStateSnapshot(deviceId = selfDeviceId, deviceName = _deviceName.value, deviceType = deviceType)
            },
            trustedDeviceChecker = { id -> id in trustedDeviceIds },
            onTrustDevice = { clientId ->
                trustedDeviceIds = trustedDeviceIds + clientId
                scope.launch {
                    context.dataStore.edit { prefs ->
                        prefs[ViviConnectTrustedDevicesKey] = trustedDeviceIds
                    }
                }
            },
            onCommand = { cmd, session ->
                handleIncomingHostCommand(cmd, session)
            },
            onClientCountChanged = { count ->
                _connectedClientsCount.value = count
            },
        )
        val port = srv.start()
        server = srv
        _isHostRunning.value = true
        refreshWebRemoteUrl()
        discovery?.startAdvertising(_deviceName.value, deviceType, port)
    }

    private fun restartAdvertising() {
        val port = server?.listeningPort ?: return
        val deviceType = if (isDesktopHost()) "DESKTOP" else "PHONE"
        discovery?.startAdvertising(_deviceName.value, deviceType, port)
    }

    private fun stopHostInternal() {
        discovery?.stopAdvertising()
        server?.stop()
        server = null
        _isHostRunning.value = false
        _webRemoteUrl.value = null
        _connectedClientsCount.value = 0
    }

    private suspend fun handleIncomingHostCommand(
        cmd: ConnectCommand,
        session: ViviConnectServer.WebSocketSession,
    ) {
        if (cmd.type == "SEARCH_YTM") {
            val q = cmd.query?.trim().orEmpty()
            if (q.isNotBlank()) {
                val config = PureMusicFilter.getConfig(context)
                val items = YouTube.search(q, YouTube.SearchFilter.FILTER_SONG).getOrNull()?.items
                    ?.filterIsInstance<SongItem>()
                    .orEmpty()
                    .let { PureMusicFilter.filterSongItems(it, config) }
                    .take(15)
                    .map { s ->
                        ConnectSearchResult(
                            id = s.id,
                            title = s.title,
                            artists = s.artists.joinToString(", ") { it.name },
                            durationSec = s.duration ?: 0,
                            thumbnailUrl = s.thumbnail,
                            explicit = s.explicit,
                        )
                    }
                session.sendEnvelope(
                    ConnectServerEnvelope(
                        type = "SEARCH_RESULTS",
                        searchResults = items,
                    )
                )
            }
            return
        }

        withContext(Dispatchers.Main) {
            serviceHost?.executeRemoteHostCommand(cmd)
        }
        broadcastHostState()
    }

    companion object {
        private const val TAG = "ViviConnectManager"
    }
}
