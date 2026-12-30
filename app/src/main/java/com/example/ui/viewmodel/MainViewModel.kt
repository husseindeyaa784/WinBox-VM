package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BootMode
import com.example.data.local.BootPriority
import com.example.data.local.VirtualMachineEntity
import com.example.data.local.VmLogEntity
import com.example.data.local.VmSnapshotEntity
import com.example.data.local.WinBoxDatabase
import com.example.data.local.WinBoxPrefs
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
import com.example.data.system.QemuMonitorClient
import com.example.data.system.RootKvmHelper
import com.example.data.system.RootKvmStatus
import com.example.data.system.VncClient
import com.example.data.system.VncConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

    private val prefs = WinBoxPrefs(application)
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

    private val _isSavingSnapshot = MutableStateFlow(false)
    val isSavingSnapshot: StateFlow<Boolean> = _isSavingSnapshot.asStateFlow()

    private val _showOnboarding = MutableStateFlow(!prefs.onboardingShown)
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private val _componentsVerified = MutableStateFlow(prefs.componentsVerified)
    val componentsVerified: StateFlow<Boolean> = _componentsVerified.asStateFlow()

    private val _verifyStatusTextAr = MutableStateFlow(prefs.lastVerifyMessageAr)
    val verifyStatusTextAr: StateFlow<String> = _verifyStatusTextAr.asStateFlow()

    private val _bootConfigVersion = MutableStateFlow(0)
    val bootConfigVersion: StateFlow<Int> = _bootConfigVersion.asStateFlow()

    private val _turboTcgEnabled = MutableStateFlow(prefs.turboTcgEnabled)
    val turboTcgEnabled: StateFlow<Boolean> = _turboTcgEnabled.asStateFlow()

    private val _rootKvmStatus = MutableStateFlow(RootKvmHelper.inspectPassive())
    val rootKvmStatus: StateFlow<RootKvmStatus> = _rootKvmStatus.asStateFlow()

    private val _isCheckingRoot = MutableStateFlow(false)
    val isCheckingRoot: StateFlow<Boolean> = _isCheckingRoot.asStateFlow()

    private val _rootKvmEnabled = MutableStateFlow(prefs.rootKvmEnabled)
    val rootKvmEnabled: StateFlow<Boolean> = _rootKvmEnabled.asStateFlow()

    private val _rootPhantomFixEnabled = MutableStateFlow(prefs.rootPhantomFixEnabled)
    val rootPhantomFixEnabled: StateFlow<Boolean> = _rootPhantomFixEnabled.asStateFlow()

    private val _rootBigCoreAffinityEnabled = MutableStateFlow(prefs.rootBigCoreAffinityEnabled)
    val rootBigCoreAffinityEnabled: StateFlow<Boolean> = _rootBigCoreAffinityEnabled.asStateFlow()

    private val _rootPerfModeEnabled = MutableStateFlow(prefs.rootPerfModeEnabled)
    val rootPerfModeEnabled: StateFlow<Boolean> = _rootPerfModeEnabled.asStateFlow()

    private var autoConnectJob: Job? = null
    private var lastAutoSaveMs: Long = 0L
    private var activeVncSessionVmId: Long? = null

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            deduplicateVmPorts()
            _configDirBytes.value = repository.getVmConfigDirectorySizeBytes()
            // Quietly refresh shared verification marker if readable
            EngineLauncher.readSharedVerifyStatus()?.let { status ->
                prefs.componentsVerified = status.verified
                prefs.lastVerifyMessageAr = status.summaryAr
                prefs.lastVerifyTimeMs = System.currentTimeMillis()
                _componentsVerified.value = status.verified
                _verifyStatusTextAr.value = status.summaryAr
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(6000)
                // Skip background hardware & disk scanning while inside live Windows to eliminate UI lag
                if (_activeConsoleVmId.value != null) continue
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

    private fun allocateUniqueVncPort(existing: List<VirtualMachineEntity>): Int {
        val used = existing.map { it.vncPort }.toSet()
        for (port in 5900..5999) {
            if (port !in used) return port
        }
        return 5999
    }

    private suspend fun deduplicateVmPorts() {
        val list = repository.allVms.first()
        val used = mutableSetOf<Int>()
        for (vm in list.sortedBy { it.id }) {
            if (vm.vncPort in used) {
                var newPort = 5900
                while (newPort in used && newPort < 5999) newPort++
                used.add(newPort)
                repository.updateVm(vm.copy(vncPort = newPort))
            } else {
                used.add(vm.vncPort)
            }
        }
    }

    fun launchVmConsole(vm: VirtualMachineEntity) {
        viewModelScope.launch {
            _installedEngines.value = EngineLauncher.detectInstalledEngines(getApplication())
            // Ensure this VM does not collide on the same VNC port with another saved VM
            val otherVms = vms.value.filter { it.id != vm.id }
            val resolvedVm = if (otherVms.any { it.vncPort == vm.vncPort }) {
                val freePort = allocateUniqueVncPort(otherVms)
                val fixed = vm.copy(vncPort = freePort)
                repository.updateVm(fixed)
                fixed
            } else {
                vm
            }
            // If a different VM's VNC stream was connected, disconnect it so we never show the wrong OS
            if (activeVncSessionVmId != null && activeVncSessionVmId != resolvedVm.id) {
                vncClient.disconnect()
                activeVncSessionVmId = null
            }
            _activeConsoleVmId.value = resolvedVm.id
            if (!resolvedVm.isoUri.isNullOrBlank() && !_isoInspections.value.containsKey(resolvedVm.id)) {
                val parsed = IsoInspector.inspect(getApplication(), Uri.parse(resolvedVm.isoUri))
                _isoInspections.value = _isoInspections.value + (resolvedVm.id to parsed)
            }
            val otherRunningOnSamePort = otherVms.any {
                it.statusKey == VmStatus.RUNNING.name && it.vncPort == resolvedVm.vncPort
            }
            val probe = if (!otherRunningOnSamePort) {
                hardwareInspector.probeVncEndpoint(resolvedVm.vncHost, resolvedVm.vncPort, timeoutMs = 450)
            } else null
            if (probe?.reachable == true && activeVncSessionVmId == resolvedVm.id) {
                vncClient.connect(viewModelScope, resolvedVm.vncHost, resolvedVm.vncPort)
            } else {
                vncClient.disconnect()
                activeVncSessionVmId = null
            }
        }
    }

    fun closeVmConsole() {
        val activeVm = _activeConsoleVmId.value?.let { id -> vms.value.firstOrNull { it.id == id } }
        if (activeVm != null && vncClient.state.value is VncConnectionState.Connected) {
            autoSaveSnapshotIfConnected(activeVm, force = true)
        }
        cancelAutoConnect()
        vncClient.disconnect()
        _activeConsoleVmId.value = null
    }

    fun dismissOnboarding() {
        prefs.onboardingShown = true
        _showOnboarding.value = false
    }

    fun getBootMode(vmId: Long): BootMode = prefs.getBootMode(vmId)
    fun setBootMode(vmId: Long, mode: BootMode) {
        prefs.setBootMode(vmId, mode)
        _bootConfigVersion.value += 1
    }

    fun getBootPriority(vmId: Long): BootPriority = prefs.getBootPriority(vmId)
    fun setBootPriority(vmId: Long, priority: BootPriority) {
        prefs.setBootPriority(vmId, priority)
        _bootConfigVersion.value += 1
    }

    fun isShareFolderEnabled(vmId: Long): Boolean = prefs.isShareFolderEnabled(vmId)
    fun setShareFolderEnabled(vmId: Long, enabled: Boolean) {
        prefs.setShareFolderEnabled(vmId, enabled)
        _bootConfigVersion.value += 1
    }

    fun setTurboTcgEnabled(enabled: Boolean) {
        prefs.turboTcgEnabled = enabled
        _turboTcgEnabled.value = enabled
        _bootConfigVersion.value += 1
        _snackbarMessage.tryEmit(
            if (enabled) "تم تفعيل وضع السرعة القصوى (Turbo TCG) للإقلاع القادم"
            else "تم إيقاف وضع Turbo TCG والعودة للإعداد القياسي"
        )
    }

    fun setRootKvmEnabled(enabled: Boolean) {
        prefs.rootKvmEnabled = enabled
        _rootKvmEnabled.value = enabled
        _bootConfigVersion.value += 1
        _snackbarMessage.tryEmit(
            if (enabled) "تم تفعيل خيار KVM — سيعمل تلقائياً عند توفر روت و /dev/kvm لأنظمة ARM64"
            else "تم إيقاف خيار تسريع KVM"
        )
    }

    fun setRootPhantomFixEnabled(enabled: Boolean) {
        prefs.rootPhantomFixEnabled = enabled
        _rootPhantomFixEnabled.value = enabled
        _bootConfigVersion.value += 1
    }

    fun setRootBigCoreAffinityEnabled(enabled: Boolean) {
        prefs.rootBigCoreAffinityEnabled = enabled
        _rootBigCoreAffinityEnabled.value = enabled
        _bootConfigVersion.value += 1
    }

    fun setRootPerfModeEnabled(enabled: Boolean) {
        prefs.rootPerfModeEnabled = enabled
        _rootPerfModeEnabled.value = enabled
        _bootConfigVersion.value += 1
    }

    fun checkRootAndKvm() {
        viewModelScope.launch {
            _isCheckingRoot.value = true
            val result = RootKvmHelper.inspectWithSu()
            _rootKvmStatus.value = result
            _isCheckingRoot.value = false
            _snackbarMessage.tryEmit(result.summaryAr)
        }
    }

    fun applyRootPhantomFix() {
        viewModelScope.launch {
            _isCheckingRoot.value = true
            val (_, message) = RootKvmHelper.applyPhantomFixViaRoot()
            _isCheckingRoot.value = false
            _snackbarMessage.tryEmit(message)
        }
    }

    fun resetOnboarding() {
        prefs.onboardingShown = false
        _showOnboarding.value = true
    }

    fun optimizePrimaryVmForSpeed() {
        val target = vms.value.firstOrNull()
        if (target == null) {
            _currentTab.value = AppTab.CREATE
            _snackbarMessage.tryEmit("أنشئ جهازاً افتراضياً وسيتم ضبطه تلقائياً على 4 أنوية")
            return
        }
        val host = _hostInfo.value
        val idealCores = minOf(4, host.cpuCores).coerceAtLeast(1)
        val idealRam = if (host.totalRamMb >= 10_000) 6144 else minOf(4096, host.recommendedMaxVmRamMb).coerceAtLeast(2048)
        viewModelScope.launch {
            repository.updateVm(target.copy(cpuCores = idealCores, ramMb = idealRam))
            _snackbarMessage.tryEmit("تم ضبط «${target.name}» على $idealCores أنوية و${idealRam}MB RAM")
        }
    }

    fun installComponents() {
        val app = getApplication<Application>()
        _installedEngines.value = EngineLauncher.detectInstalledEngines(app)
        val termuxInstalled = _installedEngines.value.any { it.packageName == "com.termux" && it.isInstalled }
        if (!termuxInstalled) {
            EngineLauncher.openTermuxDownload(app)
            _snackbarMessage.tryEmit("ثبّت Termux من F-Droid أولاً ثم اضغط «تنزيل المكونات»")
            return
        }
        val returnComponent = "${app.packageName}/com.example.MainActivity"
        val script = EngineLauncher.buildInstallComponentsScript(returnComponent)
        EngineLauncher.copyToClipboard(app, "WinBox Install Components", script)
        val result = EngineLauncher.launchTermuxWithScript(app, script, background = false)
        if (result.launched) {
            _verifyStatusTextAr.value = "جارٍ تنزيل المكونات في Termux (مرة واحدة فقط) — سيعود التطبيق تلقائياً عند الانتهاء."
            _snackbarMessage.tryEmit("بدأ تنزيل المكونات في Termux — انتظر حتى يعود التطبيق تلقائياً")
        } else {
            EngineLauncher.launchPackage(app, "com.termux")
            _snackbarMessage.tryEmit("تم فتح Termux ونسخ أمر التنزيل — الصقه واضغط Enter")
        }
    }

    fun verifyComponents(forceDeepTermuxCheck: Boolean = false) {
        val app = getApplication<Application>()
        _installedEngines.value = EngineLauncher.detectInstalledEngines(app)
        val termuxInstalled = _installedEngines.value.any { it.packageName == "com.termux" && it.isInstalled }
        if (!termuxInstalled) {
            _componentsVerified.value = false
            val msg = "تطبيق Termux غير مثبت — اضغط «تنزيل المكونات» لتثبيته من F-Droid."
            _verifyStatusTextAr.value = msg
            _snackbarMessage.tryEmit(msg)
            return
        }

        if (!forceDeepTermuxCheck) {
            val shared = EngineLauncher.readSharedVerifyStatus()
            if (shared != null) {
                prefs.componentsVerified = shared.verified
                prefs.lastVerifyMessageAr = shared.summaryAr
                prefs.lastVerifyTimeMs = System.currentTimeMillis()
                _componentsVerified.value = shared.verified
                _verifyStatusTextAr.value = shared.summaryAr
                _snackbarMessage.tryEmit(shared.summaryAr)
                return
            }
        }

        val returnComponent = "${app.packageName}/com.example.MainActivity"
        val script = EngineLauncher.buildVerifyComponentsScript(returnComponent)
        EngineLauncher.copyToClipboard(app, "WinBox Verify Components", script)
        val result = EngineLauncher.launchTermuxWithScript(app, script, background = false)
        if (result.launched) {
            _verifyStatusTextAr.value = "جارٍ التحقق من الملفات داخل Termux (بدون أي تنزيل)..."
            _snackbarMessage.tryEmit("جارٍ التحقق من المكونات دون إعادة التنزيل...")
        } else {
            EngineLauncher.launchPackage(app, "com.termux")
            _snackbarMessage.tryEmit("تم فتح Termux ونسخ أمر التحقق — الصقه واضغط Enter")
        }
    }

    fun startOneTapBoot(
        vm: VirtualMachineEntity,
        hostOverride: String = vm.vncHost,
        portOverride: Int = vm.vncPort
    ) {
        cancelAutoConnect()
        val app = getApplication<Application>()
        val targetHost = hostOverride.trim().ifBlank { "127.0.0.1" }

        autoConnectJob = viewModelScope.launch {
            // Ensure unique port so switching between Windows 10 / 11 / LTSC / 7 never collides
            val otherVms = vms.value.filter { it.id != vm.id }
            var targetPort = portOverride.coerceIn(1, 65535)
            if (otherVms.any { it.vncPort == targetPort }) {
                targetPort = allocateUniqueVncPort(otherVms)
            }
            val currentVm = if (targetHost != vm.vncHost || targetPort != vm.vncPort) {
                val updated = vm.copy(vncHost = targetHost, vncPort = targetPort)
                repository.updateVm(updated)
                updated
            } else vm

            // Stop any OTHER VM currently running in Termux so RAM/CPU/VNC belong cleanly to the chosen VM
            val otherRunning = otherVms.filter { it.statusKey == VmStatus.RUNNING.name }
            for (other in otherRunning) {
                _snackbarMessage.tryEmit("جارٍ حفظ وإغلاق النسخة السابقة (${other.name}) قبل تشغيل ${currentVm.name}...")
                QemuMonitorClient.saveFastSnapshot(other.vncHost, other.vncPort, timeoutMs = 20_000)
                QemuMonitorClient.quitVm(other.vncHost, other.vncPort)
                repository.setVmStatus(other, VmStatus.STOPPED)
            }
            if (otherRunning.isNotEmpty()) {
                vncClient.disconnect()
                activeVncSessionVmId = null
                delay(1200)
            }

            // Connect directly ONLY if this exact VM is already alive on its own unique port
            val immediateProbe = hardwareInspector.probeVncEndpoint(targetHost, targetPort, timeoutMs = 500)
            if (immediateProbe.reachable && activeVncSessionVmId == currentVm.id) {
                _autoConnectStatus.value = AutoConnectStatus(active = false)
                vncClient.connect(viewModelScope, targetHost, targetPort)
                repository.setVmStatus(currentVm, VmStatus.RUNNING)
                _snackbarMessage.tryEmit("محرك QEMU يعمل بالفعل — جارٍ الاتصال بشاشة ${currentVm.name}")
                return@launch
            }
            if (immediateProbe.reachable) {
                // Unknown/stale QEMU instance on this port — quit it cleanly before booting the new VM
                QemuMonitorClient.quitVm(targetHost, targetPort)
                delay(900)
            }

            _installedEngines.value = EngineLauncher.detectInstalledEngines(app)
            val termuxInstalled = _installedEngines.value.any { it.packageName == "com.termux" && it.isInstalled }

            var launchedViaService = false
            if (termuxInstalled) {
                val returnComponent = "${app.packageName}/com.example.MainActivity"
                val script = EngineLauncher.buildOneShotTermuxBootScript(
                    vm = currentVm,
                    overrideHost = targetHost,
                    overridePort = targetPort,
                    returnComponent = returnComponent,
                    bootMode = prefs.getBootMode(currentVm.id),
                    bootPriority = prefs.getBootPriority(currentVm.id),
                    shareFolderEnabled = prefs.isShareFolderEnabled(currentVm.id),
                    skipInstallCheck = prefs.componentsVerified,
                    turboTcgEnabled = prefs.turboTcgEnabled,
                    rootKvmEnabled = prefs.rootKvmEnabled,
                    rootPhantomFixEnabled = prefs.rootPhantomFixEnabled,
                    rootBigCoreAffinityEnabled = prefs.rootBigCoreAffinityEnabled,
                    rootPerfModeEnabled = prefs.rootPerfModeEnabled
                )
                EngineLauncher.copyToClipboard(app, "WinBox QEMU Script", script)
                val launchResult = EngineLauncher.launchTermuxWithScript(app, script, background = false)
                launchedViaService = launchResult.launched
                repository.setVmStatus(currentVm, VmStatus.RUNNING)
                activeVncSessionVmId = currentVm.id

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
            val latestScript = EngineLauncher.buildOneShotTermuxBootScript(
                vm = vm,
                overrideHost = targetHost,
                overridePort = targetPort,
                bootMode = prefs.getBootMode(vm.id),
                bootPriority = prefs.getBootPriority(vm.id),
                shareFolderEnabled = prefs.isShareFolderEnabled(vm.id),
                skipInstallCheck = prefs.componentsVerified,
                turboTcgEnabled = prefs.turboTcgEnabled,
                rootKvmEnabled = prefs.rootKvmEnabled,
                rootPhantomFixEnabled = prefs.rootPhantomFixEnabled,
                rootBigCoreAffinityEnabled = prefs.rootBigCoreAffinityEnabled,
                rootPerfModeEnabled = prefs.rootPerfModeEnabled
            )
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
        // Refresh shared verification marker whenever returning from Termux
        EngineLauncher.readSharedVerifyStatus()?.let { status ->
            prefs.componentsVerified = status.verified
            prefs.lastVerifyMessageAr = status.summaryAr
            prefs.lastVerifyTimeMs = System.currentTimeMillis()
            _componentsVerified.value = status.verified
            _verifyStatusTextAr.value = status.summaryAr
        }
        val targetHost = host.trim().ifBlank { "127.0.0.1" }
        val targetPort = port.coerceIn(1, 65535)
        when (vncClient.state.value) {
            is VncConnectionState.Connected -> {
                vncClient.refreshOrReconnect(viewModelScope, targetHost, targetPort)
            }
            is VncConnectionState.Connecting -> return
            else -> {
                viewModelScope.launch {
                    val probe = hardwareInspector.probeVncEndpoint(targetHost, targetPort, timeoutMs = 450)
                    if (probe.reachable) {
                        cancelAutoConnect()
                        vncClient.connect(viewModelScope, targetHost, targetPort)
                        _snackbarMessage.tryEmit("تم الاتصال بشاشة Windows الحية تلقائياً")
                    }
                }
            }
        }
    }

    fun sendUefiShellBootCommand() {
        viewModelScope.launch {
            // Try booting Windows EFI loader directly from FS0 / FS1 when stuck in UEFI Interactive Shell
            val commands = listOf(
                "fs0:\\efi\\boot\\bootx64.efi",
                "fs0:\\EFI\\Microsoft\\Boot\\bootmgfw.efi",
                "fs1:\\EFI\\Microsoft\\Boot\\bootmgfw.efi",
                "fs1:\\efi\\boot\\bootx64.efi"
            )
            for (cmd in commands) {
                for (ch in cmd) {
                    val sym = ch.code
                    vncClient.sendKey(sym, true)
                    vncClient.sendKey(sym, false)
                }
                vncClient.sendKeyTap(0xFF0D, holdMs = 150L)
                delay(280L)
            }
            _snackbarMessage.tryEmit("تم إرسال أوامر تخطي UEFI Shell والإقلاع إلى Windows")
        }
    }

    fun autoSaveSnapshotIfConnected(vm: VirtualMachineEntity, force: Boolean = false) {
        if (vncClient.state.value !is VncConnectionState.Connected) return
        if (_isSavingSnapshot.value) return
        val now = System.currentTimeMillis()
        if (!force && now - lastAutoSaveMs < 15_000L) return
        lastAutoSaveMs = now
        viewModelScope.launch {
            _isSavingSnapshot.value = true
            val result = QemuMonitorClient.saveFastSnapshot(vm.vncHost, vm.vncPort, timeoutMs = 45_000)
            _isSavingSnapshot.value = false
            if (result.success) {
                _snackbarMessage.tryEmit("تم حفظ الجلسة تلقائياً")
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

    fun saveFastSnapshot(vm: VirtualMachineEntity) {
        if (_isSavingSnapshot.value) return
        viewModelScope.launch {
            _isSavingSnapshot.value = true
            _snackbarMessage.tryEmit("جارٍ حفظ سطح المكتب للدخول السريع... انتظر قليلاً")
            val result = QemuMonitorClient.saveFastSnapshot(vm.vncHost, vm.vncPort)
            _isSavingSnapshot.value = false
            _snackbarMessage.tryEmit(result.messageAr)
        }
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
            val existing = vms.value.firstOrNull {
                it.isoUri == result.uriString || (!it.isoName.isNullOrBlank() && it.isoName.equals(result.displayName, ignoreCase = true))
            }
            val targetVmId: Long
            val targetPort: Int

            if (existing != null) {
                targetPort = if (vms.value.any { it.id != existing.id && it.vncPort == existing.vncPort }) {
                    allocateUniqueVncPort(vms.value.filter { it.id != existing.id })
                } else existing.vncPort
                repository.updateVm(
                    existing.copy(
                        isoUri = result.uriString,
                        isoName = result.displayName,
                        isoSizeBytes = result.sizeBytes,
                        vncPort = targetPort
                    )
                )
                targetVmId = existing.id
            } else {
                val preset = result.detectedPreset
                val minModernRam = if (result.is64BitDetected && host.totalRamMb >= 6000) 4096 else 1024
                val ram = maxOf(minModernRam, minOf(preset.recommendedRamMb, host.recommendedMaxVmRamMb))
                    .coerceAtMost(host.recommendedMaxVmRamMb.coerceAtLeast(1024))
                val cores = minOf(4, maxOf(preset.recommendedCores, if (result.is64BitDetected) 4 else 2), host.cpuCores)
                    .coerceAtLeast(1)
                val nextPort = allocateUniqueVncPort(vms.value)
                targetPort = nextPort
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
                    diskSizeGb = maxOf(preset.recommendedDiskGb, if (result.is64BitDetected) 64 else 32),
                    diskFormat = DiskFormat.QCOW2,
                    displayDriver = if (result.detectedArch == CpuArch.ARM64) DisplayDriver.VIRTIO_GPU else DisplayDriver.VGA_STD,
                    networkAdapter = NetworkAdapter.E1000E,
                    storageController = if (result.is64BitDetected) StorageController.AHCI_SATA else StorageController.IDE,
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

            // Disconnect any previous VM display before opening the new VM console
            if (activeVncSessionVmId != targetVmId) {
                vncClient.disconnect()
                activeVncSessionVmId = null
            }
            _activeConsoleVmId.value = targetVmId
            val probe = hardwareInspector.probeVncEndpoint("127.0.0.1", targetPort, timeoutMs = 450)
            if (probe.reachable && activeVncSessionVmId == targetVmId) {
                vncClient.connect(viewModelScope, "127.0.0.1", targetPort)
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
            if (activeVncSessionVmId == vm.id && vncClient.state.value is VncConnectionState.Connected) {
                _snackbarMessage.tryEmit("جارٍ حفظ كل تغييراتك قبل إيقاف الجلسة...")
                QemuMonitorClient.saveFastSnapshot(vm.vncHost, vm.vncPort, timeoutMs = 45_000)
            }
            // Actually terminate the QEMU process in Termux so switching VMs works cleanly
            QemuMonitorClient.quitVm(vm.vncHost, vm.vncPort)
            vncClient.disconnect()
            if (activeVncSessionVmId == vm.id) activeVncSessionVmId = null
            repository.setVmStatus(vm, VmStatus.STOPPED)
            if (_activeConsoleVmId.value == vm.id) {
                _activeConsoleVmId.value = null
            }
            _snackbarMessage.tryEmit("تم حفظ الحالة وإيقاف تشغيل \"${vm.name}\" بالكامل")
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
        val nextPort = allocateUniqueVncPort(vms.value)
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
            _snackbarMessage.tryEmit("تم إنشاء الجهاز الافتراضي بنجاح (منفذ VNC :$nextPort)")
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
        return EngineLauncher.buildOneShotTermuxBootScript(
            vm = vm,
            bootMode = prefs.getBootMode(vm.id),
            bootPriority = prefs.getBootPriority(vm.id),
            shareFolderEnabled = prefs.isShareFolderEnabled(vm.id),
            skipInstallCheck = prefs.componentsVerified,
            turboTcgEnabled = prefs.turboTcgEnabled,
            rootKvmEnabled = prefs.rootKvmEnabled,
            rootPhantomFixEnabled = prefs.rootPhantomFixEnabled,
            rootBigCoreAffinityEnabled = prefs.rootBigCoreAffinityEnabled,
            rootPerfModeEnabled = prefs.rootPerfModeEnabled
        )
    }

    fun buildSimpleQemuCommand(vm: VirtualMachineEntity): String {
        return QemuCommandBuilder.buildCommand(vm)
    }
}
