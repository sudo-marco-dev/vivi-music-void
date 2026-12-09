/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface

class ViviConnectDiscovery(
    private val context: Context,
    private val scope: CoroutineScope,
    private val selfDeviceId: String,
    private val accountHashProvider: () -> String,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private var multicastLock: WifiManager.MulticastLock? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private var udpBeaconJob: Job? = null
    private var udpListenJob: Job? = null
    private var pruneJob: Job? = null
    private var udpSocket: DatagramSocket? = null

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredConnectDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredConnectDevice>> = _discoveredDevices.asStateFlow()

    private val deviceMap = LinkedHashMap<String, DiscoveredConnectDevice>()

    fun startAdvertising(deviceName: String, deviceType: String, port: Int) {
        stopAdvertising()
        acquireMulticastLock()

        val nsd = nsdManager
        if (nsd != null) {
            runCatching {
                val info = NsdServiceInfo().apply {
                    serviceName = "ViviConnect-${selfDeviceId.take(6)}"
                    serviceType = ViviConnectDefaults.SERVICE_TYPE
                    this.port = port
                    setAttribute("id", selfDeviceId)
                    setAttribute("name", deviceName.take(48))
                    setAttribute("type", deviceType)
                    setAttribute("ah", accountHashProvider())
                }
                val listener = object : NsdManager.RegistrationListener {
                    override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}
                    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        Timber.tag(TAG).w("NSD register failed: $errorCode")
                    }
                    override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
                    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                }
                registrationListener = listener
                nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            }.onFailure { Timber.tag(TAG).w(it, "NSD registration error") }
        }

        // Companion UDP beacon for routers that block mDNS
        udpBeaconJob = scope.launch(Dispatchers.IO) {
            var senderSocket: DatagramSocket? = null
            try {
                senderSocket = DatagramSocket().apply { broadcast = true }
                while (isActive) {
                    val localIp = resolveLocalLanIp()
                    if (localIp != null) {
                        val packetData = LanBeaconPacket(
                            deviceId = selfDeviceId,
                            deviceName = deviceName,
                            deviceType = deviceType,
                            port = port,
                            accountHash = accountHashProvider(),
                            hostIp = localIp,
                        )
                        val bytes = json.encodeToString(packetData).toByteArray(Charsets.UTF_8)
                        val targets = computeBroadcastAddresses(localIp)
                        for (addr in targets) {
                            runCatching {
                                val pkt = DatagramPacket(
                                    bytes,
                                    bytes.size,
                                    addr,
                                    ViviConnectDefaults.UDP_DISCOVERY_PORT,
                                )
                                senderSocket.send(pkt)
                            }
                        }
                    }
                    delay(2500L)
                }
            } catch (e: Exception) {
                Timber.tag(TAG).d("UDP beacon stopped: ${e.message}")
            } finally {
                runCatching { senderSocket?.close() }
            }
        }
    }

    fun stopAdvertising() {
        udpBeaconJob?.cancel()
        udpBeaconJob = null
        registrationListener?.let { listener ->
            runCatching { nsdManager?.unregisterService(listener) }
        }
        registrationListener = null
        releaseMulticastLockIfIdle()
    }

    fun startDiscovery() {
        stopDiscovery()
        acquireMulticastLock()

        val nsd = nsdManager
        if (nsd != null) {
            runCatching {
                val listener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String) {}
                    override fun onServiceFound(service: NsdServiceInfo) {
                        if (!service.serviceType.contains("vivimusic", ignoreCase = true)) return
                        nsd.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val attrs = resolved.attributes
                                val id = attrs["id"]?.toString(Charsets.UTF_8) ?: return
                                if (id == selfDeviceId) return
                                val name = attrs["name"]?.toString(Charsets.UTF_8) ?: resolved.serviceName
                                val type = attrs["type"]?.toString(Charsets.UTF_8) ?: "DESKTOP"
                                val ah = attrs["ah"]?.toString(Charsets.UTF_8).orEmpty()
                                val hostAddr = resolved.host?.hostAddress ?: return
                                upsertDevice(
                                    deviceId = id,
                                    deviceName = name,
                                    deviceType = type,
                                    host = hostAddr,
                                    port = resolved.port,
                                    accountHash = ah,
                                )
                            }
                        })
                    }
                    override fun onServiceLost(service: NsdServiceInfo) {}
                    override fun onDiscoveryStopped(serviceType: String) {}
                    override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                        Timber.tag(TAG).w("NSD discovery failed: $errorCode")
                    }
                    override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
                }
                discoveryListener = listener
                nsd.discoverServices(ViviConnectDefaults.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            }.onFailure { Timber.tag(TAG).w(it, "NSD startDiscovery error") }
        }

        udpListenJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 3000
                    bind(InetSocketAddress(ViviConnectDefaults.UDP_DISCOVERY_PORT))
                }
                udpSocket = sock
                val buf = ByteArray(4096)
                while (isActive) {
                    val pkt = DatagramPacket(buf, buf.size)
                    try {
                        sock.receive(pkt)
                        val payload = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val beacon = runCatching { json.decodeFromString<LanBeaconPacket>(payload) }.getOrNull()
                            ?: continue
                        if (beacon.deviceId == selfDeviceId) continue
                        val resolvedIp = pkt.address?.hostAddress?.takeIf { it.isNotBlank() }
                            ?: beacon.hostIp.takeIf { it.isNotBlank() }
                            ?: continue
                        upsertDevice(
                            deviceId = beacon.deviceId,
                            deviceName = beacon.deviceName,
                            deviceType = beacon.deviceType,
                            host = resolvedIp,
                            port = beacon.port,
                            accountHash = beacon.accountHash,
                        )
                    } catch (_: java.net.SocketTimeoutException) {
                        // Continue loop
                    }
                }
            } catch (e: Exception) {
                Timber.tag(TAG).d("UDP discovery listener stopped: ${e.message}")
            } finally {
                runCatching { udpSocket?.close() }
                udpSocket = null
            }
        }

        pruneJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(4000L)
                val cutoff = System.currentTimeMillis() - 12_000L
                synchronized(deviceMap) {
                    val iter = deviceMap.entries.iterator()
                    var changed = false
                    while (iter.hasNext()) {
                        if (iter.next().value.lastSeenEpochMs < cutoff) {
                            iter.remove()
                            changed = true
                        }
                    }
                    if (changed) {
                        _discoveredDevices.value = deviceMap.values.toList()
                    }
                }
            }
        }
    }

    fun stopDiscovery() {
        pruneJob?.cancel()
        pruneJob = null
        udpListenJob?.cancel()
        udpListenJob = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        discoveryListener?.let { listener ->
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        releaseMulticastLockIfIdle()
    }

    private fun upsertDevice(
        deviceId: String,
        deviceName: String,
        deviceType: String,
        host: String,
        port: Int,
        accountHash: String,
    ) {
        val localHash = accountHashProvider()
        val sameAcct = localHash.isNotBlank() && accountHash.isNotBlank() && localHash == accountHash
        val entry = DiscoveredConnectDevice(
            deviceId = deviceId,
            deviceName = deviceName,
            deviceType = deviceType,
            host = host,
            port = port,
            accountHash = accountHash,
            isSameAccount = sameAcct,
            lastSeenEpochMs = System.currentTimeMillis(),
        )
        synchronized(deviceMap) {
            deviceMap[deviceId] = entry
            _discoveredDevices.value = deviceMap.values.sortedByDescending { it.isSameAccount }
        }
    }

    private fun acquireMulticastLock() {
        runCatching {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("vivimusic_connect_mdns")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLockIfIdle() {
        if (registrationListener == null && discoveryListener == null) {
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock?.release()
                }
            }
        }
    }

    private fun computeBroadcastAddresses(localIp: String): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        runCatching { result.add(InetAddress.getByName("255.255.255.255")) }
        val parts = localIp.split(".")
        if (parts.size == 4) {
            runCatching {
                result.add(InetAddress.getByName("${parts[0]}.${parts[1]}.${parts[2]}.255"))
            }
        }
        return result.distinct()
    }

    companion object {
        private const val TAG = "ViviConnectDiscovery"

        fun defaultDeviceName(): String {
            val model = Build.MODEL?.trim().orEmpty()
            val manuf = Build.MANUFACTURER?.trim()?.replaceFirstChar { it.uppercase() }.orEmpty()
            return if (model.startsWith(manuf, ignoreCase = true) || manuf.isBlank()) {
                model.ifBlank { "ViviMusic Device" }
            } else {
                "$manuf $model"
            }
        }

        fun resolveLocalLanIp(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                var fallbackSiteLocal: String? = null
                for (iface in interfaces) {
                    if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                    val addresses = iface.inetAddresses
                    while (addresses.hasMoreElements()) {
                        val addr = addresses.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (iface.name.startsWith("wlan", true) || iface.name.startsWith("eth", true)) {
                                return ip
                            }
                            if (addr.isSiteLocalAddress && fallbackSiteLocal == null) {
                                fallbackSiteLocal = ip
                            }
                        }
                    }
                }
                fallbackSiteLocal
            }.getOrNull()
        }
    }
}
