package com.example.data.system

import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

sealed interface VncConnectionState {
    data object Disconnected : VncConnectionState
    data class Connecting(val target: String) : VncConnectionState
    data class Connected(
        val serverName: String,
        val width: Int,
        val height: Int,
        val fpsEstimate: Int
    ) : VncConnectionState
    data class Error(val messageAr: String) : VncConnectionState
}

/**
 * Real RFB 3.3 / 3.8 TCP VNC client for rendering live QEMU/Windows framebuffers
 * and forwarding real pointer + keyboard events back to the running VM.
 */
class VncClient {
    private var socket: Socket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null
    private var readJob: Job? = null
    private val writeLock = Any()

    private var framebufferBitmap: Bitmap? = null
    private var width: Int = 0
    private var height: Int = 0
    private var lastHost: String = "127.0.0.1"
    private var lastPort: Int = 5900
    private val bitmapLock = Any()
    @Volatile private var lastFrameReceivedMs: Long = 0L

    private val _state = MutableStateFlow<VncConnectionState>(VncConnectionState.Disconnected)
    val state: StateFlow<VncConnectionState> = _state.asStateFlow()

    private val _frameVersion = MutableStateFlow(0L)
    val frameVersion: StateFlow<Long> = _frameVersion.asStateFlow()

    val currentBitmap: Bitmap? get() = synchronized(bitmapLock) { framebufferBitmap }

    fun connect(scope: CoroutineScope, host: String, port: Int) {
        disconnect()
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        val safePort = port.coerceIn(1, 65535)
        lastHost = cleanHost
        lastPort = safePort
        _state.value = VncConnectionState.Connecting("$cleanHost:$safePort")

        readJob = scope.launch(Dispatchers.IO) {
            try {
                val sock = Socket()
                sock.tcpNoDelay = true
                sock.receiveBufferSize = 512 * 1024
                sock.soTimeout = 10000
                sock.connect(InetSocketAddress(cleanHost, safePort), 3500)
                socket = sock

                val dis = DataInputStream(BufferedInputStream(sock.getInputStream(), 131072))
                val dos = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 16384))
                input = dis
                output = dos

                // 1) ProtocolVersion handshake (12 bytes ASCII: "RFB 003.008\n")
                val serverVerBytes = ByteArray(12)
                dis.readFully(serverVerBytes)
                val serverVer = String(serverVerBytes, StandardCharsets.US_ASCII)
                if (!serverVer.startsWith("RFB ")) {
                    throw IllegalStateException("الخادم لا يتحدث بروتوكول VNC/RFB")
                }
                val isRfb38 = serverVer.contains("003.008") || serverVer.contains("003.007")
                val clientVer = if (isRfb38) "RFB 003.008\n" else "RFB 003.003\n"
                dos.write(clientVer.toByteArray(StandardCharsets.US_ASCII))
                dos.flush()

                // 2) Security handshake (supports SecurityType None = 1)
                if (isRfb38) {
                    val count = dis.readUnsignedByte()
                    if (count == 0) {
                        val reasonLen = dis.readInt().coerceIn(0, 1024)
                        val reasonBytes = ByteArray(reasonLen)
                        dis.readFully(reasonBytes)
                        throw IllegalStateException(String(reasonBytes, StandardCharsets.UTF_8))
                    }
                    val types = ByteArray(count)
                    dis.readFully(types)
                    val hasNone = types.any { it.toInt() == 1 }
                    if (!hasNone) {
                        throw IllegalStateException("الخادم يطلب كلمة مرور VNC — شغّل QEMU بدون كلمة مرور محلية (-vnc 127.0.0.1:0)")
                    }
                    dos.writeByte(1)
                    dos.flush()
                    if (serverVer.contains("003.008")) {
                        val secResult = dis.readInt()
                        if (secResult != 0) {
                            throw IllegalStateException("فشل التوثيق مع خادم VNC")
                        }
                    }
                } else {
                    val secType = dis.readInt()
                    if (secType == 0) {
                        throw IllegalStateException("رفض خادم VNC الاتصال")
                    }
                    if (secType != 1) {
                        throw IllegalStateException("نوع حماية VNC غير مدعوم (المطلوب None)")
                    }
                }

                // 3) ClientInit (shared = 1)
                dos.writeByte(1)
                dos.flush()

                // 4) ServerInit
                val fbWidth = dis.readUnsignedShort()
                val fbHeight = dis.readUnsignedShort()
                val pixelFormatSkip = ByteArray(16)
                dis.readFully(pixelFormatSkip)
                val nameLen = dis.readInt().coerceIn(0, 512)
                val nameBytes = ByteArray(nameLen)
                dis.readFully(nameBytes)
                val serverName = String(nameBytes, StandardCharsets.UTF_8).ifBlank { "QEMU Windows" }

                if (fbWidth <= 0 || fbHeight <= 0 || fbWidth > 4096 || fbHeight > 4096) {
                    throw IllegalStateException("أبعاد شاشة غير صالحة من خادم VNC: ${fbWidth}x$fbHeight")
                }

                synchronized(bitmapLock) {
                    width = fbWidth
                    height = fbHeight
                    framebufferBitmap = Bitmap.createBitmap(fbWidth, fbHeight, Bitmap.Config.ARGB_8888)
                }

                // 5) Request 32-bit TrueColor little-endian RGBX pixel format
                synchronized(writeLock) {
                    dos.writeByte(0) // SetPixelFormat
                    dos.writeByte(0); dos.writeByte(0); dos.writeByte(0) // padding
                    dos.writeByte(32) // bits-per-pixel
                    dos.writeByte(24) // depth
                    dos.writeByte(0)  // big-endian flag (false = LE)
                    dos.writeByte(1)  // true-color flag
                    dos.writeShort(255) // red-max
                    dos.writeShort(255) // green-max
                    dos.writeShort(255) // blue-max
                    dos.writeByte(16) // red-shift
                    dos.writeByte(8)  // green-shift
                    dos.writeByte(0)  // blue-shift
                    dos.writeByte(0); dos.writeByte(0); dos.writeByte(0) // padding
                    dos.flush()

                    // 6) SetEncodings -> Raw (0) + DesktopSize (-223)
                    dos.writeByte(2)
                    dos.writeByte(0)
                    dos.writeShort(2)
                    dos.writeInt(0)    // Raw encoding
                    dos.writeInt(-223) // DesktopSize pseudo-encoding
                    dos.flush()
                }

                // Finite read timeout prevents permanent deadlock if HyperOS pauses/freezes a background socket
                sock.soTimeout = 12_000
                _state.value = VncConnectionState.Connected(serverName, fbWidth, fbHeight, 0)
                lastFrameReceivedMs = System.currentTimeMillis()

                // Request first full framebuffer
                requestUpdate(incremental = false)

                var rectPixels = IntArray(fbWidth * fbHeight)
                var rawBuffer = ByteArray(fbWidth * 4)
                var framesSinceTick = 0
                var lastTick = System.currentTimeMillis()
                var lastEmitMs = 0L

                while (isActive && !sock.isClosed) {
                    val msgType = try {
                        dis.readUnsignedByte()
                    } catch (_: java.net.SocketTimeoutException) {
                        // Static screen or stalled socket: ask QEMU for a full redraw to verify liveness
                        if (!requestUpdate(incremental = false)) {
                            throw java.io.IOException("انقطع الاتصال بالخادم — جارٍ إعادة المحاولة")
                        }
                        continue
                    }
                    when (msgType) {
                        0 -> {
                            // FramebufferUpdate
                            dis.readUnsignedByte() // padding
                            val rectCount = dis.readUnsignedShort()
                            if (synchronized(bitmapLock) { framebufferBitmap == null }) break

                            var resized = false
                            var drewAny = false
                            for (r in 0 until rectCount) {
                                val rx = dis.readUnsignedShort()
                                val ry = dis.readUnsignedShort()
                                val rw = dis.readUnsignedShort()
                                val rh = dis.readUnsignedShort()
                                val encoding = dis.readInt()

                                when {
                                    encoding == -223 -> {
                                        if (rw in 1..4096 && rh in 1..4096) {
                                            synchronized(bitmapLock) {
                                                width = rw
                                                height = rh
                                                framebufferBitmap = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                                            }
                                            if (rw * rh > rectPixels.size) rectPixels = IntArray(rw * rh)
                                            if (rw * 4 > rawBuffer.size) rawBuffer = ByteArray(rw * 4)
                                            val cur = _state.value
                                            if (cur is VncConnectionState.Connected) {
                                                _state.value = cur.copy(width = rw, height = rh)
                                            }
                                            resized = true
                                        }
                                    }

                                    encoding == 0 && rw > 0 && rh > 0 -> {
                                        val totalPixels = rw.toLong() * rh.toLong()
                                        val neededBytes = rw * 4
                                        if (neededBytes > rawBuffer.size) rawBuffer = ByteArray(neededBytes)

                                        val inBounds = rx in 0 until width && ry in 0 until height
                                        if (inBounds && totalPixels <= 4096L * 4096L) {
                                            val copyW = rw.coerceAtMost(width - rx)
                                            val copyH = rh.coerceAtMost(height - ry)
                                            val batchCount = copyW * copyH
                                            if (batchCount > rectPixels.size) rectPixels = IntArray(batchCount)

                                            // Decode entire rectangle into reusable IntArray, then upload in ONE JNI call
                                            var outIdx = 0
                                            for (row in 0 until rh) {
                                                dis.readFully(rawBuffer, 0, neededBytes)
                                                if (row < copyH) {
                                                    var bi = 0
                                                    for (col in 0 until copyW) {
                                                        val b = rawBuffer[bi].toInt() and 0xFF
                                                        val g = rawBuffer[bi + 1].toInt() and 0xFF
                                                        val red = rawBuffer[bi + 2].toInt() and 0xFF
                                                        rectPixels[outIdx++] = (0xFF shl 24) or (red shl 16) or (g shl 8) or b
                                                        bi += 4
                                                    }
                                                }
                                            }
                                            synchronized(bitmapLock) {
                                                framebufferBitmap?.setPixels(rectPixels, 0, copyW, rx, ry, copyW, copyH)
                                            }
                                            drewAny = true
                                        } else {
                                            // Drain out-of-bounds rectangle cleanly to keep stream aligned
                                            repeat(rh) { dis.readFully(rawBuffer, 0, neededBytes) }
                                        }
                                    }

                                    else -> {
                                        break
                                    }
                                }
                            }

                            framesSinceTick++
                            val now = System.currentTimeMillis()
                            lastFrameReceivedMs = now
                            if (now - lastTick >= 1000L) {
                                val current = _state.value
                                if (current is VncConnectionState.Connected) {
                                    _state.value = current.copy(fpsEstimate = framesSinceTick)
                                }
                                framesSinceTick = 0
                                lastTick = now
                            }

                            // Pace UI invalidations to ~24 FPS (always emit immediately on resize)
                            if (resized || (drewAny && now - lastEmitMs >= 42L) || lastEmitMs == 0L) {
                                lastEmitMs = now
                                _frameVersion.value = _frameVersion.value + 1L
                            }

                            if (!requestUpdate(incremental = !resized)) {
                                throw java.io.IOException("انقطع الاتصال بخادم VNC")
                            }
                        }

                        2 -> {
                            // Bell (ignore)
                        }

                        3 -> {
                            // ServerCutText (skip)
                            dis.readByte(); dis.readByte(); dis.readByte()
                            val len = dis.readInt().coerceAtLeast(0)
                            if (len > 0) dis.skipBytes(len)
                        }

                        else -> {
                            // Unknown message
                        }
                    }
                }
            } catch (e: Exception) {
                if (_state.value !is VncConnectionState.Disconnected) {
                    val raw = e.message.orEmpty()
                    val friendlyMsg = when {
                        e is java.net.ConnectException || raw.contains("ECONNREFUSED", ignoreCase = true) ->
                            "محرك QEMU لا يعمل على المنفذ $safePort بعد — اضغط «تشغيل Windows مباشرة» وتأكد من انتهاء تثبيت الحزم في Termux دون أخطاء."
                        e is java.net.SocketTimeoutException || raw.contains("timed out", ignoreCase = true) ->
                            "انتهت مهلة الاتصال بالمنفذ $safePort — تأكد أن QEMU ما زال يعمل في Termux."
                        else -> raw.takeIf { it.isNotBlank() }
                            ?: "تعذر الاتصال بخادم QEMU/VNC على $cleanHost:$safePort"
                    }
                    _state.value = VncConnectionState.Error(friendlyMsg)
                }
            }
        }
    }

    /**
     * Called on ON_RESUME after switching back from another app:
     * forces a full non-incremental framebuffer refresh and verifies QEMU actually replies;
     * if no frame arrives within 1.2s (half-open/zombie socket on HyperOS), reconnects cleanly.
     */
    fun refreshOrReconnect(scope: CoroutineScope, host: String, port: Int) {
        val cleanHost = host.trim().ifBlank { lastHost }
        val safePort = port.coerceIn(1, 65535)
        val currentState = _state.value
        val activeSock = socket

        if (currentState is VncConnectionState.Connected &&
            activeSock != null &&
            activeSock.isConnected &&
            !activeSock.isClosed
        ) {
            scope.launch(Dispatchers.IO) {
                val beforeMs = lastFrameReceivedMs
                val ok = requestUpdate(incremental = false)
                if (!ok) {
                    connect(scope, cleanHost, safePort)
                    return@launch
                }
                delay(1200L)
                // If no frame arrived after full redraw request, socket stalled in background -> reconnect
                if (lastFrameReceivedMs == beforeMs && _state.value is VncConnectionState.Connected) {
                    connect(scope, cleanHost, safePort)
                }
            }
        } else if (currentState !is VncConnectionState.Connecting) {
            connect(scope, cleanHost, safePort)
        }
    }

    private fun requestUpdate(incremental: Boolean): Boolean {
        val dos = output ?: return false
        return runCatching {
            synchronized(writeLock) {
                dos.writeByte(3) // FramebufferUpdateRequest
                dos.writeByte(if (incremental) 1 else 0)
                dos.writeShort(0)
                dos.writeShort(0)
                dos.writeShort(width)
                dos.writeShort(height)
                dos.flush()
            }
            true
        }.getOrDefault(false)
    }

    suspend fun sendPointer(x: Int, y: Int, buttonMask: Int) = withContext(Dispatchers.IO) {
        val dos = output ?: return@withContext
        val cx = x.coerceIn(0, (width - 1).coerceAtLeast(0))
        val cy = y.coerceIn(0, (height - 1).coerceAtLeast(0))
        runCatching {
            synchronized(writeLock) {
                dos.writeByte(5) // PointerEvent
                dos.writeByte(buttonMask)
                dos.writeShort(cx)
                dos.writeShort(cy)
                dos.flush()
            }
        }
    }

    suspend fun sendKey(keysym: Int, down: Boolean) = withContext(Dispatchers.IO) {
        val dos = output ?: return@withContext
        runCatching {
            synchronized(writeLock) {
                dos.writeByte(4) // KeyEvent
                dos.writeByte(if (down) 1 else 0)
                dos.writeShort(0)
                dos.writeInt(keysym)
                dos.flush()
            }
        }
    }

    suspend fun sendKeyTap(keysym: Int, holdMs: Long = 200L) {
        sendKey(keysym, true)
        delay(holdMs)
        sendKey(keysym, false)
    }

    suspend fun sendCtrlAltDel() {
        sendKey(0xFFE3, true)  // Left Ctrl
        sendKey(0xFFE9, true)  // Left Alt
        sendKey(0xFFFF, true)  // Delete
        delay(220L)
        sendKey(0xFFFF, false)
        sendKey(0xFFE9, false)
        sendKey(0xFFE3, false)
    }

    fun disconnect() {
        val prev = readJob
        readJob = null
        prev?.cancel()
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
        _state.value = VncConnectionState.Disconnected
    }
}
