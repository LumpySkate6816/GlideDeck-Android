package com.lumpyskate.glidedeck.network

import android.content.Context
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import com.lumpyskate.glidedeck.model.ActiveModifiers
import com.lumpyskate.glidedeck.model.MacroItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

enum class ConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED }

data class SocketUiState(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val roomCode: String = "",
    val hostCount: Int = 0,
    val latencyMs: Long? = null,
    val error: String? = null
)

class RemoteSocketClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var udpAddress: InetAddress? = null
    @Volatile private var udpPort: Int = 0
    private val udpLock = Any()
    private var wifiLock: WifiManager.WifiLock? = null
    private var pingJob: Job? = null
    private var reconnectJob: Job? = null
    private var flushJob: Job? = null
    private val motionLock = ReentrantLock()
    private val motionReady = motionLock.newCondition()
    private var pendingMoveX = 0f
    private var pendingMoveY = 0f
    private var pendingScrollX = 0f
    private var pendingScrollY = 0f
    private var activeUrl: String = ""
    private var activeCode: String = ""
    private var manualClose = false

    private val udpSenderThread = Thread {
        val buf = ByteArray(9)
        val bb = ByteBuffer.wrap(buf)
        while (true) {
            var mx: Float
            var my: Float
            var sx: Float
            var sy: Float
            motionLock.withLock {
                while (udpPort <= 0 || (pendingMoveX == 0f && pendingMoveY == 0f && pendingScrollX == 0f && pendingScrollY == 0f)) {
                    motionReady.await()
                }
                mx = pendingMoveX
                my = pendingMoveY
                sx = pendingScrollX
                sy = pendingScrollY
                pendingMoveX = 0f
                pendingMoveY = 0f
                pendingScrollX = 0f
                pendingScrollY = 0f
            }

            val sock: DatagramSocket?
            val addr: InetAddress?
            val port: Int
            synchronized(udpLock) {
                sock = udpSocket
                addr = udpAddress
                port = udpPort
            }
            if (sock == null || addr == null || port <= 0) continue

            try {
                if (mx != 0f || my != 0f) {
                    bb.clear()
                    bb.put('M'.code.toByte())
                    bb.putFloat(mx)
                    bb.putFloat(my)
                    sock.send(DatagramPacket(buf, 9, addr, port))
                }
                if (sx != 0f || sy != 0f) {
                    bb.clear()
                    bb.put('S'.code.toByte())
                    bb.putFloat(sx)
                    bb.putFloat(sy)
                    sock.send(DatagramPacket(buf, 9, addr, port))
                }
            } catch (_: Exception) {
                // Non-fatal; fallback stays on WebSocket
            }
        }
    }.apply {
        name = "GlideDeck-UdpMotion"
        isDaemon = true
        priority = Thread.MAX_PRIORITY
        start()
    }

    private val _state = MutableStateFlow(SocketUiState())
    val state: StateFlow<SocketUiState> = _state.asStateFlow()

    private val _hostFocusEvents = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val hostFocusEvents: SharedFlow<Long> = _hostFocusEvents.asSharedFlow()

    @Suppress("DEPRECATION")
    fun attachContext(context: Context) {
        if (wifiLock != null) return
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "GlideDeck:LowLatency").apply {
                setReferenceCounted(false)
            }
        } catch (_: Exception) {
            wifiLock = null
        }
    }

    private fun acquireWifiLock() {
        try {
            wifiLock?.let { if (!it.isHeld) it.acquire() }
        } catch (_: Exception) {}
    }

    private fun releaseWifiLock() {
        try {
            wifiLock?.let { if (it.isHeld) it.release() }
        } catch (_: Exception) {}
    }

    fun connect(wsUrl: String, roomCode: String) {
        val trimmedUrl = wsUrl.trim()
        if (!trimmedUrl.startsWith("ws://") && !trimmedUrl.startsWith("wss://")) {
            _state.value = _state.value.copy(error = "Server URL must start with ws:// or wss://")
            return
        }
        val cleanCode = roomCode.filter { it.isDigit() }.take(6)
        if (trimmedUrl.startsWith("wss://") && cleanCode.length != 6) {
            _state.value = _state.value.copy(error = "Enter a 6-digit pairing code for wss:// relay rooms.")
            return
        }

        manualClose = false
        activeUrl = trimmedUrl
        activeCode = cleanCode
        reconnectJob?.cancel()
        pingJob?.cancel()
        webSocket?.close(1000, "Switching room")

        _state.value = SocketUiState(status = ConnectionStatus.CONNECTING, roomCode = cleanCode)

        val request = Request.Builder().url(trimmedUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                acquireWifiLock()
                val joinMsg = JSONObject().apply {
                    put("type", "room:join")
                    put("code", cleanCode)
                    put("role", "controller")
                    put("name", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(36))
                }
                webSocket.send(joinMsg.toString())
                _state.value = _state.value.copy(
                    status = ConnectionStatus.CONNECTED,
                    roomCode = cleanCode,
                    error = null
                )
                startPinging()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    when (json.optString("type")) {
                        "pong" -> {
                            val sentTs = json.optLong("ts", 0L)
                            if (sentTs > 0L) {
                                val rtt = (System.currentTimeMillis() - sentTs).coerceAtLeast(1L)
                                _state.value = _state.value.copy(latencyMs = rtt)
                            }
                        }
                        "room:joined", "room:state" -> {
                            val reportedUdp = json.optInt("udpPort", 0)
                            if (reportedUdp > 0 && activeUrl.startsWith("ws://")) {
                                initUdpFastPath(activeUrl, reportedUdp)
                            }
                            _state.value = _state.value.copy(
                                status = ConnectionStatus.CONNECTED,
                                roomCode = json.optString("code", cleanCode),
                                hostCount = json.optInt("hosts", 0),
                                error = null
                            )
                        }
                        "host:focus" -> {
                            if (json.optBoolean("isTextInput", false)) {
                                _hostFocusEvents.tryEmit(System.currentTimeMillis())
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Ignore malformed packet
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                pingJob?.cancel()
                closeUdpFastPath()
                releaseWifiLock()
                _state.value = _state.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    latencyMs = null,
                    error = t.message ?: "Connection lost"
                )
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                pingJob?.cancel()
                closeUdpFastPath()
                releaseWifiLock()
                _state.value = _state.value.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    latencyMs = null
                )
                scheduleReconnect()
            }
        })
    }

    private fun startPinging() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (true) {
                val ping = JSONObject().apply {
                    put("type", "ping")
                    put("ts", System.currentTimeMillis())
                }
                webSocket?.send(ping.toString())
                delay(6000)
            }
        }
    }

    private fun scheduleReconnect() {
        if (manualClose || activeUrl.isEmpty() || (activeUrl.startsWith("wss://") && activeCode.length != 6)) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(3000)
            if (!manualClose) {
                connect(activeUrl, activeCode)
            }
        }
    }

    fun disconnect() {
        manualClose = true
        reconnectJob?.cancel()
        pingJob?.cancel()
        flushJob?.cancel()
        flushPendingMotion()
        closeUdpFastPath()
        releaseWifiLock()
        webSocket?.send(JSONObject().put("type", "room:leave").toString())
        webSocket?.close(1000, "User disconnected")
        webSocket = null
        _state.value = SocketUiState()
    }

    private fun initUdpFastPath(wsUrl: String, port: Int) {
        scope.launch {
            try {
                val host = Uri.parse(wsUrl).host ?: return@launch
                val addr = InetAddress.getByName(host)
                val sock = DatagramSocket()
                synchronized(udpLock) {
                    udpSocket?.close()
                    udpSocket = sock
                    udpAddress = addr
                    udpPort = port
                }
                motionLock.withLock { motionReady.signalAll() }
            } catch (_: Exception) {
                closeUdpFastPath()
            }
        }
    }

    private fun closeUdpFastPath() {
        synchronized(udpLock) {
            udpPort = 0
            udpAddress = null
            try { udpSocket?.close() } catch (_: Exception) {}
            udpSocket = null
        }
    }

    private fun send(json: JSONObject) {
        webSocket?.send(json.toString())
    }

    private fun scheduleMotionFlush() {
        if (flushJob?.isActive == true) return
        flushJob = scope.launch {
            delay(8L)
            flushPendingMotion()
        }
    }

    private fun flushPendingMotion() {
        if (udpPort > 0) {
            motionLock.withLock { motionReady.signal() }
            return
        }
        val mx: Float
        val my: Float
        val sx: Float
        val sy: Float
        motionLock.withLock {
            mx = pendingMoveX
            my = pendingMoveY
            sx = pendingScrollX
            sy = pendingScrollY
            pendingMoveX = 0f
            pendingMoveY = 0f
            pendingScrollX = 0f
            pendingScrollY = 0f
        }
        val socket = webSocket ?: return
        if (mx != 0f || my != 0f) {
            socket.send(String.format(Locale.US, "{\"type\":\"pointer:move\",\"dx\":%.2f,\"dy\":%.2f}", mx, my))
        }
        if (sx != 0f || sy != 0f) {
            socket.send(String.format(Locale.US, "{\"type\":\"pointer:scroll\",\"dx\":%.2f,\"dy\":%.2f}", sx, sy))
        }
    }

    fun sendMove(dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) return
        val useUdp = udpPort > 0
        motionLock.withLock {
            pendingMoveX += dx
            pendingMoveY += dy
            if (useUdp) motionReady.signal()
        }
        if (!useUdp) scheduleMotionFlush()
    }

    fun sendClick(button: String = "left", action: String = "click") {
        flushPendingMotion()
        send(JSONObject().apply {
            put("type", "pointer:click")
            put("button", button)
            put("action", action)
        })
    }

    fun sendScroll(dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) return
        val useUdp = udpPort > 0
        motionLock.withLock {
            pendingScrollX += dx
            pendingScrollY += dy
            if (useUdp) motionReady.signal()
        }
        if (!useUdp) scheduleMotionFlush()
    }

    fun sendZoom(delta: Float) {
        flushPendingMotion()
        send(JSONObject().apply {
            put("type", "pointer:zoom")
            put("delta", delta.toDouble())
        })
    }

    fun sendKey(key: String, modifiers: ActiveModifiers) {
        flushPendingMotion()
        send(JSONObject().apply {
            put("type", "key:event")
            put("key", key)
            put("modifiers", modifiers.toJson())
            put("action", "tap")
        })
    }

    fun sendText(text: String) {
        flushPendingMotion()
        send(JSONObject().apply {
            put("type", "key:event")
            put("key", "text")
            put("text", text)
            put("modifiers", ActiveModifiers().toJson())
            put("action", "tap")
        })
    }

    fun sendMacro(macro: MacroItem) {
        flushPendingMotion()
        val stepsArr = JSONArray()
        macro.steps.forEach { stepsArr.put(it.toJson()) }
        send(JSONObject().apply {
            put("type", "macro:run")
            put("label", macro.label)
            put("steps", stepsArr)
        })
    }
}
