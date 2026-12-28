package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "virtual_machines")
data class VirtualMachineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val osPresetKey: String,
    val archKey: String,
    val ramMb: Int,
    val cpuCores: Int,
    val diskSizeGb: Int,
    val diskFormatKey: String,
    val displayDriverKey: String,
    val networkAdapterKey: String,
    val storageControllerKey: String = "AHCI_SATA",
    val performanceProfileKey: String = "HIGH_PERF",
    val enableAudio: Boolean = true,
    val enableTpm: Boolean = true,
    val enableKvm: Boolean = false,
    val enableUefi: Boolean = true,
    val isoUri: String? = null,
    val isoName: String? = null,
    val isoSizeBytes: Long = 0L,
    val vncHost: String = "127.0.0.1",
    val vncPort: Int = 5900,
    val diskPath: String,
    val statusKey: String,
    val totalUptimeSeconds: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val lastLaunchedAt: Long? = null
)

@Entity(
    tableName = "vm_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = VirtualMachineEntity::class,
            parentColumns = ["id"],
            childColumns = ["vmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("vmId")]
)
data class VmSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vmId: Long,
    val vmName: String,
    val title: String,
    val description: String,
    val ramMb: Int,
    val cpuCores: Int,
    val diskSizeGb: Int,
    val statusAtCapture: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vm_logs")
data class VmLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val vmId: Long? = null,
    val level: String,
    val messageAr: String,
    val createdAt: Long = System.currentTimeMillis()
)
