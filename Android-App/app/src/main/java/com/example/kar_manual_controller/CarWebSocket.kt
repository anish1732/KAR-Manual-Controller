
package com.example.kar_manual_controller

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

class CarWebSocket(
    private val onStatusChanged: (String) -> Unit
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var webSocket: WebSocket? = null

    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private val discoveryExecutor = Executors.newSingleThreadExecutor()

    private var heartbeatTask: ScheduledFuture<*>? = null

    @Volatile
    private var connected = false

    @Volatile
    private var discoverySocket: DatagramSocket? = null

    private fun status(message: String) {
        mainHandler.post {
            onStatusChanged(message)
        }
    }

    // =========================================
    // AUTOMATIC ESP32 DISCOVERY
    // =========================================

    fun discoverAndConnect() {
        disconnect()

        status("Searching for ESP32...")

        discoveryExecutor.execute {

            var socket: DatagramSocket? = null

            try {
                socket = DatagramSocket()
                discoverySocket = socket

                socket.broadcast = true
                socket.soTimeout = 1000

                val broadcastAddress =
                    InetAddress.getByName("255.255.255.255")

                val message = "KAR_DISCOVER".toByteArray()

                val sendPacket = DatagramPacket(
                    message,
                    message.size,
                    broadcastAddress,
                    4210
                )

                val buffer = ByteArray(256)

                repeat(3) {

                    if (socket.isClosed) return@execute

                    socket.send(sendPacket)

                    try {
                        val receivePacket = DatagramPacket(
                            buffer,
                            buffer.size
                        )

                        socket.receive(receivePacket)

                        val response = String(
                            receivePacket.data,
                            0,
                            receivePacket.length
                        ).trim()

                        val parts = response.split("|")

                        if (
                            parts.size == 3 &&
                            parts[0] == "KAR_MANUAL" &&
                            parts[2] == "81"
                        ) {
                            val esp32Ip = parts[1]

                            status("ESP32 found: $esp32Ip")

                            discoverySocket = null
                            socket.close()

                            connectToIp(esp32Ip)

                            return@execute
                        }

                    } catch (_: SocketTimeoutException) {
                        // Retry discovery
                    }
                }

                status("ESP32 not found. Check Wi-Fi connection.")

            } catch (e: Exception) {
                status("Discovery failed: ${e.message}")

            } finally {
                discoverySocket = null
                socket?.close()
            }
        }
    }

    // =========================================
    // MANUAL IP CONNECTION
    // =========================================

    fun connect(ipAddress: String) {
        disconnect()
        connectToIp(ipAddress)
    }

    private fun connectToIp(ipAddress: String) {

        val url = "ws://$ipAddress:81/"

        status("Connecting to ESP32...")

        val request = Request.Builder()
            .url(url)
            .build()

        val newSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {

                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response
                ) {
                    this@CarWebSocket.webSocket = webSocket

                    connected = true
                    status("Connected")

                    startHeartbeat()
                }

                override fun onMessage(
                    webSocket: WebSocket,
                    text: String
                ) {
                    if (text == "PONG") {
                        // Heartbeat acknowledged
                    }
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String
                ) {
                    if (this@CarWebSocket.webSocket === webSocket) {
                        connected = false
                        this@CarWebSocket.webSocket = null

                        stopHeartbeat()
                        status("Disconnected")
                    }
                }

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?
                ) {
                    if (this@CarWebSocket.webSocket === webSocket) {
                        connected = false
                        this@CarWebSocket.webSocket = null

                        stopHeartbeat()
                        status("Connection failed: ${t.message}")
                    }
                }
            }
        )

        webSocket = newSocket
    }

    // =========================================
    // HEARTBEAT
    // =========================================

    private fun startHeartbeat() {

        stopHeartbeat()

        heartbeatTask = scheduler.scheduleAtFixedRate(
            {
                if (connected) {
                    webSocket?.send("PING")
                }
            },
            0,
            300,
            TimeUnit.MILLISECONDS
        )
    }

    private fun stopHeartbeat() {
        heartbeatTask?.cancel(false)
        heartbeatTask = null
    }

    // =========================================
    // STEERING
    // =========================================

    fun sendSteering(angle: Float) {

        if (!connected) return

        val safeAngle = angle.toInt().coerceIn(-540, 540)

        webSocket?.send("S:$safeAngle")
    }

    // =========================================
    // THROTTLE: FORWARD AND REVERSE
    // =========================================

    fun sendThrottle(value: Float) {

        if (!connected) return

        // Negative = Reverse
        // Zero = Stop
        // Positive = Forward

        val safeValue = value.toInt().coerceIn(-100, 100)

        webSocket?.send("T:$safeValue")
    }

    // =========================================
    // BRAKE
    // =========================================

    fun brake() {

        if (!connected) return

        webSocket?.send("BRAKE")
    }

    fun isConnected(): Boolean = connected

    // =========================================
    // DISCONNECT
    // =========================================

    fun disconnect() {

        // Send brake before closing the connection
        webSocket?.send("BRAKE")

        connected = false

        discoverySocket?.close()
        discoverySocket = null

        stopHeartbeat()

        webSocket?.close(1000, "Controller disconnected")
        webSocket = null

        status("Disconnected")
    }

    // =========================================
    // CLEANUP
    // =========================================

    fun shutdown() {

        disconnect()

        discoveryExecutor.shutdownNow()
        scheduler.shutdownNow()

        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }
}
