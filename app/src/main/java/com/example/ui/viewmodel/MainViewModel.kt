package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.VirtualMachineEntity
import com.example.data.local.VmLogEntity
import com.example.data.local.VmSnapshotEntity
import com.example.data.local.WinBoxDatabase
import com.example.data.model.AppTab
import com.example.data.model.CpuArch
import com.example.data.model.DiskFormat
import com.example.data.model.DisplayDriver
import com.example.data.model.HostHardwareInfo
import com.example.data.model.IsoFileInfo
import com.example.data.model.NetworkAdapter
import com.example.data.model.OsPreset
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController
import com.example.data.model.VmStatus
import com.example.data.model.VncProbeResult
import com.example.data.repository.VmRepository
import com.example.data.system.EngineLauncher
import com.example.data.system.HostHardwareInspector
import com.example.data.system.InstalledEngine
import com.example.data.system.IsoInspectionResult
import com.example.data.system.IsoInspector
import com.example.data.system.QemuCommandBuilder
import com.example.data.system.VncClient
import com.example.data.system.VncConnectionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AutoConnectStatus(
    val active: Boolean = false,
    val attempt: Int = 0,
    val maxAttempts: Int = 10,
    val statusTextAr: String = ""
)

data class VmWizardDraft(
    val name: String = "Windows 11 64-bit",
    val osPreset: OsPreset = OsPreset.WIN_11_ARM,
    val arch: CpuArch = CpuArch.X86_64,
    val ramMb: Int = 4096,
    val cpuCores: Int = 4,
    val diskSizeGb: Int = 64,
    val diskFormat: DiskFormat = DiskFormat.QCOW2,
    val displayDriver: DisplayDriver = DisplayDriver.VGA_STD,
    val networkAdapter: NetworkAdapter = NetworkAdapter.E1000E,
    val storageController: StorageController = StorageController.NVME,
    val performanceProfile: PerformanceProfile = PerformanceProfile.HIGH_PERF,
    val enableAudio: Boolean = true,
    val enableTpm: Boolean = true,
    val enableKvm: Boolean = false,
    val enableUefi: Boolean = true,
    val isoInfo: IsoFileInfo? = null,
    val vncPort: Int = 5900,
    val notes: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val hardwareInspector = HostHardwareInspector(application)
    private val database = WinBoxDatabase.getInstance(application)
    private val repository = VmRepository(
        context = application,
        vmDao = database.vmDao(),
        snapshotDao = database.snapshotDao(),
        logDao = database.logDao(),
        hardwareInspector = hardwareInspector
    )
    private val vncClient = VncClient()

    val vms: StateFlow<List<VirtualMachineEntity>> = repository.allVms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val snapshots: StateFlow<List<VmSnapshotEntity>> = repository.allSnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<VmLogEntity>> = repository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vncState: StateFlow<VncConnectionState> = vncClient.state
    val vncFrameVersion: StateFlow<Long> = vncClient.frameVersion
    val vncBitmap: Bitmap? get() = vncClient.currentBitmap

    private val _hostInfo = MutableStateFlow(hardwareInspector.inspect())
    val hostInfo: StateFlow<HostHardwareInfo> = _hostInfo.asStateFlow()

    private val _installedEngines = MutableStateFlow(EngineLauncher.detectInstalledEngines(application))
    val installedEngines: StateFlow<List<InstalledEngine>> = _installedEngines.asStateFlow()

    private val _currentTab = MutableStateFlow(AppTab.MACHINES)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _selectedDetailVmId = MutableStateFlow<Long?>(null)
    val selectedDetailVmId: StateFlow<Long?> = _selectedDetailVmId.asStateFlow()

    private val _activeConsoleVmId = MutableStateFlow<Long?>(null)
    val activeConsoleVmId: StateFlow<Long?> = _activeConsoleVmId.asStateFlow()

    private val _isoInspections = MutableStateFlow<Map<Long, IsoInspectionResult>>(emptyMap())
    val isoInspections: StateFlow<Map<Long, IsoInspectionResult>> = _isoInspections.asStateFlow()

    private val _isInspectingIso = MutableStateFlow(false)
    val isInspectingIso: StateFlow<Boolean> = _isInspectingIso.asStateFlow()

    private val _draft = MutableStateFlow(buildInitialDraft(_hostInfo.value))
    val draft: StateFlow<VmWizardDraft> = _draft.asStateFlow()

    private val _isProbingVnc = MutableStateFlow(false)
    val isProbingVnc: StateFlow<Boolean> = _isProbingVnc.asStateFlow()

    private val _lastVncProbe = MutableStateFlow<VncProbeResult?>(null)
    val lastVncProbe: StateFlow<VncProbeResult?> = _lastVncProbe.asStateFlow()

    private val _configDirBytes = MutableStateFlow(0L)
    val configDirBytes: StateFlow<Long> = _configDirBytes.asStateFlow()

    private val _autoConnectStatus = MutableStateFlow(AutoConnectStatus())
    val autoConnectStatus: StateFlow<AutoConnectStatus> = _autoConnectStatus.asStateFlow()

    private var autoConnectJob: Job? = null

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(4000)
                _hostInfo.value = hardwareInspector.inspect()
                _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
            }
        }
    }

    override fun onCleared() {
        cancelAutoConnect()
        vncClient.disconnect()
        super.onCleared()
    }

    private fun buildInitialDraft(host: HostHardwareInfo): VmWizardDraft {
        val defaultRam = minOf(4096, host.recommendedMaxVmRamMb).coerceAtLeast(1024)
        val defaultCores = minOf(4, host.cpuCores).coerceAtLeast(1)
        return VmWizardDraft(
            ramMb = roundToStep(defaultRam, 256),
            cpuCores = defaultCores,
            enableKvm = host.kvmAccessible,
            vncPort = 5900
        )
    }

    private fun roundToStep(value: Int, step: Int): Int =
        ((value + step / 2) / step) * step

    fun refreshHostInfo() {
        _hostInfo.value = hardwareInspector.inspect()
        _installedEngines.value = EngineLauncher.detectInstalledEngines(getApplication())
        _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
        _snackbarMessage.tryEmit("تم تحديث قراءات العتاد والمحركات المثبتة")
    }

    fun showMessage(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun openVmDetails(vmId: Long) {
        _lastVncProbe.value = null
        _selectedDetailVmId.value = vmId
    }

    fun closeVmDetails() {
        _selectedDetailVmId.value = null
        _lastVncProbe.value = null
    }

    fun launchVmConsole(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            _installedEngines.value = EngineLauncher.detectInstalledEngines(getApplication())
            repository.setVmStatus(vm, VmStatus.RUNNING)
            _activeConsoleVmId.value = vm.id
            // Re-inspect attached ISO header if present and not cached yet
            if (!vm.isoUri.isNullOrBlank() && !_isoInspections.value.containsKey(vm.id)) {
                val parsed = IsoInspector.inspect(getApplication(), Uri.parse(vm.isoUri))
                _isoInspections.value = _isoInspections.value + (vm.id to parsed)
            }
            // Only auto-connect if QEMU is already listening (avoids premature ECONNREFUSED error)
            val probe = hardwareInspector.probeVncEndpoint(vm.vncHost, vm.vncPort, timeoutMs = 450)
            if (probe.reachable) {
                vncClient.connect(viewModelScope, vm.vncHost, vm.vncPort)
            } else {
                vncClient.disconnect()
            }
        }
    }

    fun closeVmConsole() {
        cancelAutoConnect()
        vncClient.disconnect()
        _activeConsoleVmId.value = null
    }

    fun startOneTapBoot(
        vm: VirtualMachineEntity,
        hostOverride: String = vm.vncHost,
        portOverride: Int = vm.vncPort
    ) {
        cancelAutoConnect()
        val app = getApplication<Application>()
        val targetHost = hostOverride.trim().ifBlank { "127.0.0.1" }
        val targetPort = portOverride.coerceIn(1, 65535)

        autoConnectJob = viewModelScope.launch {
            if (targetHost != vm.vncHost || targetPort != vm.vncPort) {
                repository.updateVm(vm.copy(vncHost = targetHost, vncPort = targetPort))
            }

            // If QEMU is already listening on the target port, connect directly without relaunching Termux.
            val immediateProbe = hardwareInspector.probeVncEndpoint(targetHost, targetPort, timeoutMs = 500)
            if (immediateProbe.reachable) {
                _autoConnectStatus.value = AutoConnectStatus(active = false)
                vncClient.connect(viewModelScope, targetHost, targetPort)
                _snackbarMessage.tryEmit("محرك QEMU يعمل بالفعل — جارٍ الاتصال بشاشة Windows الحية")
                return@launch
            }

            _installedEngines.value = EngineLauncher.detectInstalledEngines(app)
            val termuxInstalled = _installedEngines.value.any { it.packageName == "com.termux" && it.isInstalled }

            var launchedViaService = false
            if (termuxInstalled) {
                val returnComponent = "${app.packageName}/com.example.MainActivity"
                val script = EngineLauncher.buildOneShotTermuxBootScript(
                    vm = vm,
                    overrideHost = targetHost,
                    overridePort = targetPort,
                    returnComponent = returnComponent
                )
                EngineLauncher.copyToClipboard(app, "WinBox QEMU Script", script)
                val launchResult = EngineLauncher.launchTermuxWithScript(app, script, background = false)
                launchedViaService = launchResult.launched

                if (launchResult.launched) {
                    _snackbarMessage.tryEmit("تم إرسال أمر تشغيل QEMU مباشرة إلى Termux — ارجع هنا فور تشغيله")
                } else {
                    val opened = EngineLauncher.launchPackage(app, "com.termux")
                    val reason = if (launchResult.isSecurityError) {
                        "فعّل allow-external-apps=true في Termux"
                    } else {
                        "تعذر الإرسال التلقائي"
                    }
                    _snackbarMessage.tryEmit(
                        if (opened) {
                            "$reason — تم فتح Termux ونسخ سكربت التشغيل، الصقه واضغط Enter"
                        } else {
                            "تعذر فتح Termux ($reason) — تم نسخ السكربت للحافظة"
                        }
                    )
                }
            } else {
                EngineLauncher.openTermuxDownload(app)
                _snackbarMessage.tryEmit("ثبّت Termux من F-Droid مرة واحدة فقط")
                return@launch
            }

            val maxAttempts = 12
            for (attempt in 1..maxAttempts) {
                if (!isActive) break
                _autoConnectStatus.value = AutoConnectStatus(
                    active = true,
                    attempt = attempt,
                    maxAttempts = maxAttempts,
                    statusTextAr = "جارٍ التحقق من المنفذ $targetPort..."
                )
                val probe = hardwareInspector.probeVncEndpoint(targetHost, targetPort, timeoutMs = 800)
                if (probe.reachable) {
                    _autoConnectStatus.value = AutoConnectStatus(active = false)
                    vncClient.connect(viewModelScope, targetHost, targetPort)
                    _snackbarMessage.tryEmit("تم الاتصال بشاشة Windows الحية تلقائياً")
                    return@launch
                }
                delay(1000)
            }
            val latestScript = EngineLauncher.buildOneShotTermuxBootScript(vm, targetHost, targetPort)
            EngineLauncher.copyToClipboard(app, "WinBox QEMU Script", latestScript)
            _autoConnectStatus.value = AutoConnectStatus(
                active = false,
                statusTextAr = if (launchedViaService) {
                    "المنفذ $targetPort لم يفتح بعد — تفقد جلسة Termux النشطة (اضغط «فتح Termux» إن أغلقتها)."
                } else {
                    "المنفذ $targetPort لم يفتح بعد — اضغط «فتح Termux» والصق السكربت المنسوخ."
                }
            )
        }
    }

    fun checkVncReadyOnResume(host: String, port: Int) {
        if (vncClient.state.value is VncConnectionState.Connected ||
            vncClient.state.value is VncConnectionState.Connecting
        ) return
        val targetHost = host.trim().ifBlank { "127.0.0.1" }
        val targetPort = port.coerceIn(1, 65535)
        viewModelScope.launch {
            val probe = hardwareInspector.probeVncEndpoint(targetHost, targetPort, timeoutMs = 450)
            if (probe.reachable) {
                cancelAutoConnect()
                vncClient.connect(viewModelScope, targetHost, targetPort)
                _snackbarMessage.tryEmit("تم الاتصال بشاشة Windows الحية تلقائياً")
            }
        }
    }

    fun cancelAutoConnect() {
        autoConnectJob?.cancel()
        autoConnectJob = null
        _autoConnectStatus.value = AutoConnectStatus(active = false)
    }

    fun connectVnc(host: String, port: Int) {
        cancelAutoConnect()
        vncClient.connect(viewModelScope, host, port)
    }

    fun disconnectVnc() {
        cancelAutoConnect()
        vncClient.disconnect()
    }

    fun sendVncPointer(x: Int, y: Int, buttonMask: Int) {
        viewModelScope.launch { vncClient.sendPointer(x, y, buttonMask) }
    }

    fun sendVncKey(keysym: Int, down: Boolean) {
        viewModelScope.launch { vncClient.sendKey(keysym, down) }
    }

    fun sendVncKeyTap(keysym: Int) {
        viewModelScope.launch { vncClient.sendKeyTap(keysym, holdMs = 200L) }
    }

    fun sendVncKeyCombo(vararg keysyms: Int) {
        viewModelScope.launch {
            for (k in keysyms) vncClient.sendKey(k, true)
            delay(200L)
            for (k in keysyms.reversed()) vncClient.sendKey(k, false)
        }
    }

    fun restartAndBootCd() {
        viewModelScope.launch {
            vncClient.sendCtrlAltDel()
            // Wait briefly for UEFI POST, then pulse Space/Enter so the 3s "Press any key" prompt is always caught
            delay(1500L)
            repeat(12) {
                if (vncClient.state.value !is VncConnectionState.Connected) return@launch
                vncClient.sendKeyTap(0x0020, holdMs = 180L) // Space
                delay(350L)
                vncClient.sendKeyTap(0xFF0D, holdMs = 180L) // Enter
                delay(450L)
            }
        }
    }

    fun sendVncText(text: String) {
        viewModelScope.launch {
            for (ch in text) {
                val sym = ch.code
                vncClient.sendKey(sym, true)
                vncClient.sendKey(sym, false)
            }
        }
    }

    fun sendVncCtrlAltDel() {
        viewModelScope.launch { vncClient.sendCtrlAltDel() }
    }

    /**
     * Quick direct flow: User picks a Windows .iso file from anywhere on the phone ->
     * real ISO 9660 / El Torito / UDF header inspection -> auto-creates a VM profile ->
     * opens the Direct Boot & Live VNC Engine screen immediately!
     */
    fun quickPickAndBootIso(uri: Uri) {
        viewModelScope.launch {
            _isInspectingIso.value = true
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val result = IsoInspector.inspect(getApplication(), uri)
            val host = _hostInfo.value
            val existing = vms.value.firstOrNull { it.isoUri == result.uriString }
            val targetVmId: Long

            if (existing != null) {
                repository.updateVm(
                    existing.copy(
                        isoName = result.displayName,
                        isoSizeBytes = result.sizeBytes
                    )
                )
                targetVmId = existing.id
            } else {
                val preset = result.detectedPreset
                val ram = minOf(preset.recommendedRamMb, host.recommendedMaxVmRamMb).coerceAtLeast(1024)
                val cores = minOf(preset.recommendedCores, host.cpuCores).coerceAtLeast(1)
                val nextPort = (5900 + vms.value.size).coerceAtMost(5999)
                val vmName = result.volumeId.takeIf { it.isNotBlank() }
                    ?: result.displayName.substringBeforeLast('.')
                        .replace('_', ' ')
                        .take(28)
                        .ifBlank { preset.displayName }

                targetVmId = repository.createVm(
                    name = vmName,
                    osPreset = preset,
                    arch = result.detectedArch,
                    ramMb = roundToStep(ram, 256).coerceAtLeast(512),
                    cpuCores = cores,
                    diskSizeGb = preset.recommendedDiskGb,
                    diskFormat = DiskFormat.QCOW2,
                    displayDriver = if (result.detectedArch == CpuArch.ARM64) DisplayDriver.VIRTIO_GPU else DisplayDriver.VGA_STD,
                    networkAdapter = NetworkAdapter.E1000E,
                    storageController = if (result.is64BitDetected) StorageController.NVME else StorageController.AHCI_SATA,
                    performanceProfile = if (result.is64BitDetected) PerformanceProfile.HIGH_PERF else PerformanceProfile.COMPATIBILITY,
                    enableAudio = true,
                    enableTpm = result.requiresTpmBypassOption,
                    enableKvm = host.kvmAccessible,
                    enableUefi = result.supportsUefiBoot,
                    isoUri = result.uriString,
                    isoName = result.displayName,
                    isoSizeBytes = result.sizeBytes,
                    vncPort = nextPort,
                    notes = result.statusSummaryAr
                )
            }

            _isoInspections.value = _isoInspections.value + (targetVmId to result)
            _installedEngines.value = EngineLauncher.detectInstalledEngines(getApplication())
            _isInspectingIso.value = false
            _snackbarMessage.tryEmit(result.statusSummaryAr)

            // Jump straight into the Direct Boot screen; connect only if QEMU is already running
            _activeConsoleVmId.value = targetVmId
            val vmPort = vms.value.firstOrNull { it.id == targetVmId }?.vncPort ?: 5900
            val probe = hardwareInspector.probeVncEndpoint("127.0.0.1", vmPort, timeoutMs = 450)
            if (probe.reachable) {
                vncClient.connect(viewModelScope, "127.0.0.1", vmPort)
            } else {
                vncClient.disconnect()
            }
        }
    }

    fun inspectVmIso(vm: VirtualMachineEntity) {
        val uriStr = vm.isoUri ?: return
        viewModelScope.launch {
            _isInspectingIso.value = true
            val result = IsoInspector.inspect(getApplication(), Uri.parse(uriStr))
            _isoInspections.value = _isoInspections.value + (vm.id to result)
            _isInspectingIso.value = false
            _snackbarMessage.tryEmit(result.statusSummaryAr)
        }
    }

    fun pauseVm(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            repository.setVmStatus(vm, VmStatus.PAUSED)
            _snackbarMessage.tryEmit("تم إيقاف \"${vm.name}\" مؤقتاً")
        }
    }

    fun resumeVm(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            repository.setVmStatus(vm, VmStatus.RUNNING)
            _snackbarMessage.tryEmit("تم استئناف \"${vm.name}\"")
        }
    }

    fun stopVm(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            vncClient.disconnect()
            repository.setVmStatus(vm, VmStatus.STOPPED)
            if (_activeConsoleVmId.value == vm.id) {
                _activeConsoleVmId.value = null
            }
            _snackbarMessage.tryEmit("تم إيقاف تشغيل \"${vm.name}\"")
        }
    }

    fun recordUptime(vmId: Long, deltaSeconds: Long) {
        viewModelScope.launch {
            repository.addUptime(vmId, deltaSeconds)
        }
    }

    fun cloneVm(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            repository.cloneVm(vm)
            _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
            _snackbarMessage.tryEmit("تم إنشاء نسخة من \"${vm.name}\"")
        }
    }

    fun deleteVm(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            repository.deleteVm(vm)
            if (_selectedDetailVmId.value == vm.id) _selectedDetailVmId.value = null
            if (_activeConsoleVmId.value == vm.id) {
                vncClient.disconnect()
                _activeConsoleVmId.value = null
            }
            _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
            _snackbarMessage.tryEmit("تم حذف الجهاز \"${vm.name}\"")
        }
    }

    fun takeSnapshot(vm: VirtualMachineEntity, title: String, description: String) {
        viewModelScope.launch {
            repository.takeSnapshot(vm, title, description)
            _snackbarMessage.tryEmit("تم حفظ اللقطة بنجاح")
        }
    }

    fun restoreSnapshot(snapshot: VmSnapshotEntity) {
        viewModelScope.launch {
            repository.restoreSnapshot(snapshot)
            _snackbarMessage.tryEmit("تمت استعادة اللقطة \"${snapshot.title}\"")
        }
    }

    fun deleteSnapshot(snapshot: VmSnapshotEntity) {
        viewModelScope.launch {
            repository.deleteSnapshot(snapshot)
            _snackbarMessage.tryEmit("تم حذف اللقطة")
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            _snackbarMessage.tryEmit("تم مسح سجل العمليات")
        }
    }

    fun updateDraft(transform: (VmWizardDraft) -> VmWizardDraft) {
        _draft.value = transform(_draft.value)
    }

    fun selectPreset(preset: OsPreset) {
        val host = _hostInfo.value
        val ram = minOf(preset.recommendedRamMb, host.recommendedMaxVmRamMb).coerceAtLeast(512)
        val cores = minOf(preset.recommendedCores, host.cpuCores).coerceAtLeast(1)
        _draft.value = _draft.value.copy(
            name = preset.displayName,
            osPreset = preset,
            arch = preset.defaultArch,
            ramMb = roundToStep(ram, 256).coerceAtLeast(512),
            cpuCores = cores,
            diskSizeGb = preset.recommendedDiskGb,
            enableTpm = preset == OsPreset.WIN_11_ARM,
            enableUefi = preset != OsPreset.WIN_XP,
            displayDriver = if (preset.defaultArch == CpuArch.ARM64) DisplayDriver.VIRTIO_GPU else DisplayDriver.VGA_STD
        )
    }

    fun handleIsoPickedForDraft(uri: Uri) {
        viewModelScope.launch {
            _isInspectingIso.value = true
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val result = IsoInspector.inspect(getApplication(), uri)
            _isInspectingIso.value = false
            _draft.value = _draft.value.copy(
                isoInfo = IsoFileInfo(result.uriString, result.displayName, result.sizeBytes),
                osPreset = if (result.detectedPreset != OsPreset.CUSTOM_ISO) result.detectedPreset else _draft.value.osPreset,
                arch = result.detectedArch
            )
            _snackbarMessage.tryEmit(result.statusSummaryAr)
        }
    }

    fun attachIsoToVm(vm: VirtualMachineEntity, uri: Uri) {
        viewModelScope.launch {
            _isInspectingIso.value = true
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val result = IsoInspector.inspect(getApplication(), uri)
            _isoInspections.value = _isoInspections.value + (vm.id to result)
            repository.updateVm(
                vm.copy(
                    isoUri = result.uriString,
                    isoName = result.displayName,
                    isoSizeBytes = result.sizeBytes
                )
            )
            _isInspectingIso.value = false
            _snackbarMessage.tryEmit(result.statusSummaryAr)
        }
    }

    fun ejectIsoFromVm(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            repository.updateVm(vm.copy(isoUri = null, isoName = null, isoSizeBytes = 0L))
            _isoInspections.value = _isoInspections.value - vm.id
            _snackbarMessage.tryEmit("تم إخراج صورة ISO من الجهاز")
        }
    }

    fun updateVmSettings(updated: VirtualMachineEntity) {
        viewModelScope.launch {
            repository.updateVm(updated)
            _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
            _snackbarMessage.tryEmit("تم حفظ إعدادات الجهاز")
        }
    }

    fun createVmFromDraft() {
        val current = _draft.value
        val nextPort = (5900 + vms.value.size).coerceAtMost(5999)
        viewModelScope.launch {
            repository.createVm(
                name = current.name,
                osPreset = current.osPreset,
                arch = current.arch,
                ramMb = current.ramMb,
                cpuCores = current.cpuCores,
                diskSizeGb = current.diskSizeGb,
                diskFormat = current.diskFormat,
                displayDriver = current.displayDriver,
                networkAdapter = current.networkAdapter,
                storageController = current.storageController,
                performanceProfile = current.performanceProfile,
                enableAudio = current.enableAudio,
                enableTpm = current.enableTpm,
                enableKvm = current.enableKvm,
                enableUefi = current.enableUefi,
                isoUri = current.isoInfo?.uriString,
                isoName = current.isoInfo?.displayName,
                isoSizeBytes = current.isoInfo?.sizeBytes ?: 0L,
                vncPort = nextPort,
                notes = current.notes
            )
            _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
            _draft.value = buildInitialDraft(_hostInfo.value).copy(vncPort = nextPort + 1)
            _currentTab.value = AppTab.MACHINES
            _snackbarMessage.tryEmit("تم إنشاء الجهاز الافتراضي بنجاح")
        }
    }

    fun probeVnc(host: String, port: Int) {
        viewModelScope.launch {
            _isProbingVnc.value = true
            _lastVncProbe.value = hardwareInspector.probeVncEndpoint(host, port)
            _isProbingVnc.value = false
        }
    }

    fun buildQemuScript(vm: VirtualMachineEntity): String {
        return EngineLauncher.buildOneShotTermuxBootScript(vm)
    }

    fun buildSimpleQemuCommand(vm: VirtualMachineEntity): String {
        return QemuCommandBuilder.buildCommand(vm)
    }
}
