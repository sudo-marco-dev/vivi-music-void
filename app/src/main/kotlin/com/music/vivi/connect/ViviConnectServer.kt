/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.connect

import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList

class ViviConnectServer(
    private val scope: CoroutineScope,
    private val selfDeviceId: String,
    private val deviceNameProvider: () -> String,
    private val deviceTypeProvider: () -> String,
    private val accountHashProvider: () -> String,
    private val pairingPinProvider: () -> String,
    private val qrTokenProvider: () -> String,
    private val snapshotProvider: () -> ConnectStateSnapshot,
    private val trustedDeviceChecker: (String) -> Boolean,
    private val onTrustDevice: (String) -> Unit,
    private val onCommand: suspend (ConnectCommand, WebSocketSession) -> Unit,
    private val onClientCountChanged: (Int) -> Unit,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val sessions = CopyOnWriteArrayList<WebSocketSession>()

    @Volatile
    var listeningPort: Int = ViviConnectDefaults.DEFAULT_HTTP_PORT
        private set

    fun start(): Int {
        if (acceptJob?.isActive == true && serverSocket != null) return listeningPort
        stop()

        val sock = runCatching {
            ServerSocket(ViviConnectDefaults.DEFAULT_HTTP_PORT, 32, InetAddress.getByName("0.0.0.0"))
        }.getOrElse {
            ServerSocket(0, 32, InetAddress.getByName("0.0.0.0"))
        }
        serverSocket = sock
        listeningPort = sock.localPort

        acceptJob = scope.launch(Dispatchers.IO) {
            while (isActive && !sock.isClosed) {
                try {
                    val client = sock.accept()
                    launch(Dispatchers.IO) {
                        handleSocket(client)
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }
        return listeningPort
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        sessions.forEach { it.close() }
        sessions.clear()
        onClientCountChanged(0)
    }

    fun broadcastState(snapshot: ConnectStateSnapshot) {
        if (sessions.isEmpty()) return
        val payload = json.encodeToString(
            ConnectServerEnvelope(
                type = "STATE",
                state = snapshot,
            )
        )
        sessions.forEach { session ->
            if (session.authenticated) {
                session.sendText(payload)
            }
        }
    }

    private suspend fun handleSocket(socket: Socket) {
        try {
            socket.tcpNoDelay = true
            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())

            val headers = readHttpHeaders(input) ?: run {
                socket.close()
                return
            }
            val requestLine = headers.first
            val headerMap = headers.second
            val parts = requestLine.split(" ")
            val path = parts.getOrNull(1) ?: "/"

            val upgradeHeader = headerMap["upgrade"]
            val wsKey = headerMap["sec-websocket-key"]
            if (upgradeHeader.equals("websocket", ignoreCase = true) && !wsKey.isNullOrBlank()) {
                val acceptKey = computeWebSocketAccept(wsKey.trim())
                val handshake = buildString {
                    append("HTTP/1.1 101 Switching Protocols\r\n")
                    append("Upgrade: websocket\r\n")
                    append("Connection: Upgrade\r\n")
                    append("Sec-WebSocket-Accept: ").append(acceptKey).append("\r\n\r\n")
                }.toByteArray(Charsets.US_ASCII)
                output.write(handshake)
                output.flush()

                val session = WebSocketSession(socket, output, json)
                sessions.add(session)
                onClientCountChanged(sessions.count { it.authenticated })

                try {
                    // Prompt auth immediately if client takes time; native clients send AUTH on connect
                    while (true) {
                        val text = readWebSocketFrame(input, output) ?: break
                        val cmd = runCatching { json.decodeFromString<ConnectCommand>(text) }.getOrNull() ?: continue
                        if (!session.authenticated) {
                            handleAuthCommand(cmd, session)
                        } else {
                            onCommand(cmd, session)
                        }
                    }
                } finally {
                    sessions.remove(session)
                    onClientCountChanged(sessions.count { it.authenticated })
                    session.close()
                }
            } else {
                serveHttpRequest(path, output)
                socket.close()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).d("Client socket closed: ${e.message}")
            runCatching { socket.close() }
        }
    }

    private fun handleAuthCommand(cmd: ConnectCommand, session: WebSocketSession) {
        if (cmd.type != "AUTH") {
            session.sendEnvelope(
                ConnectServerEnvelope(
                    type = "AUTH_REQUIRED",
                    requiresPin = true,
                    message = "Enter 4-digit PIN",
                )
            )
            return
        }

        val hostHash = accountHashProvider()
        val clientHash = cmd.accountHash.orEmpty()
        val sameAccountMatch = hostHash.isNotBlank() && clientHash.isNotBlank() && hostHash == clientHash
        val pinMatch = !cmd.pin.isNullOrBlank() && cmd.pin.trim() == pairingPinProvider()
        val tokenMatch = !cmd.token.isNullOrBlank() && cmd.token.trim() == qrTokenProvider()
        val trustedClient = !cmd.clientDeviceId.isNullOrBlank() && trustedDeviceChecker(cmd.clientDeviceId)

        if (sameAccountMatch || pinMatch || tokenMatch || trustedClient) {
            session.authenticated = true
            cmd.clientDeviceId?.takeIf { it.isNotBlank() }?.let(onTrustDevice)
            onClientCountChanged(sessions.count { it.authenticated })
            session.sendEnvelope(
                ConnectServerEnvelope(
                    type = "AUTH_OK",
                    state = snapshotProvider(),
                )
            )
        } else {
            val isBadPinAttempt = !cmd.pin.isNullOrBlank()
            session.sendEnvelope(
                ConnectServerEnvelope(
                    type = if (isBadPinAttempt) "AUTH_ERROR" else "AUTH_REQUIRED",
                    requiresPin = true,
                    message = if (isBadPinAttempt) "Incorrect PIN" else "Enter 4-digit PIN",
                )
            )
        }
    }

    private fun serveHttpRequest(rawPath: String, output: BufferedOutputStream) {
        val cleanPath = rawPath.substringBefore('?')
        when {
            cleanPath == "/api/info" -> {
                val info = LanBeaconPacket(
                    deviceId = selfDeviceId,
                    deviceName = deviceNameProvider(),
                    deviceType = deviceTypeProvider(),
                    port = listeningPort,
                    accountHash = accountHashProvider(),
                    hostIp = ViviConnectDiscovery.resolveLocalLanIp().orEmpty(),
                )
                val body = json.encodeToString(info).toByteArray(Charsets.UTF_8)
                writeHttpResponse(output, "200 OK", "application/json; charset=utf-8", body)
            }
            cleanPath == "/" || cleanPath == "/index.html" -> {
                val html = ViviConnectWebUi.buildHtml(deviceNameProvider()).toByteArray(Charsets.UTF_8)
                writeHttpResponse(output, "200 OK", "text/html; charset=utf-8", html)
            }
            else -> {
                val body = "Not Found".toByteArray(Charsets.UTF_8)
                writeHttpResponse(output, "404 Not Found", "text/plain; charset=utf-8", body)
            }
        }
    }

    private fun writeHttpResponse(
        output: BufferedOutputStream,
        status: String,
        contentType: String,
        body: ByteArray,
    ) {
        val head = buildString {
            append("HTTP/1.1 ").append(status).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(body.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.US_ASCII)
        output.write(head)
        output.write(body)
        output.flush()
    }

    private fun readHttpHeaders(input: BufferedInputStream): Pair<String, Map<String, String>>? {
        val lines = mutableListOf<String>()
        while (true) {
            val line = readAsciiLine(input) ?: return null
            if (line.isEmpty()) break
            lines.add(line)
            if (lines.size > 64) return null
        }
        val firstLine = lines.firstOrNull() ?: return null
        val map = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val idx = lines[i].indexOf(':')
            if (idx > 0) {
                map[lines[i].substring(0, idx).trim().lowercase()] = lines[i].substring(idx + 1).trim()
            }
        }
        return firstLine to map
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val buf = ByteArrayOutputStream()
        var prevCr = false
        while (true) {
            val b = input.read()
            if (b == -1) return if (buf.size() == 0) null else buf.toString("ISO_8859_1")
            if (b == '\n'.code) {
                val raw = buf.toByteArray()
                val end = if (prevCr && raw.isNotEmpty() && raw.last().toInt() == '\r'.code) raw.size - 1 else raw.size
                return String(raw, 0, end, Charsets.ISO_8859_1)
            }
            prevCr = (b == '\r'.code)
            buf.write(b)
            if (buf.size() > 8192) return null
        }
    }

    private fun computeWebSocketAccept(key: String): String {
        val magic = key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        val sha1 = MessageDigest.getInstance("SHA-1").digest(magic.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(sha1, Base64.NO_WRAP)
    }

    private fun readWebSocketFrame(input: BufferedInputStream, output: BufferedOutputStream): String? {
        val b0 = input.read()
        val b1 = input.read()
        if (b0 == -1 || b1 == -1) return null

        val opcode = b0 and 0x0F
        val masked = (b1 and 0x80) != 0
        var length = (b1 and 0x7F).toLong()
        if (length == 126L) {
            val hi = input.read()
            val lo = input.read()
            if (hi == -1 || lo == -1) return null
            length = ((hi shl 8) or lo).toLong()
        } else if (length == 127L) {
            length = 0L
            for (i in 0 until 8) {
                val next = input.read()
                if (next == -1) return null
                length = (length shl 8) or next.toLong()
            }
        }
        if (length > 1024 * 1024) return null

        val maskKey = if (masked) {
            ByteArray(4).also { if (!readExact(input, it)) return null }
        } else null

        val payload = ByteArray(length.toInt())
        if (payload.isNotEmpty() && !readExact(input, payload)) return null
        if (maskKey != null) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
            }
        }

        return when (opcode) {
            0x8 -> null // Close frame
            0x9 -> {
                // Ping -> Pong
                writeWebSocketFrame(output, opcode = 0xA, payload = payload)
                readWebSocketFrame(input, output)
            }
            0xA -> readWebSocketFrame(input, output) // Pong
            0x1 -> String(payload, Charsets.UTF_8)
            else -> readWebSocketFrame(input, output)
        }
    }

    private fun readExact(input: BufferedInputStream, dest: ByteArray): Boolean {
        var offset = 0
        while (offset < dest.size) {
            val read = input.read(dest, offset, dest.size - offset)
            if (read <= 0) return false
            offset += read
        }
        return true
    }

    class WebSocketSession(
        private val socket: Socket,
        private val output: BufferedOutputStream,
        private val json: Json,
    ) {
        @Volatile
        var authenticated: Boolean = false

        fun sendEnvelope(envelope: ConnectServerEnvelope) {
            sendText(json.encodeToString(envelope))
        }

        fun sendText(text: String) {
            val bytes = text.toByteArray(Charsets.UTF_8)
            writeWebSocketFrame(output, opcode = 0x1, payload = bytes)
        }

        fun close() {
            runCatching { socket.close() }
        }
    }

    companion object {
        private const val TAG = "ViviConnectServer"

        @Synchronized
        private fun writeWebSocketFrame(
            output: BufferedOutputStream,
            opcode: Int,
            payload: ByteArray,
        ) {
            runCatching {
                output.write(0x80 or (opcode and 0x0F))
                val len = payload.size
                when {
                    len <= 125 -> output.write(len)
                    len <= 65535 -> {
                        output.write(126)
                        output.write((len shr 8) and 0xFF)
                        output.write(len and 0xFF)
                    }
                    else -> {
                        output.write(127)
                        for (shift in 56 downTo 0 step 8) {
                            output.write(((len.toLong() shr shift) and 0xFF).toInt())
                        }
                    }
                }
                if (payload.isNotEmpty()) output.write(payload)
                output.flush()
            }.onFailure {
                if (it !is EOFException) Timber.tag(TAG).d("WS send closed: ${it.message}")
            }
        }
    }
}
