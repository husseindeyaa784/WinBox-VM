package com.example.data.system

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.data.model.HostHardwareInfo
import com.example.data.model.IsoFileInfo
import com.example.data.model.VncProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

class HostHardwareInspector(private val context: Context) {

    fun inspect(): HostHardwareInfo {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val totalRamMb = memoryInfo.totalMem / (1024L * 1024L)
        val availRamMb = memoryInfo.availMem / (1024L * 1024L)

        val dataDir = Environment.getDataDirectory()
        val statFs = StatFs(dataDir.path)
        val totalStorageGb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)
        val availStorageGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)

        val abis = Build.SUPPORTED_ABIS.toList()
        val primaryAbi = abis.firstOrNull() ?: "unknown"
        val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

        val kvmFile = File("/dev/kvm")
        val kvmPresent = runCatching { kvmFile.exists() }.getOrDefault(false)
        val kvmAccessible = kvmPresent && runCatching { kvmFile.canRead() && kvmFile.canWrite() }.getOrDefault(false)

        return HostHardwareInfo(
            deviceModel = Build.MODEL.ifBlank { "Android Device" },
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            androidVersion = Build.VERSION.RELEASE ?: "?",
            sdkInt = Build.VERSION.SDK_INT,
            supportedAbis = abis,
            primaryAbi = primaryAbi,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            totalStorageGb = totalStorageGb,
            availableStorageGb = availStorageGb,
            kvmDevicePresent = kvmPresent,
            kvmAccessible = kvmAccessible,
            is64Bit = is64Bit,
            lowMemory = memoryInfo.lowMemory
        )
    }

    suspend fun queryDocumentInfo(uri: Uri): IsoFileInfo? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        cursor.getString(nameIdx)
                    } else {
                        uri.lastPathSegment ?: "windows.iso"
                    }
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        cursor.getLong(sizeIdx)
                    } else {
                        0L
                    }
                    IsoFileInfo(uriString = uri.toString(), displayName = name, sizeBytes = size)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    suspend fun probeVncEndpoint(host: String, port: Int, timeoutMs: Int = 2000): VncProbeResult =
        withContext(Dispatchers.IO) {
            val cleanHost = host.trim().ifBlank { "127.0.0.1" }
            val safePort = port.coerceIn(1, 65535)
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(cleanHost, safePort), timeoutMs)
                }
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                VncProbeResult(
                    host = cleanHost,
                    port = safePort,
                    reachable = true,
                    latencyMs = elapsed,
                    messageAr = "تم الاتصال بخادم VNC/QEMU بنجاح ($elapsed مللي ثانية)"
                )
            } catch (e: Exception) {
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                VncProbeResult(
                    host = cleanHost,
                    port = safePort,
                    reachable = false,
                    latencyMs = elapsed,
                    messageAr = "لا يوجد خادم QEMU/VNC يعمل على $cleanHost:$safePort حالياً"
                )
            }
        }
}
