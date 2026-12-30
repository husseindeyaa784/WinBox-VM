package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppTab
import com.example.ui.screens.CreateVmScreen
import com.example.ui.screens.DirectBootScreen
import com.example.ui.screens.HostScreen
import com.example.ui.screens.MachinesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SnapshotsScreen
import com.example.ui.screens.VmDetailsScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinBoxTheme
import com.example.ui.theme.WinSky
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            WinBoxTheme {
                WinBoxApp()
            }
        }
    }
}

private data class NavItemSpec(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navItems = listOf(
    NavItemSpec(AppTab.MACHINES, R.string.nav_machines, Icons.Filled.Computer, Icons.Outlined.Computer),
    NavItemSpec(AppTab.CREATE, R.string.nav_create, Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    NavItemSpec(AppTab.SNAPSHOTS, R.string.nav_snapshots, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt),
    NavItemSpec(AppTab.HOST, R.string.nav_host, Icons.Filled.Memory, Icons.Outlined.Memory),
    NavItemSpec(AppTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun WinBoxApp(viewModel: MainViewModel = viewModel()) {
    val vms by viewModel.vms.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val hostInfo by viewModel.hostInfo.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val selectedDetailVmId by viewModel.selectedDetailVmId.collectAsStateWithLifecycle()
    val activeConsoleVmId by viewModel.activeConsoleVmId.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val isProbingVnc by viewModel.isProbingVnc.collectAsStateWithLifecycle()
    val lastVncProbe by viewModel.lastVncProbe.collectAsStateWithLifecycle()
    val configDirBytes by viewModel.configDirBytes.collectAsStateWithLifecycle()
    val isoInspections by viewModel.isoInspections.collectAsStateWithLifecycle()
    val isInspectingIso by viewModel.isInspectingIso.collectAsStateWithLifecycle()
    val installedEngines by viewModel.installedEngines.collectAsStateWithLifecycle()
    val vncState by viewModel.vncState.collectAsStateWithLifecycle()
    val vncFrameVersion by viewModel.vncFrameVersion.collectAsStateWithLifecycle()
    val autoConnectStatus by viewModel.autoConnectStatus.collectAsStateWithLifecycle()
    val isSavingSnapshot by viewModel.isSavingSnapshot.collectAsStateWithLifecycle()
    val showOnboarding by viewModel.showOnboarding.collectAsStateWithLifecycle()
    val componentsVerified by viewModel.componentsVerified.collectAsStateWithLifecycle()
    val verifyStatusTextAr by viewModel.verifyStatusTextAr.collectAsStateWithLifecycle()
    val bootConfigVersion by viewModel.bootConfigVersion.collectAsStateWithLifecycle()
    val turboTcgEnabled by viewModel.turboTcgEnabled.collectAsStateWithLifecycle()
    val rootKvmStatus by viewModel.rootKvmStatus.collectAsStateWithLifecycle()
    val isCheckingRoot by viewModel.isCheckingRoot.collectAsStateWithLifecycle()
    val rootKvmEnabled by viewModel.rootKvmEnabled.collectAsStateWithLifecycle()
    val rootPhantomFixEnabled by viewModel.rootPhantomFixEnabled.collectAsStateWithLifecycle()
    val rootBigCoreAffinityEnabled by viewModel.rootBigCoreAffinityEnabled.collectAsStateWithLifecycle()
    val rootPerfModeEnabled by viewModel.rootPerfModeEnabled.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeConsoleVm = remember(vms, activeConsoleVmId) {
        activeConsoleVmId?.let { id -> vms.firstOrNull { it.id == id } }
    }
    val selectedDetailVm = remember(vms, selectedDetailVmId) {
        selectedDetailVmId?.let { id -> vms.firstOrNull { it.id == id } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        when {
            activeConsoleVm != null -> {
                val isLiveConnected = vncState is com.example.data.system.VncConnectionState.Connected
                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = if (isLiveConnected) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = SlateCard,
                                contentColor = TextPrimary
                            )
                        }
                    }
                ) { innerPadding ->
                    DirectBootScreen(
                        vm = activeConsoleVm,
                        hostInfo = hostInfo,
                        isoInspection = isoInspections[activeConsoleVm.id],
                        isInspectingIso = isInspectingIso,
                        installedEngines = installedEngines,
                        vncState = vncState,
                        vncFrameVersion = vncFrameVersion,
                        vncBitmapProvider = { viewModel.vncBitmap },
                        autoConnectStatus = autoConnectStatus,
                        termuxScript = viewModel.buildQemuScript(activeConsoleVm),
                        onBack = viewModel::closeVmConsole,
                        onStopVm = { viewModel.stopVm(activeConsoleVm) },
                        onAttachIso = { uri -> viewModel.attachIsoToVm(activeConsoleVm, uri) },
                        onReinspectIso = { viewModel.inspectVmIso(activeConsoleVm) },
                        onStartOneTapBoot = { host, port -> viewModel.startOneTapBoot(activeConsoleVm, host, port) },
                        onCheckResume = viewModel::checkVncReadyOnResume,
                        onCancelAutoConnect = viewModel::cancelAutoConnect,
                        onConnectVnc = viewModel::connectVnc,
                        onDisconnectVnc = viewModel::disconnectVnc,
                        onSendPointer = viewModel::sendVncPointer,
                        onSendKey = viewModel::sendVncKey,
                        onSendKeyTap = viewModel::sendVncKeyTap,
                        onSendKeyCombo = viewModel::sendVncKeyCombo,
                        onRestartAndBootCd = viewModel::restartAndBootCd,
                        onSendText = viewModel::sendVncText,
                        onSendCtrlAltDel = viewModel::sendVncCtrlAltDel,
                        isSavingSnapshot = isSavingSnapshot,
                        onSaveFastSnapshot = { viewModel.saveFastSnapshot(activeConsoleVm) },
                        componentsVerified = componentsVerified,
                        verifyStatusTextAr = verifyStatusTextAr,
                        bootMode = remember(activeConsoleVm.id, bootConfigVersion) { viewModel.getBootMode(activeConsoleVm.id) },
                        bootPriority = remember(activeConsoleVm.id, bootConfigVersion) { viewModel.getBootPriority(activeConsoleVm.id) },
                        shareFolderEnabled = remember(activeConsoleVm.id, bootConfigVersion) { viewModel.isShareFolderEnabled(activeConsoleVm.id) },
                        onInstallComponents = viewModel::installComponents,
                        onVerifyComponents = { viewModel.verifyComponents(forceDeepTermuxCheck = true) },
                        onBootModeChanged = { mode -> viewModel.setBootMode(activeConsoleVm.id, mode) },
                        onBootPriorityChanged = { prio -> viewModel.setBootPriority(activeConsoleVm.id, prio) },
                        onShareFolderChanged = { enabled -> viewModel.setShareFolderEnabled(activeConsoleVm.id, enabled) },
                        onSendUefiShellBoot = viewModel::sendUefiShellBootCommand,
                        onAutoSaveSnapshot = { viewModel.autoSaveSnapshotIfConnected(activeConsoleVm) },
                        onRefreshEngines = viewModel::refreshHostInfo,
                        onShowMessage = viewModel::showMessage,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }

            selectedDetailVm != null -> {
                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = SlateCard,
                                contentColor = TextPrimary
                            )
                        }
                    }
                ) { innerPadding ->
                    VmDetailsScreen(
                        vm = selectedDetailVm,
                        hostInfo = hostInfo,
                        isProbingVnc = isProbingVnc,
                        lastVncProbe = lastVncProbe,
                        fullScript = viewModel.buildQemuScript(selectedDetailVm),
                        onBack = viewModel::closeVmDetails,
                        onOpenConsole = { viewModel.launchVmConsole(selectedDetailVm) },
                        onStopVm = { viewModel.stopVm(selectedDetailVm) },
                        onCloneVm = { viewModel.cloneVm(selectedDetailVm) },
                        onDeleteVm = { viewModel.deleteVm(selectedDetailVm) },
                        onTakeSnapshot = { title, desc -> viewModel.takeSnapshot(selectedDetailVm, title, desc) },
                        onSaveChanges = viewModel::updateVmSettings,
                        onAttachIso = { uri -> viewModel.attachIsoToVm(selectedDetailVm, uri) },
                        onEjectIso = { viewModel.ejectIsoFromVm(selectedDetailVm) },
                        onProbeVnc = viewModel::probeVnc,
                        onShowMessage = viewModel::showMessage,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    if (useRail) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            NavigationRail(
                                containerColor = CarbonSurface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentTab == item.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(item.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = WinSky,
                                            selectedTextColor = WinSky,
                                            indicatorColor = WinSky.copy(alpha = 0.16f),
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_${item.tab.route}")
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                MainTabContent(
                                    currentTab = currentTab,
                                    vms = vms,
                                    snapshots = snapshots,
                                    logs = logs,
                                    hostInfo = hostInfo,
                                    isInspectingIso = isInspectingIso,
                                    draft = draft,
                                    configDirBytes = configDirBytes,
                                    turboTcgEnabled = turboTcgEnabled,
                                    rootKvmStatus = rootKvmStatus,
                                    isCheckingRoot = isCheckingRoot,
                                    rootKvmEnabled = rootKvmEnabled,
                                    rootPhantomFixEnabled = rootPhantomFixEnabled,
                                    rootBigCoreAffinityEnabled = rootBigCoreAffinityEnabled,
                                    rootPerfModeEnabled = rootPerfModeEnabled,
                                    viewModel = viewModel,
                                    snackbarHostState = snackbarHostState,
                                    modifier = Modifier.widthIn(max = 760.dp)
                                )
                            }
                        }
                    } else {
                        Scaffold(
                            containerColor = ObsidianBg,
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = {
                                SnackbarHost(snackbarHostState) { data ->
                                    Snackbar(
                                        snackbarData = data,
                                        containerColor = SlateCard,
                                        contentColor = TextPrimary
                                    )
                                }
                            },
                            bottomBar = {
                                NavigationBar(
                                    containerColor = CarbonSurface,
                                    contentColor = WinSky,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    navItems.forEach { item ->
                                        val selected = currentTab == item.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(item.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = WinSky,
                                                selectedTextColor = WinSky,
                                                indicatorColor = WinSky.copy(alpha = 0.16f),
                                                unselectedIconColor = TextSecondary,
                                                unselectedTextColor = TextSecondary
                                            ),
                                            modifier = Modifier.testTag("nav_${item.tab.route}")
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            MainTabContent(
                                currentTab = currentTab,
                                vms = vms,
                                snapshots = snapshots,
                                logs = logs,
                                hostInfo = hostInfo,
                                isInspectingIso = isInspectingIso,
                                draft = draft,
                                configDirBytes = configDirBytes,
                                turboTcgEnabled = turboTcgEnabled,
                                rootKvmStatus = rootKvmStatus,
                                isCheckingRoot = isCheckingRoot,
                                rootKvmEnabled = rootKvmEnabled,
                                rootPhantomFixEnabled = rootPhantomFixEnabled,
                                rootBigCoreAffinityEnabled = rootBigCoreAffinityEnabled,
                                rootPerfModeEnabled = rootPerfModeEnabled,
                                viewModel = viewModel,
                                snackbarHostState = snackbarHostState,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }

        if (showOnboarding) {
            AlertDialog(
                onDismissRequest = viewModel::dismissOnboarding,
                containerColor = SlateCard,
                title = {
                    Text(
                        text = "مرحباً بك في WinBox VM",
                        color = TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "كيف يعمل التطبيق في 4 خطوات بسيطة:\n\n" +
                            "1) تنزيل المكونات (مرة واحدة فقط): ثبّت Termux من F-Droid ثم اضغط «تنزيل المكونات» لتجهيز محرك QEMU بالكامل.\n\n" +
                            "2) تحقق: اضغط زر «تحقق» للتأكد من جاهزية الملفات؛ إذا كانت جاهزة فلن يعيد التنزيل مجدداً.\n\n" +
                            "3) تشغيل: اختر أي نسخة ويندوز (.iso / .img / .vhd / .qcow2 قديمة أو جديدة أو معدّلة) واضغط «تشغيل». إذا ظهر لك UEFI Shell استخدم «CD أولاً» أو زر Skip Shell، ولنسخ XP/7/المعدّلة اختر Legacy BIOS.\n\n" +
                            "4) الحفظ وملفات الهاتف: يتم حفظ حالتك تلقائياً عند الخروج أو التصغير (وبعد انتهاء تثبيت الويندوز اختر «القرص الصلب أولاً» أو «حفظ فوري» كي لا يُعيد التثبيت). كما يتم مشاركة مجلد /storage/emulated/0/Download مباشرة بلا حدود حجم عبر فتح http://10.0.2.2:8080 داخل متصفح Windows.\n\n" +
                            "ملاحظة صادقة: أندرويد لا يتيح تسريع KVM للتطبيقات، لذا الإقلاع البارد بطيء لكن «حفظ فوري» يُسرّع الدخول التالي.",
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::dismissOnboarding,
                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = com.example.ui.theme.OnSkyDark)
                    ) {
                        Text("فهمت، لنبدأ")
                    }
                }
            )
        }
    }
}

@Composable
private fun MainTabContent(
    currentTab: AppTab,
    vms: List<com.example.data.local.VirtualMachineEntity>,
    snapshots: List<com.example.data.local.VmSnapshotEntity>,
    logs: List<com.example.data.local.VmLogEntity>,
    hostInfo: com.example.data.model.HostHardwareInfo,
    isInspectingIso: Boolean,
    draft: com.example.ui.viewmodel.VmWizardDraft,
    configDirBytes: Long,
    turboTcgEnabled: Boolean,
    rootKvmStatus: com.example.data.system.RootKvmStatus,
    isCheckingRoot: Boolean,
    rootKvmEnabled: Boolean,
    rootPhantomFixEnabled: Boolean,
    rootBigCoreAffinityEnabled: Boolean,
    rootPerfModeEnabled: Boolean,
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = currentTab,
        label = "tabCrossfade",
        modifier = modifier.fillMaxSize()
    ) { tab ->
        when (tab) {
            AppTab.MACHINES -> MachinesScreen(
                vms = vms,
                hostInfo = hostInfo,
                isInspectingIso = isInspectingIso,
                onRefreshHost = viewModel::refreshHostInfo,
                onQuickBootIso = viewModel::quickPickAndBootIso,
                onNavigateCreate = { viewModel.selectTab(AppTab.CREATE) },
                onOpenConsole = viewModel::launchVmConsole,
                onOpenDetails = viewModel::openVmDetails,
                onPauseVm = viewModel::pauseVm,
                onResumeVm = viewModel::resumeVm,
                onStopVm = viewModel::stopVm,
                onCloneVm = viewModel::cloneVm,
                onDeleteVm = viewModel::deleteVm,
                onTakeSnapshot = viewModel::takeSnapshot,
                turboTcgEnabled = turboTcgEnabled,
                onTurboTcgChanged = viewModel::setTurboTcgEnabled,
                onTuneSpecsClick = viewModel::optimizePrimaryVmForSpeed,
                onShowMessage = viewModel::showMessage
            )

            AppTab.CREATE -> CreateVmScreen(
                draft = draft,
                hostInfo = hostInfo,
                onSelectPreset = viewModel::selectPreset,
                onUpdateDraft = viewModel::updateDraft,
                onIsoPicked = viewModel::handleIsoPickedForDraft,
                onCreateVm = viewModel::createVmFromDraft,
                onShowMessage = viewModel::showMessage
            )

            AppTab.SNAPSHOTS -> SnapshotsScreen(
                snapshots = snapshots,
                vms = vms,
                configDirBytes = configDirBytes,
                onRestoreSnapshot = viewModel::restoreSnapshot,
                onDeleteSnapshot = viewModel::deleteSnapshot
            )

            AppTab.HOST -> HostScreen(
                hostInfo = hostInfo,
                configDirBytes = configDirBytes,
                logs = logs,
                onRefresh = viewModel::refreshHostInfo,
                onClearLogs = viewModel::clearLogs
            )

            AppTab.SETTINGS -> SettingsScreen(
                rootKvmStatus = rootKvmStatus,
                isCheckingRoot = isCheckingRoot,
                turboTcgEnabled = turboTcgEnabled,
                rootKvmEnabled = rootKvmEnabled,
                rootPhantomFixEnabled = rootPhantomFixEnabled,
                rootBigCoreAffinityEnabled = rootBigCoreAffinityEnabled,
                rootPerfModeEnabled = rootPerfModeEnabled,
                onCheckRoot = viewModel::checkRootAndKvm,
                onApplyPhantomFixRoot = viewModel::applyRootPhantomFix,
                onTurboTcgChanged = viewModel::setTurboTcgEnabled,
                onRootKvmChanged = viewModel::setRootKvmEnabled,
                onRootPhantomFixChanged = viewModel::setRootPhantomFixEnabled,
                onRootBigCoreAffinityChanged = viewModel::setRootBigCoreAffinityEnabled,
                onRootPerfModeChanged = viewModel::setRootPerfModeEnabled,
                onResetOnboarding = viewModel::resetOnboarding,
                onShowMessage = viewModel::showMessage
            )
        }
    }
}
