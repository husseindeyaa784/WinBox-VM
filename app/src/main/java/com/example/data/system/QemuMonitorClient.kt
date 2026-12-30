package com.example.data.system

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

data class QemuSaveResult(
    val success: Boolean,
    val messageAr: String
)

/**
 * Lightweight QEMU Human Monitor (HMP) TCP client bound exclusively to loopback
 * for real live RAM + CPU + disk snapshot saving (`savevm winbox_fast`) so users
 * can skip BIOS/boot screens and resume directly to the Windows desktop in seconds.
 */
object QemuMonitorClient {

    const val FAST_SNAPSHOT_NAME = "winbox_fast"

    fun monitorPortForVncPort(vncPort: Int): Int =
        (vncPort + 100).coerceIn(1024, 65535)

    suspend fun saveFastSnapshot(
        host: String,
        vncPort: Int,
        timeoutMs: Int = 90_000
    ): QemuSaveResult = withContext(Dispatchers.IO) {
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        val monPort = monitorPortForVncPort(vncPort)
        try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.soTimeout = timeoutMs
                socket.connect(InetSocketAddress(cleanHost, monPort), 3_000)

                val input = BufferedInputStream(socket.getInputStream())
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII)

                // Wait for initial "(qemu) " prompt
                readUntilPrompt(input, timeoutMs = 5_000)

                // `savevm` pauses the guest automatically while capturing RAM+state, then resumes
                writer.write("savevm $FAST_SNAPSHOT_NAME\r\n")
                writer.flush()

                val response = readUntilPrompt(input, timeoutMs = timeoutMs)
                val lower = response.lowercase()
                when {
                    lower.contains("does not support snapshots") -> QemuSaveResult(
                        success = false,
                        messageAr = "هذه الجلسة تعمل بقرص قديم (raw). أعد تشغيل QEMU مرة واحدة عبر التطبيق لتفعيل الحفظ الفوري."
                    )
                    lower.contains("error") || lower.contains("failed") -> QemuSaveResult(
                        success = false,
                        messageAr = "تعذر حفظ الحالة السريعة: ${response.lines().firstOrNull { it.isNotBlank() && !it.contains("(qemu)") }?.take(120) ?: "خطأ من QEMU"}"
                    )
                    else -> QemuSaveResult(
                        success = true,
                        messageAr = "تم حفظ سطح المكتب! عند التشغيل القادم سيدخل الويندوز مباشرة في ثوانٍ دون انتظار الإقلاع."
                    )
                }
            }
        } catch (e: java.net.ConnectException) {
            QemuSaveResult(
                success = false,
                messageAr = "منفذ الحفظ السريع ($monPort) غير متاح في هذه الجلسة — أعد تشغيل Windows مرة واحدة من التطبيق لتفعيله."
            )
        } catch (e: Exception) {
            QemuSaveResult(
                success = false,
                messageAr = "تعذر حفظ الحالة الفورية: ${e.message ?: "انتهت المهلة"}"
            )
        }
    }

    /**
     * Gracefully terminates the running QEMU instance bound to [vncPort] via its loopback HMP monitor
     * so switching to another Windows VM never leaves the previous VM occupying the port or RAM.
     */
    suspend fun quitVm(
        host: String,
        vncPort: Int,
        timeoutMs: Int = 5_000
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        val monPort = monitorPortForVncPort(vncPort)
        runCatching {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.soTimeout = timeoutMs
                socket.connect(InetSocketAddress(cleanHost, monPort), 1_500)
                val input = BufferedInputStream(socket.getInputStream())
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII)
                readUntilPrompt(input, timeoutMs = 2_000)
                writer.write("quit\r\n")
                writer.flush()
                true
            }
        }.getOrDefault(false)
    }

    private fun readUntilPrompt(input: BufferedInputStream, timeoutMs: Int): String {
        val sb = StringBuilder()
        val buf = ByteArray(1024)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val read = input.read(buf)
            if (read <= 0) break
            sb.append(String(buf, 0, read, StandardCharsets.UTF_8))
            if (sb.contains("(qemu) ")) break
        }
        return sb.toString()
    }
}
