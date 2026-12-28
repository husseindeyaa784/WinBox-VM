package com.example.data.system

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.CpuArch
import com.example.data.model.OsPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

data class IsoInspectionResult(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val isValidIso9660: Boolean,
    val isBootableElTorito: Boolean,
    val supportsUefiBoot: Boolean,
    val supportsBiosBoot: Boolean,
    val isOfficialMicrosoftHint: Boolean,
    val isCustomModifiedHint: Boolean,
    val is64BitDetected: Boolean,
    val requiresTpmBypassOption: Boolean,
    val volumeId: String,
    val systemId: String,
    val publisherId: String,
    val bootSystemId: String,
    val hasUdfBridgeHint: Boolean,
    val detectedPreset: OsPreset,
    val detectedArch: CpuArch,
    val statusSummaryAr: String
)

object IsoInspector {
    private const val SECTOR_SIZE = 2048L

    suspend fun inspect(context: Context, uri: Uri): IsoInspectionResult = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment ?: "windows.iso"
        var sizeBytes = 0L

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
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        var isIso9660 = false
        var isBootable = false
        var supportsUefi = false
        var supportsBios = false
        var volumeId = ""
        var systemId = ""
        var publisherId = ""
        var bootSystemId = ""
        var hasUdfHint = false
        var bootCatalogSector = -1L

        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (sizeBytes <= 0L && pfd.statSize > 0L) {
                    sizeBytes = pfd.statSize
                }
                FileInputStream(pfd.fileDescriptor).channel.use { channel ->
                    val sectorBuf = ByteBuffer.allocate(SECTOR_SIZE.toInt())

                    // Scan ISO 9660 Volume Descriptors starting at sector 16
                    for (sector in 16L..24L) {
                        val offset = sector * SECTOR_SIZE
                        if (sizeBytes > 0L && offset + SECTOR_SIZE > sizeBytes) break

                        sectorBuf.clear()
                        val read = channel.read(sectorBuf, offset)
                        if (read < 128) break
                        val bytes = sectorBuf.array()
                        val typeCode = bytes[0].toInt() and 0xFF
                        val ident = String(bytes, 1, 5, StandardCharsets.US_ASCII)

                        if (ident == "CD001") {
                            when (typeCode) {
                                1 -> {
                                    isIso9660 = true
                                    systemId = String(bytes, 8, 32, StandardCharsets.US_ASCII).trim()
                                    volumeId = String(bytes, 40, 32, StandardCharsets.US_ASCII).trim()
                                    publisherId = String(bytes, 318, 128, StandardCharsets.US_ASCII)
                                        .replace("\u0000", "")
                                        .trim()
                                }
                                0 -> {
                                    val bootSys = String(bytes, 7, 32, StandardCharsets.US_ASCII)
                                        .replace("\u0000", "")
                                        .trim()
                                    if (bootSys.contains("EL TORITO", ignoreCase = true)) {
                                        isBootable = true
                                        bootSystemId = bootSys
                                        bootCatalogSector = ByteBuffer.wrap(bytes, 71, 4)
                                            .order(ByteOrder.LITTLE_ENDIAN)
                                            .int.toLong() and 0xFFFFFFFFL
                                    }
                                }
                                255 -> break
                            }
                        } else if (ident == "BEA01" || ident == "NSR02" || ident == "NSR03") {
                            hasUdfHint = true
                        }
                    }

                    // Parse El Torito Boot Catalog entries to detect real BIOS (0x00) and UEFI (0xEF) boot support
                    if (bootCatalogSector > 0L) {
                        val catOffset = bootCatalogSector * SECTOR_SIZE
                        if (sizeBytes <= 0L || catOffset + 256L <= sizeBytes) {
                            sectorBuf.clear()
                            val catRead = channel.read(sectorBuf, catOffset)
                            if (catRead >= 96) {
                                val cat = sectorBuf.array()
                                // Validation entry platform ID at offset 1 (0x00=x86, 0xEF=EFI)
                                val valHeader = cat[0].toInt() and 0xFF
                                if (valHeader == 0x01) {
                                    val valPlatform = cat[1].toInt() and 0xFF
                                    if (valPlatform == 0x00) supportsBios = true
                                    if (valPlatform == 0xEF) supportsUefi = true

                                    // Initial/Default entry at offset 32
                                    val initialIndicator = cat[32].toInt() and 0xFF
                                    if (initialIndicator == 0x88) supportsBios = true

                                    // Scan section headers (32-byte entries) for EFI (0xEF) or BIOS (0x00)
                                    var off = 64
                                    while (off + 32 <= catRead && off < 512) {
                                        val indicator = cat[off].toInt() and 0xFF
                                        if (indicator == 0x90 || indicator == 0x91) {
                                            val sectionPlatform = cat[off + 1].toInt() and 0xFF
                                            if (sectionPlatform == 0xEF) supportsUefi = true
                                            if (sectionPlatform == 0x00) supportsBios = true
                                        }
                                        off += 32
                                    }
                                }
                            }
                        }
                    }

                    // Check UDF descriptor sequence (essential for 4GB+ official Windows 10/11 64-bit ISOs)
                    if (!hasUdfHint) {
                        val probeBuf = ByteBuffer.allocate(8)
                        for (sector in 18L..28L) {
                            val offset = sector * SECTOR_SIZE
                            if (sizeBytes > 0L && offset + 8 > sizeBytes) break
                            probeBuf.clear()
                            if (channel.read(probeBuf, offset) == 8) {
                                val sig = String(probeBuf.array(), 1, 5, StandardCharsets.US_ASCII)
                                if (sig == "BEA01" || sig == "NSR02" || sig == "NSR03") {
                                    hasUdfHint = true
                                    break
                                }
                            }
                        }
                    }
                }
            }
        }

        val combinedHint = "$displayName $volumeId $publisherId $systemId".lowercase()

        val isCustomModified = listOf(
            "tiny11", "tiny10", "atlas", "ghost", "spectre", "revios", "revi",
            "superlite", "lite", "mod", "custom", "trimmed", "nano", "kernelos", "foxos"
        ).any { combinedHint.contains(it) }

        val isOfficialMicrosoft = !isCustomModified && listOf(
            "microsoft", "cccoma", "irm_ccsa", "ccom", "win11", "win10",
            "windows 11", "windows 10", "ces_", "cpba_", "j_cc"
        ).any { combinedHint.contains(it) }

        val detectedArch = when {
            combinedHint.contains("arm64") || combinedHint.contains("aarch64") -> CpuArch.ARM64
            combinedHint.contains("x86") && !combinedHint.contains("x86_64") &&
                !combinedHint.contains("x64") && !combinedHint.contains("64bit") -> CpuArch.X86
            else -> CpuArch.X86_64 // Default to 64-bit x86_64 for modern games/apps & official Win 10/11
        }

        val detectedPreset = when {
            combinedHint.contains("win11") || combinedHint.contains("windows 11") ||
                combinedHint.contains("tiny11") || combinedHint.contains("cccoma") -> OsPreset.WIN_11_ARM
            combinedHint.contains("win10") || combinedHint.contains("windows 10") ||
                combinedHint.contains("tiny10") || combinedHint.contains("ltsc") -> OsPreset.WIN_10_X64
            combinedHint.contains("win7") || combinedHint.contains("windows 7") -> OsPreset.WIN_7_SP1
            combinedHint.contains("winxp") || combinedHint.contains("windows xp") -> OsPreset.WIN_XP
            else -> OsPreset.CUSTOM_ISO
        }

        val is64Bit = detectedArch == CpuArch.X86_64 || detectedArch == CpuArch.ARM64
        val requiresTpm = detectedPreset == OsPreset.WIN_11_ARM && isOfficialMicrosoft

        val originLabel = when {
            isOfficialMicrosoft -> "رسمية (Microsoft)"
            isCustomModified -> "معدّلة / مخصصة"
            else -> "مخصصة (Custom ISO)"
        }
        val bootModes = buildList {
            if (supportsUefi) add("UEFI")
            if (supportsBios) add("BIOS")
        }.joinToString(" + ").ifBlank { if (hasUdfHint) "UDF" else "غير محدد" }

        val statusSummary = when {
            (isIso9660 || hasUdfHint) && isBootable ->
                "تم التحقق: نسخة $originLabel (${detectedArch.label}) — إقلاع $bootModes صالح."
            hasUdfHint ->
                "تم رصد ترويسة UDF لنسخة $originLabel (${detectedArch.label}) — جاهز للتمرير إلى QEMU."
            isIso9660 ->
                "صورة ISO صالحة ($originLabel) — وضع إقلاع احتياطي جاهز."
            else ->
                "لم يتم التعرف على ترويسة ISO قياسية (CD001/UDF) — تأكد من سلامة الملف."
        }

        IsoInspectionResult(
            uriString = uri.toString(),
            displayName = displayName,
            sizeBytes = sizeBytes,
            isValidIso9660 = isIso9660 || hasUdfHint,
            isBootableElTorito = isBootable,
            supportsUefiBoot = supportsUefi || (hasUdfHint && is64Bit),
            supportsBiosBoot = supportsBios || !supportsUefi,
            isOfficialMicrosoftHint = isOfficialMicrosoft,
            isCustomModifiedHint = isCustomModified,
            is64BitDetected = is64Bit,
            requiresTpmBypassOption = requiresTpm,
            volumeId = volumeId,
            systemId = systemId,
            publisherId = publisherId,
            bootSystemId = bootSystemId,
            hasUdfBridgeHint = hasUdfHint,
            detectedPreset = detectedPreset,
            detectedArch = detectedArch,
            statusSummaryAr = statusSummary
        )
    }
}
