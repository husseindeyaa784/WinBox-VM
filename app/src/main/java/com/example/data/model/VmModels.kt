package com.example.data.model

enum class OsPreset(
    val displayName: String,
    val shortName: String,
    val versionTag: String,
    val defaultArch: CpuArch,
    val recommendedRamMb: Int,
    val recommendedCores: Int,
    val recommendedDiskGb: Int,
    val accentHex: Long,
    val descriptionAr: String
) {
    WIN_11_ARM(
        displayName = "Windows 11 Pro",
        shortName = "Win 11",
        versionTag = "24H2 • ARM64",
        defaultArch = CpuArch.ARM64,
        recommendedRamMb = 4096,
        recommendedCores = 4,
        recommendedDiskGb = 64,
        accentHex = 0xFF38BDF8,
        descriptionAr = "أفضل أداء على معالجات أندرويد ARM64 الحديثة"
    ),
    WIN_10_X64(
        displayName = "Windows 10 Pro",
        shortName = "Win 10",
        versionTag = "22H2 • x64",
        defaultArch = CpuArch.X86_64,
        recommendedRamMb = 3072,
        recommendedCores = 2,
        recommendedDiskGb = 48,
        accentHex = 0xFF0EA5E9,
        descriptionAr = "توافق واسع مع تطبيقات سطح المكتب الكلاسيكية"
    ),
    WIN_7_SP1(
        displayName = "Windows 7 SP1",
        shortName = "Win 7",
        versionTag = "Ultimate • x64",
        defaultArch = CpuArch.X86_64,
        recommendedRamMb = 2048,
        recommendedCores = 2,
        recommendedDiskGb = 32,
        accentHex = 0xFF22D3EE,
        descriptionAr = "خفيف وسريع ومناسب للأجهزة متوسطة الموارد"
    ),
    WIN_XP(
        displayName = "Windows XP Pro",
        shortName = "Win XP",
        versionTag = "SP3 • x86",
        defaultArch = CpuArch.X86,
        recommendedRamMb = 512,
        recommendedCores = 1,
        recommendedDiskGb = 12,
        accentHex = 0xFF34D399,
        descriptionAr = "استهلاك منخفض جداً للذاكرة والمعالج"
    ),
    CUSTOM_ISO(
        displayName = "Windows Custom ISO",
        shortName = "Custom",
        versionTag = "ISO • User",
        defaultArch = CpuArch.X86_64,
        recommendedRamMb = 2048,
        recommendedCores = 2,
        recommendedDiskGb = 40,
        accentHex = 0xFFA78BFA,
        descriptionAr = "إعداد مخصص لربط أي صورة ISO خارجية"
    );

    companion object {
        fun fromKey(key: String): OsPreset =
            entries.firstOrNull { it.name == key } ?: WIN_10_X64
    }
}

enum class VmStatus(val labelAr: String) {
    STOPPED("متوقف"),
    RUNNING("قيد التشغيل"),
    PAUSED("متوقف مؤقتاً");

    companion object {
        fun fromKey(key: String): VmStatus =
            entries.firstOrNull { it.name == key } ?: STOPPED
    }
}

enum class CpuArch(val label: String, val qemuBinary: String) {
    ARM64("ARM64 (aarch64)", "qemu-system-aarch64"),
    X86_64("x86_64 (64-bit)", "qemu-system-x86_64"),
    X86("x86 (32-bit)", "qemu-system-i386");

    companion object {
        fun fromKey(key: String): CpuArch =
            entries.firstOrNull { it.name == key } ?: ARM64
    }
}

enum class DiskFormat(val label: String, val extension: String) {
    QCOW2("QCOW2 (ديناميكي)", "qcow2"),
    VDI("VDI (VirtualBox)", "vdi"),
    RAW("RAW (ثابت)", "img");

    companion object {
        fun fromKey(key: String): DiskFormat =
            entries.firstOrNull { it.name == key } ?: QCOW2
    }
}

enum class DisplayDriver(val label: String, val qemuFlag: String) {
    VIRTIO_GPU("VirtIO GPU", "virtio-gpu-pci"),
    RAMFB("RAMFB (ARM)", "ramfb"),
    VGA_STD("Standard VGA", "std"),
    VMWARE_SVGA("VMware SVGA", "vmware");

    companion object {
        fun fromKey(key: String): DisplayDriver =
            entries.firstOrNull { it.name == key } ?: VIRTIO_GPU
    }
}

enum class NetworkAdapter(val label: String, val qemuModel: String) {
    E1000E("Intel e1000e (تلقائي Win 10/11)", "e1000e"),
    E1000("Intel e1000 (كلاسيكي)", "e1000"),
    VIRTIO_NET("VirtIO Net (يتطلب تعريف)", "virtio-net-pci"),
    RTL8139("Realtek RTL8139", "rtl8139"),
    NONE("معطّل (Offline)", "none");

    companion object {
        fun fromKey(key: String): NetworkAdapter =
            entries.firstOrNull { it.name == key } ?: E1000E
    }
}

enum class StorageController(val label: String) {
    AHCI_SATA("SATA / AHCI (متوافق مع الكل)"),
    NVME("NVMe (سريع لـ Win 10/11 64-bit)"),
    IDE("IDE (للنسخ القديمة والمعدلة)"),
    VIRTIO("VirtIO (يتطلب قرص تعريفات)");

    companion object {
        fun fromKey(key: String): StorageController =
            entries.firstOrNull { it.name == key } ?: AHCI_SATA
    }
}

enum class PerformanceProfile(val labelAr: String, val tbSizeMb: Int) {
    HIGH_PERF("أداء عالٍ (برامج وألعاب)", 512),
    BALANCED("متوازن (افتراضي)", 256),
    COMPATIBILITY("توافق أقصى (نسخ معدلة/رسمية)", 128);

    companion object {
        fun fromKey(key: String): PerformanceProfile =
            entries.firstOrNull { it.name == key } ?: HIGH_PERF
    }
}

data class HostHardwareInfo(
    val deviceModel: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val supportedAbis: List<String>,
    val primaryAbi: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val totalStorageGb: Float,
    val availableStorageGb: Float,
    val kvmDevicePresent: Boolean,
    val kvmAccessible: Boolean,
    val is64Bit: Boolean,
    val lowMemory: Boolean
) {
    val usedRamMb: Long get() = (totalRamMb - availableRamMb).coerceAtLeast(0L)
    val ramUsageFraction: Float
        get() = if (totalRamMb > 0) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f

    val usedStorageGb: Float get() = (totalStorageGb - availableStorageGb).coerceAtLeast(0f)
    val storageUsageFraction: Float
        get() = if (totalStorageGb > 0f) (usedStorageGb / totalStorageGb).coerceIn(0f, 1f) else 0f

    val recommendedMaxVmRamMb: Int
        get() = (availableRamMb * 0.65).toInt().coerceAtLeast(512)
}

data class IsoFileInfo(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long
)

data class VncProbeResult(
    val host: String,
    val port: Int,
    val reachable: Boolean,
    val latencyMs: Long,
    val messageAr: String
)

enum class AppTab(val route: String) {
    MACHINES("machines"),
    CREATE("create"),
    SNAPSHOTS("snapshots"),
    HOST("host"),
    SETTINGS("settings")
}
