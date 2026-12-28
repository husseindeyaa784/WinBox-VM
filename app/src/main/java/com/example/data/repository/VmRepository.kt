package com.example.data.repository

import android.content.Context
import com.example.data.local.VirtualMachineDao
import com.example.data.local.VirtualMachineEntity
import com.example.data.local.VmLogDao
import com.example.data.local.VmLogEntity
import com.example.data.local.VmSnapshotDao
import com.example.data.local.VmSnapshotEntity
import com.example.data.model.CpuArch
import com.example.data.model.DiskFormat
import com.example.data.model.DisplayDriver
import com.example.data.model.NetworkAdapter
import com.example.data.model.OsPreset
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController
import com.example.data.model.VmStatus
import com.example.data.system.HostHardwareInspector
import com.example.data.system.QemuCommandBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class VmRepository(
    private val context: Context,
    private val vmDao: VirtualMachineDao,
    private val snapshotDao: VmSnapshotDao,
    private val logDao: VmLogDao,
    private val hardwareInspector: HostHardwareInspector
) {
    val allVms: Flow<List<VirtualMachineEntity>> = vmDao.observeAll()
    val allSnapshots: Flow<List<VmSnapshotEntity>> = snapshotDao.observeAll()
    val recentLogs: Flow<List<VmLogEntity>> = logDao.observeRecent()

    fun observeVm(id: Long): Flow<VirtualMachineEntity?> = vmDao.observeById(id)
    fun observeSnapshotsForVm(vmId: Long): Flow<List<VmSnapshotEntity>> = snapshotDao.observeForVm(vmId)

    private fun vmStorageDir(): File {
        val dir = File(context.filesDir, "vms")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun sanitizeFileSlug(raw: String): String {
        val cleaned = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return cleaned.ifBlank { "win_vm" }.take(28)
    }

    private suspend fun writeVmDescriptor(vm: VirtualMachineEntity) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(vmStorageDir(), "${File(vm.diskPath).nameWithoutExtension}.vmbox.txt")
            val content = buildString {
                appendLine("# WinBox VM Configuration Descriptor")
                appendLine("name=${vm.name}")
                appendLine("os=${vm.osPresetKey}")
                appendLine("arch=${vm.archKey}")
                appendLine("ram_mb=${vm.ramMb}")
                appendLine("cpu_cores=${vm.cpuCores}")
                appendLine("disk_gb=${vm.diskSizeGb}")
                appendLine("disk_format=${vm.diskFormatKey}")
                appendLine("iso_name=${vm.isoName ?: ""}")
                appendLine("vnc=${vm.vncHost}:${vm.vncPort}")
                appendLine()
                appendLine("# Disk image creation")
                appendLine(QemuCommandBuilder.buildCreateDiskCommand(vm))
                appendLine()
                appendLine("# QEMU launch command")
                appendLine(QemuCommandBuilder.buildCommand(vm))
            }
            file.writeText(content)
        }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (vmDao.count() > 0) return@withContext
        val host = hardwareInspector.inspect()
        val maxRam = host.recommendedMaxVmRamMb
        val win11Ram = minOf(4096, maxRam).coerceAtLeast(1024)
        val win10Ram = minOf(2048, maxRam).coerceAtLeast(1024)
        val win11Cores = minOf(4, host.cpuCores).coerceAtLeast(1)
        val win10Cores = minOf(2, host.cpuCores).coerceAtLeast(1)

        val win11Disk = File(vmStorageDir(), "windows_11_arm64.qcow2").absolutePath
        val win10Disk = File(vmStorageDir(), "windows_10_pro.vdi").absolutePath

        val win11 = VirtualMachineEntity(
            name = "Windows 11 64-bit (Official/Custom)",
            osPresetKey = OsPreset.WIN_11_ARM.name,
            archKey = CpuArch.X86_64.name,
            ramMb = win11Ram,
            cpuCores = win11Cores,
            diskSizeGb = 64,
            diskFormatKey = DiskFormat.QCOW2.name,
            displayDriverKey = DisplayDriver.VGA_STD.name,
            networkAdapterKey = NetworkAdapter.E1000E.name,
            storageControllerKey = StorageController.NVME.name,
            performanceProfileKey = PerformanceProfile.HIGH_PERF.name,
            enableAudio = true,
            enableTpm = true,
            enableKvm = host.kvmAccessible,
            enableUefi = true,
            vncHost = "127.0.0.1",
            vncPort = 5900,
            diskPath = win11Disk,
            statusKey = VmStatus.STOPPED.name,
            notes = "جاهز لنسخ Windows 11 64-bit الرسمية (مع UEFI + TPM 2.0) والمعدلة (مثل Tiny11/Atlas)."
        )

        val win10 = VirtualMachineEntity(
            name = "Windows 10 Pro x64",
            osPresetKey = OsPreset.WIN_10_X64.name,
            archKey = CpuArch.X86_64.name,
            ramMb = win10Ram,
            cpuCores = win10Cores,
            diskSizeGb = 48,
            diskFormatKey = DiskFormat.QCOW2.name,
            displayDriverKey = DisplayDriver.VGA_STD.name,
            networkAdapterKey = NetworkAdapter.E1000E.name,
            storageControllerKey = StorageController.AHCI_SATA.name,
            performanceProfileKey = PerformanceProfile.HIGH_PERF.name,
            enableAudio = true,
            enableTpm = false,
            enableKvm = false,
            enableUefi = true,
            vncHost = "127.0.0.1",
            vncPort = 5901,
            diskPath = win10Disk,
            statusKey = VmStatus.STOPPED.name,
            notes = "متوافق مع نسخ Windows 10 64-bit الرسمية والمعدلة بدون الحاجة لتعريفات خارجية."
        )

        val id1 = vmDao.insert(win11)
        val id2 = vmDao.insert(win10)
        writeVmDescriptor(win11.copy(id = id1))
        writeVmDescriptor(win10.copy(id = id2))

        snapshotDao.insert(
            VmSnapshotEntity(
                vmId = id1,
                vmName = win11.name,
                title = "الحالة الأساسية النظيفة",
                description = "إعدادات أولية مخصصة بناءً على موارد الجهاز الفعلية",
                ramMb = win11.ramMb,
                cpuCores = win11.cpuCores,
                diskSizeGb = win11.diskSizeGb,
                statusAtCapture = VmStatus.STOPPED.name
            )
        )

        logDao.insert(
            VmLogEntity(
                vmId = null,
                level = "INFO",
                messageAr = "تم فحص الجهاز: ${host.manufacturer} ${host.deviceModel} (${host.primaryAbi})، ${host.cpuCores} أنوية، ذاكرة متاحة ${host.availableRamMb} MB"
            )
        )
    }

    suspend fun createVm(
        name: String,
        osPreset: OsPreset,
        arch: CpuArch,
        ramMb: Int,
        cpuCores: Int,
        diskSizeGb: Int,
        diskFormat: DiskFormat,
        displayDriver: DisplayDriver,
        networkAdapter: NetworkAdapter,
        storageController: StorageController = StorageController.AHCI_SATA,
        performanceProfile: PerformanceProfile = PerformanceProfile.HIGH_PERF,
        enableAudio: Boolean,
        enableTpm: Boolean,
        enableKvm: Boolean,
        enableUefi: Boolean,
        isoUri: String?,
        isoName: String?,
        isoSizeBytes: Long,
        vncPort: Int,
        notes: String
    ): Long {
        val slug = "${sanitizeFileSlug(name)}_${System.currentTimeMillis() % 10000}"
        val diskPath = File(vmStorageDir(), "$slug.${diskFormat.extension}").absolutePath
        val entity = VirtualMachineEntity(
            name = name.trim().ifBlank { osPreset.displayName },
            osPresetKey = osPreset.name,
            archKey = arch.name,
            ramMb = ramMb,
            cpuCores = cpuCores,
            diskSizeGb = diskSizeGb,
            diskFormatKey = diskFormat.name,
            displayDriverKey = displayDriver.name,
            networkAdapterKey = networkAdapter.name,
            storageControllerKey = storageController.name,
            performanceProfileKey = performanceProfile.name,
            enableAudio = enableAudio,
            enableTpm = enableTpm,
            enableKvm = enableKvm,
            enableUefi = enableUefi,
            isoUri = isoUri,
            isoName = isoName,
            isoSizeBytes = isoSizeBytes,
            vncHost = "127.0.0.1",
            vncPort = vncPort,
            diskPath = diskPath,
            statusKey = VmStatus.STOPPED.name,
            notes = notes.trim()
        )
        val newId = vmDao.insert(entity)
        writeVmDescriptor(entity.copy(id = newId))
        logDao.insert(
            VmLogEntity(
                vmId = newId,
                level = "OK",
                messageAr = "تم إنشاء الجهاز الافتراضي \"${entity.name}\" (${ramMb} MB RAM، ${cpuCores} vCPU، ${diskSizeGb} GB)"
            )
        )
        return newId
    }

    suspend fun updateVm(entity: VirtualMachineEntity) {
        vmDao.update(entity)
        writeVmDescriptor(entity)
        logDao.insert(
            VmLogEntity(
                vmId = entity.id,
                level = "INFO",
                messageAr = "تم تحديث إعدادات \"${entity.name}\""
            )
        )
    }

    suspend fun setVmStatus(vm: VirtualMachineEntity, newStatus: VmStatus) {
        val launchTime = if (newStatus == VmStatus.RUNNING) System.currentTimeMillis() else vm.lastLaunchedAt
        vmDao.updateStatus(vm.id, newStatus.name, launchTime)
        val actionText = when (newStatus) {
            VmStatus.RUNNING -> "تشغيل"
            VmStatus.PAUSED -> "إيقاف مؤقت لـ"
            VmStatus.STOPPED -> "إيقاف تشغيل"
        }
        logDao.insert(
            VmLogEntity(
                vmId = vm.id,
                level = if (newStatus == VmStatus.RUNNING) "OK" else "INFO",
                messageAr = "تم $actionText الجهاز \"${vm.name}\""
            )
        )
    }

    suspend fun addUptime(vmId: Long, deltaSeconds: Long) {
        if (deltaSeconds > 0) vmDao.addUptime(vmId, deltaSeconds)
    }

    suspend fun cloneVm(source: VirtualMachineEntity): Long {
        val cloneName = "${source.name} (نسخة)"
        val slug = "${sanitizeFileSlug(source.name)}_clone_${System.currentTimeMillis() % 10000}"
        val diskFormat = DiskFormat.fromKey(source.diskFormatKey)
        val diskPath = File(vmStorageDir(), "$slug.${diskFormat.extension}").absolutePath
        val cloned = source.copy(
            id = 0L,
            name = cloneName,
            diskPath = diskPath,
            statusKey = VmStatus.STOPPED.name,
            vncPort = (source.vncPort + 1).coerceAtMost(5999),
            totalUptimeSeconds = 0L,
            createdAt = System.currentTimeMillis(),
            lastLaunchedAt = null
        )
        val id = vmDao.insert(cloned)
        writeVmDescriptor(cloned.copy(id = id))
        logDao.insert(
            VmLogEntity(
                vmId = id,
                level = "OK",
                messageAr = "تم نسخ الجهاز \"${source.name}\" إلى \"$cloneName\""
            )
        )
        return id
    }

    suspend fun deleteVm(vm: VirtualMachineEntity) {
        withContext(Dispatchers.IO) {
            runCatching {
                File(vmStorageDir(), "${File(vm.diskPath).nameWithoutExtension}.vmbox.txt").delete()
            }
        }
        vmDao.delete(vm)
        logDao.insert(
            VmLogEntity(
                vmId = null,
                level = "WARN",
                messageAr = "تم حذف الجهاز \"${vm.name}\" وكافة لقطاته"
            )
        )
    }

    suspend fun takeSnapshot(vm: VirtualMachineEntity, title: String, description: String) {
        snapshotDao.insert(
            VmSnapshotEntity(
                vmId = vm.id,
                vmName = vm.name,
                title = title.trim().ifBlank { "لقطة سريعة" },
                description = description.trim().ifBlank { "تم حفظ حالة الموارد الحالية" },
                ramMb = vm.ramMb,
                cpuCores = vm.cpuCores,
                diskSizeGb = vm.diskSizeGb,
                statusAtCapture = vm.statusKey
            )
        )
        logDao.insert(
            VmLogEntity(
                vmId = vm.id,
                level = "OK",
                messageAr = "تم حفظ لقطة \"$title\" للجهاز \"${vm.name}\""
            )
        )
    }

    suspend fun restoreSnapshot(snapshot: VmSnapshotEntity) {
        val vm = vmDao.getById(snapshot.vmId) ?: return
        val restored = vm.copy(
            ramMb = snapshot.ramMb,
            cpuCores = snapshot.cpuCores,
            diskSizeGb = snapshot.diskSizeGb,
            statusKey = snapshot.statusAtCapture
        )
        vmDao.update(restored)
        writeVmDescriptor(restored)
        logDao.insert(
            VmLogEntity(
                vmId = vm.id,
                level = "INFO",
                messageAr = "تمت استعادة اللقطة \"${snapshot.title}\" على \"${vm.name}\""
            )
        )
    }

    suspend fun deleteSnapshot(snapshot: VmSnapshotEntity) {
        snapshotDao.delete(snapshot)
    }

    suspend fun clearLogs() {
        logDao.clearAll()
    }

    fun getVmConfigDirectorySizeBytes(): Long {
        return vmStorageDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
