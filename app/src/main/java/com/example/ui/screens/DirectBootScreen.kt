package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BootMode
import com.example.data.local.BootPriority
import com.example.data.local.VirtualMachineEntity
import com.example.data.model.HostHardwareInfo
import com.example.data.model.OsPreset
import com.example.data.system.EngineLauncher
import com.example.data.system.InstalledEngine
import com.example.data.system.IsoInspectionResult
import com.example.data.system.VncConnectionState
import com.example.ui.components.LtrText
import com.example.ui.components.QemuCodeCard
import com.example.ui.components.WindowsLogoMark
import com.example.ui.components.formatBytesHuman
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnSkyDark
import com.example.ui.theme.PowerRose
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StandbyAmber
import com.example.ui.theme.TerminalBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky
import com.example.ui.viewmodel.AutoConnectStatus

@Composable
fun DirectBootScreen(
    vm: VirtualMachineEntity,
    hostInfo: HostHardwareInfo,
    isoInspection: IsoInspectionResult?,
    isInspectingIso: Boolean,
    installedEngines: List<InstalledEngine>,
    vncState: VncConnectionState,
    vncFrameVersion: Long,
    vncBitmapProvider: () -> Bitmap?,
    autoConnectStatus: AutoConnectStatus,
    termuxScript: String,
    onBack: () -> Unit,
    onStopVm: () -> Unit,
    onAttachIso: (Uri) -> Unit,
    onReinspectIso: () -> Unit,
    onStartOneTapBoot: (String, Int) -> Unit,
    onCheckResume: (String, Int) -> Unit,
    onCancelAutoConnect: () -> Unit,
    onConnectVnc: (String, Int) -> Unit,
    onDisconnectVnc: () -> Unit,
    onSendPointer: (Int, Int, Int) -> Unit,
    onSendKey: (Int, Boolean) -> Unit,
    onSendKeyTap: (Int) -> Unit,
    onSendKeyCombo: (IntArray) -> Unit,
    onRestartAndBootCd: () -> Unit,
    onSendText: (String) -> Unit,
    onSendCtrlAltDel: () -> Unit,
    isSavingSnapshot: Boolean = false,
    onSaveFastSnapshot: () -> Unit = {},
    componentsVerified: Boolean = false,
    verifyStatusTextAr: String = "",
    bootMode: BootMode = BootMode.AUTO,
    bootPriority: BootPriority = BootPriority.AUTO,
    shareFolderEnabled: Boolean = true,
    onInstallComponents: () -> Unit = {},
    onVerifyComponents: () -> Unit = {},
    onBootModeChanged: (BootMode) -> Unit = {},
    onBootPriorityChanged: (BootPriority) -> Unit = {},
    onShareFolderChanged: (Boolean) -> Unit = {},
    onSendUefiShellBoot: () -> Unit = {},
    onAutoSaveSnapshot: () -> Unit = {},
    onRefreshEngines: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiveConnected = vncState is VncConnectionState.Connected

    // Completely absorb the system Back button/gesture while Windows is live so users never exit by accident.
    // Users can still exit intentionally using the top bar Back/Power buttons after exiting fullscreen.
    BackHandler(enabled = true) {
        if (!isLiveConnected) {
            onBack()
        } else {
            onShowMessage("تم تعطيل زر الرجوع داخل الويندوز — استخدم زر القائمة العلوية للخروج")
        }
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val clipboard = LocalClipboardManager.current
    val preset = remember(vm.osPresetKey) { OsPreset.fromKey(vm.osPresetKey) }

    var hostInput by remember(vm.id) { mutableStateOf(vm.vncHost) }
    var portInput by remember(vm.id) { mutableStateOf(vm.vncPort.toString()) }
    var showKeyboardBar by remember { mutableStateOf(false) }
    var isFullscreen by remember { mutableStateOf(true) }
    var stretchFill by remember { mutableStateOf(true) }
    var forceLandscape by remember { mutableStateOf(true) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var showBootCdConfirm by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var textToSend by remember { mutableStateOf("") }
    DisposableEffect(isLiveConnected, forceLandscape, isFullscreen, activity) {
        val window = activity?.window
        if (isLiveConnected && forceLandscape) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (window != null) {
            if (isLiveConnected) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            if (isLiveConnected && isFullscreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window?.let {
                it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowInsetsControllerCompat(it, it.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val isoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onAttachIso(uri)
    }

    var pendingBootTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, vm.id, hostInput, portInput) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    onCheckResume(hostInput, portInput.toIntOrNull() ?: vm.vncPort)
                }
                Lifecycle.Event.ON_STOP -> {
                    onAutoSaveSnapshot()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val termuxInstalled = remember(installedEngines) {
        installedEngines.any { it.packageName == "com.termux" && it.isInstalled }
    }
    val hasTermuxPermission = {
        androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            "com.termux.permission.RUN_COMMAND"
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    val termuxPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingBootTarget ?: (hostInput to (portInput.toIntOrNull() ?: vm.vncPort))
        pendingBootTarget = null
        if (!granted) {
            onShowMessage("تم فتح Termux مع نسخ السكربت — امنح إذن التشغيل التلقائي لاحقاً إن أردت")
        }
        onStartOneTapBoot(target.first, target.second)
    }

    val launchTermuxAndConnect: (String, Int) -> Unit = { host, port ->
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        val cleanPort = port.coerceIn(1, 65535)
        if (termuxInstalled && !hasTermuxPermission()) {
            pendingBootTarget = cleanHost to cleanPort
            termuxPermissionLauncher.launch("com.termux.permission.RUN_COMMAND")
        } else {
            onStartOneTapBoot(cleanHost, cleanPort)
        }
    }

    val oneTimeEnableCmd = "mkdir -p ~/.termux && echo \"allow-external-apps=true\" >> ~/.termux/termux.properties && termux-reload-settings"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Clean Top Header (hidden during true fullscreen live display)
        if (!(isLiveConnected && isFullscreen)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .statusBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("direct_boot_back")
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = vm.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dotColor = when {
                        vncState is VncConnectionState.Connected -> HyperEmerald
                        autoConnectStatus.active || vncState is VncConnectionState.Connecting -> StandbyAmber
                        vncState is VncConnectionState.Error -> PowerRose
                        else -> TextMuted
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = when {
                            vncState is VncConnectionState.Connected ->
                                "${vncState.width}x${vncState.height} • ${vncState.fpsEstimate} FPS"
                            autoConnectStatus.active -> "جارٍ التشغيل والاتصال تلقائياً..."
                            vncState is VncConnectionState.Connecting -> "جارٍ الاتصال..."
                            else -> "جاهز للتشغيل"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = dotColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (termuxInstalled) {
                IconButton(
                    onClick = { EngineLauncher.launchPackage(context, "com.termux") },
                    modifier = Modifier.testTag("open_termux_topbar")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = "فتح Termux",
                        tint = HyperEmerald
                    )
                }
            }
            if (vncState is VncConnectionState.Connected) {
                IconButton(
                    onClick = onSaveFastSnapshot,
                    enabled = !isSavingSnapshot,
                    modifier = Modifier.testTag("topbar_fast_save_button")
                ) {
                    if (isSavingSnapshot) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = HyperEmerald)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Bolt,
                            contentDescription = "حفظ الحالة للدخول السريع",
                            tint = HyperEmerald
                        )
                    }
                }
                IconButton(
                    onClick = { forceLandscape = !forceLandscape },
                    modifier = Modifier.testTag("toggle_landscape_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ScreenRotation,
                        contentDescription = if (forceLandscape) "التبديل للوضع العمودي" else "التبديل للوضع الأفقي",
                        tint = if (forceLandscape) WinSky else TextSecondary
                    )
                }
                IconButton(onClick = { isFullscreen = !isFullscreen }) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = if (isFullscreen) "إنهاء ملء الشاشة" else "ملء الشاشة",
                        tint = TextPrimary
                    )
                }
                IconButton(onClick = { showKeyboardBar = !showKeyboardBar }) {
                    Icon(Icons.Outlined.Keyboard, contentDescription = "لوحة المفاتيح", tint = WinSky)
                }
                IconButton(onClick = onDisconnectVnc) {
                    Icon(Icons.Outlined.LinkOff, contentDescription = "قطع الاتصال", tint = StandbyAmber)
                }
            }
            IconButton(
                onClick = { showStopConfirm = true },
                modifier = Modifier.testTag("direct_boot_stop")
            ) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = "إيقاف", tint = PowerRose)
            }
        }
        }

        // LIVE VNC FRAMEBUFFER MODE
        if (vncState is VncConnectionState.Connected) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(TerminalBg)
            ) {
                LiveVncDisplayPane(
                    vncState = vncState,
                    frameVersion = vncFrameVersion,
                    stretchFill = stretchFill,
                    bitmapProvider = vncBitmapProvider,
                    onPointerAction = { nx, ny, mask ->
                        val px = (nx * vncState.width).toInt()
                        val py = (ny * vncState.height).toInt()
                        onSendPointer(px, py, mask)
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isFullscreen) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianBg.copy(alpha = 0.58f),
                            border = BorderStroke(1.dp, HairlineBorder.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                // Live FPS indicator so users can immediately see if QEMU is actively rendering
                                val fpsAlive = vncState.fpsEstimate > 0
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (fpsAlive) HyperEmerald else StandbyAmber)
                                    )
                                    Text(
                                        text = "${vncState.fpsEstimate} FPS",
                                        color = if (fpsAlive) HyperEmerald else StandbyAmber,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(
                                    onClick = { onConnectVnc(hostInput, portInput.toIntOrNull() ?: vm.vncPort) },
                                    modifier = Modifier.testTag("fullscreen_refresh_vnc")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "تحديث الشاشة",
                                        tint = WinSky,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                TextButton(
                                    onClick = onSaveFastSnapshot,
                                    enabled = !isSavingSnapshot,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("fullscreen_fast_save_button")
                                ) {
                                    if (isSavingSnapshot) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = HyperEmerald
                                        )
                                    } else {
                                        Icon(
                                            Icons.Outlined.Bolt,
                                            contentDescription = "حفظ الحالة للدخول السريع",
                                            tint = HyperEmerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isSavingSnapshot) "جارٍ الحفظ" else "حفظ فوري",
                                        color = HyperEmerald,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(
                                    onClick = { showBootCdConfirm = true },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("fullscreen_boot_cd_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.Replay,
                                        contentDescription = "إعادة الإقلاع من القرص",
                                        tint = StandbyAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restart CD", color = StandbyAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(
                                    onClick = { stretchFill = !stretchFill },
                                    modifier = Modifier.testTag("fullscreen_stretch_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AspectRatio,
                                        contentDescription = if (stretchFill) "أبعاد أصلية" else "ملء العرض",
                                        tint = if (stretchFill) WinSky else TextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { isFullscreen = false },
                                    modifier = Modifier.testTag("exit_fullscreen_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FullscreenExit,
                                        contentDescription = "إظهار الأدوات",
                                        tint = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showKeyboardBar && !isFullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CarbonSurface)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = textToSend,
                        onValueChange = { textToSend = it },
                        placeholder = { Text("اكتب نصاً لإرساله إلى Windows...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (textToSend.isNotEmpty()) {
                            onSendText(textToSend)
                            textToSend = ""
                        }
                    }) {
                        Icon(Icons.Outlined.Send, contentDescription = "إرسال", tint = WinSky)
                    }
                }
            }

            if (!isFullscreen) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarbonSurface)
                            .navigationBarsPadding()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpecialVncKey("Skip Shell", accent = HyperEmerald) {
                            onSendUefiShellBoot()
                        }
                        SpecialVncKey("Restart CD", accent = StandbyAmber) {
                            showBootCdConfirm = true
                        }
                        SpecialVncKey("Space", accent = WinSky) {
                            onSendKeyTap(0x0020)
                        }
                        SpecialVncKey("Enter", accent = WinSky) {
                            onSendKeyTap(0xFF0D)
                        }
                        SpecialVncKey("Ctrl+Alt+Del", accent = PowerRose) {
                            onSendCtrlAltDel()
                        }
                        SpecialVncKey("Shift+F10") {
                            onSendKeyCombo(intArrayOf(0xFFE1, 0xFFC7))
                        }
                        SpecialVncKey("F12 Boot") {
                            onSendKeyTap(0xFFC9)
                        }
                        SpecialVncKey("Esc") {
                            onSendKeyTap(0xFF1B)
                        }
                        SpecialVncKey("Tab") {
                            onSendKeyTap(0xFF09)
                        }
                        SpecialVncKey("Bksp") {
                            onSendKeyTap(0xFF08)
                        }
                        SpecialVncKey("Win") {
                            onSendKeyTap(0xFFEB)
                        }
                        SpecialVncKey("Alt+Tab") {
                            onSendKeyCombo(intArrayOf(0xFFE9, 0xFF09))
                        }
                        SpecialVncKey("Alt+F4") {
                            onSendKeyCombo(intArrayOf(0xFFE9, 0xFFC1))
                        }
                        SpecialVncKey("TaskMgr") {
                            onSendKeyCombo(intArrayOf(0xFFE3, 0xFFE1, 0xFF1B))
                        }
                    }
                }
            }
        } else {
            // BEGINNER-FIRST ONE-TAP BOOT UI
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero One-Tap Launcher Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SlateCard,
                        border = BorderStroke(1.dp, WinSky.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            WindowsLogoMark(preset = preset, size = 60.dp)
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = vm.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = when {
                                        isoInspection?.isValidIso9660 == true ->
                                            "ملف ISO جاهز للإقلاع • ${formatBytesHuman(isoInspection.sizeBytes)}"
                                        !vm.isoName.isNullOrBlank() ->
                                            "${vm.isoName} (${formatBytesHuman(vm.isoSizeBytes)})"
                                        else -> "اختر ملف Windows ISO للبدء"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isoInspection?.isValidIso9660 == true) HyperEmerald else TextSecondary
                                )
                            }

                            val ramWarning = when {
                                vm.ramMb < 3072 && vm.archKey == "X86_64" ->
                                    "تحذير: الذاكرة الحالية (${vm.ramMb} MB) قليلة جداً لويندوز 10/11 وقد تسبب تعليق شاشة Getting ready! ارفعها إلى 4096–6144 MB."
                                hostInfo.totalRamMb > 0 && vm.ramMb > (hostInfo.totalRamMb * 0.75).toInt() ->
                                    "تحذير: الذاكرة (${vm.ramMb} MB) تتجاوز 75% من رام الهاتف وقد يغلق النظام Termux فجأة. الأفضل 4096–6144 MB."
                                else -> null
                            }
                            if (ramWarning != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StandbyAmber.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, StandbyAmber.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = ramWarning,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StandbyAmber,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            if (autoConnectStatus.active) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CarbonSurface)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.5.dp,
                                        color = WinSky
                                    )
                                    Text(
                                        text = autoConnectStatus.statusTextAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onCancelAutoConnect,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("إيقاف", color = TextSecondary)
                                    }
                                }
                            } else {
                                // THREE CLEAR PRIMARY BUTTONS: Download Components / Verify / Run
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onInstallComponents,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("install_components_button"),
                                        contentPadding = PaddingValues(horizontal = 6.dp),
                                        border = BorderStroke(1.dp, WinSky.copy(alpha = 0.65f))
                                    ) {
                                        Icon(Icons.Outlined.Download, null, tint = WinSky, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("تنزيل المكونات", color = WinSky, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = onVerifyComponents,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("verify_components_button"),
                                        contentPadding = PaddingValues(horizontal = 6.dp),
                                        border = BorderStroke(1.dp, if (componentsVerified) HyperEmerald else StandbyAmber.copy(alpha = 0.65f))
                                    ) {
                                        Icon(
                                            if (componentsVerified) Icons.Outlined.CheckCircle else Icons.Outlined.Verified,
                                            null,
                                            tint = if (componentsVerified) HyperEmerald else StandbyAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "تحقق",
                                            color = if (componentsVerified) HyperEmerald else StandbyAmber,
                                            fontSize = 11.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (verifyStatusTextAr.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (componentsVerified) HyperEmerald.copy(alpha = 0.14f) else StandbyAmber.copy(alpha = 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (componentsVerified) HyperEmerald.copy(alpha = 0.45f) else StandbyAmber.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = verifyStatusTextAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (componentsVerified) HyperEmerald else StandbyAmber,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                if (vm.isoName.isNullOrBlank()) {
                                    Button(
                                        onClick = { isoLauncher.launch(arrayOf("*/*")) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .testTag("direct_boot_pick_iso"),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                                    ) {
                                        Icon(Icons.Outlined.Album, null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("اختيار ملف Windows (.iso/.img/.vhd)", style = MaterialTheme.typography.titleMedium)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            launchTermuxAndConnect(hostInput, portInput.toIntOrNull() ?: vm.vncPort)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp)
                                            .testTag("one_tap_boot_button"),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (termuxInstalled) HyperEmerald else WinSky,
                                            contentColor = OnSkyDark
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (termuxInstalled) Icons.Rounded.PlayArrow else Icons.Outlined.Download,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (termuxInstalled) "تشغيل" else "تثبيت المحرك (Termux)",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }

                                    // Compact Boot Mode + Boot Priority + Share Folder controls
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CarbonSurface)
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("نمط الإقلاع (يدعم XP/7/10/11 والمعدّل)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            BootMode.entries.forEach { mode ->
                                                FilterChip(
                                                    selected = bootMode == mode,
                                                    onClick = { onBootModeChanged(mode) },
                                                    label = { Text(mode.labelAr, fontSize = 11.sp) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = WinSky.copy(alpha = 0.2f),
                                                        selectedLabelColor = WinSky
                                                    )
                                                )
                                            }
                                        }
                                        Text("أولوية الإقلاع (استخدم CD أولاً إن ظهر UEFI Shell)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            BootPriority.entries.forEach { prio ->
                                                FilterChip(
                                                    selected = bootPriority == prio,
                                                    onClick = { onBootPriorityChanged(prio) },
                                                    label = { Text(prio.labelAr, fontSize = 11.sp) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = HyperEmerald.copy(alpha = 0.2f),
                                                        selectedLabelColor = HyperEmerald
                                                    )
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Outlined.Folder, null, tint = WinSky, modifier = Modifier.size(16.dp))
                                                Column {
                                                    Text(
                                                        "مشاركة مجلد Download بلا حدود",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = TextPrimary
                                                    )
                                                    Text(
                                                        "/storage/emulated/0/Download ← http://10.0.2.2:8080",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    clipboard.setText(AnnotatedString("http://10.0.2.2:8080"))
                                                    onShowMessage("تم نسخ رابط مجلد Download: http://10.0.2.2:8080 — افتحه في متصفح Windows")
                                                },
                                                modifier = Modifier.testTag("copy_download_share_url")
                                            ) {
                                                Icon(
                                                    Icons.Outlined.ContentCopy,
                                                    contentDescription = "نسخ رابط مجلد Download",
                                                    tint = WinSky,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Switch(
                                                checked = shareFolderEnabled,
                                                onCheckedChange = onShareFolderChanged
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { isoLauncher.launch(arrayOf("*/*")) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Album, null, tint = WinSky, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("تغيير الملف", color = WinSky)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                launchTermuxAndConnect(hostInput, portInput.toIntOrNull() ?: vm.vncPort)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Lan, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("عرض مباشر", color = TextPrimary)
                                        }
                                    }
                                }
                            }

                            if (!autoConnectStatus.active && autoConnectStatus.statusTextAr.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = StandbyAmber.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, StandbyAmber.copy(alpha = 0.45f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = autoConnectStatus.statusTextAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StandbyAmber
                                        )
                                        if (termuxInstalled) {
                                            Text(
                                                text = "للتشغيل التلقائي بدون لصق: فعّل «الظهور فوق التطبيقات الأخرى» من إعدادات Termux ثم نفّذ «تفعيل تلقائي» مرة واحدة.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val script = EngineLauncher.buildOneShotTermuxBootScript(
                                                            vm = vm,
                                                            overrideHost = hostInput.trim().ifBlank { "127.0.0.1" },
                                                            overridePort = portInput.toIntOrNull() ?: vm.vncPort,
                                                            bootMode = bootMode,
                                                            bootPriority = bootPriority,
                                                            shareFolderEnabled = shareFolderEnabled,
                                                            skipInstallCheck = componentsVerified
                                                        )
                                                        clipboard.setText(AnnotatedString(script))
                                                        EngineLauncher.launchPackage(context, "com.termux")
                                                        onShowMessage("تم فتح Termux ونسخ السكربت المحدّث — الصقه واضغط Enter")
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                ) {
                                                    Icon(Icons.Outlined.OpenInNew, null, tint = HyperEmerald, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("فتح Termux", color = HyperEmerald)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(oneTimeEnableCmd))
                                                        EngineLauncher.launchPackage(context, "com.termux")
                                                        onShowMessage("تم نسخ أمر التفعيل — الصقه في Termux مرة واحدة")
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                ) {
                                                    Text("تفعيل تلقائي", color = WinSky)
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    EngineLauncher.openTermuxAppSettings(context)
                                                    onShowMessage("فعّل خيار «الظهور فوق التطبيقات الأخرى» لتعمل أوامر الخلفية تلقائياً")
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("open_termux_settings_button")
                                            ) {
                                                Icon(Icons.Outlined.Settings, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("إعدادات Termux (الظهور فوق التطبيقات)", color = TextPrimary)
                                            }
                                        }
                                    }
                                }
                            }

                            if (vncState is VncConnectionState.Error) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = PowerRose.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, PowerRose.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.ErrorOutline, null, tint = PowerRose)
                                        Text(
                                            text = vncState.messageAr,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick ISO Verification Summary
                if (isInspectingIso || isoInspection != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Verified, null, tint = HyperEmerald, modifier = Modifier.size(18.dp))
                                    Text("نتيجة فحص ملف Windows", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                }
                                if (isInspectingIso) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = WinSky)
                                } else if (isoInspection != null) {
                                    IsoDetailRow(
                                        "نوع النسخة",
                                        when {
                                            isoInspection.isOfficialMicrosoftHint -> "رسمية (Microsoft)"
                                            isoInspection.isCustomModifiedHint -> "معدّلة / مخصصة"
                                            else -> "مخصصة (Custom ISO)"
                                        }
                                    )
                                    IsoDetailRow(
                                        "أوضاع الإقلاع",
                                        buildList {
                                            if (isoInspection.supportsUefiBoot) add("UEFI")
                                            if (isoInspection.supportsBiosBoot) add("BIOS")
                                            if (isoInspection.hasUdfBridgeHint) add("UDF")
                                        }.joinToString(" + ").ifBlank { "قياسي" }
                                    )
                                    IsoDetailRow(
                                        "المعمارية",
                                        "${isoInspection.detectedArch.label}${if (isoInspection.is64BitDetected) " ✓ 64-bit" else ""}"
                                    )
                                    Text(
                                        text = isoInspection.statusSummaryAr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isoInspection.isValidIso9660) HyperEmerald else StandbyAmber
                                    )
                                }
                            }
                        }
                    }
                }

                // Clear beginner note about single-time Termux background engine
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CarbonSurface,
                        border = BorderStroke(1.dp, WinSky.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "كيف يعمل التشغيل بضغطة واحدة؟",
                                style = MaterialTheme.typography.titleSmall,
                                color = WinSky
                            )
                            Text(
                                text = "لا يسمح نظام أندرويد بدمج نواة QEMU الكاملة داخل تطبيق واحد من المتجر أو تحميلها تلقائياً بالخلفية. لذا نستخدم Termux كمحرك صامت في الخلفية: ثبّته وفعّل التشغيل التلقائي مرة واحدة فقط، وبعدها كل ما عليك فعله هو اختيار الويندوز والضغط على «تشغيل Windows مباشرة» ليفتح هنا تلقائياً دون التنقل بين البرامج.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Collapsible Advanced / Manual Setup Section
                item {
                    Surface(
                        onClick = { showAdvanced = !showAdvanced },
                        shape = RoundedCornerShape(16.dp),
                        color = SlateCard,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Settings, null, tint = WinSky, modifier = Modifier.size(18.dp))
                                Text("إعدادات متقدمة (تفعيل الخلفية والسكربت اليدوي)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            }
                            Icon(
                                imageVector = if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            QemuCodeCard(
                                title = "إعداد التشغيل الصامت في Termux (مرة واحدة فقط)",
                                code = oneTimeEnableCmd,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(oneTimeEnableCmd))
                                    onShowMessage("تم نسخ أمر التفعيل — الصقه داخل Termux مرة واحدة")
                                },
                                onShare = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, oneTimeEnableCmd)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة"))
                                }
                            )

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SlateCard,
                                border = BorderStroke(1.dp, HairlineBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("المحركات المكتشفة على جهازك", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        TextButton(onClick = onRefreshEngines) {
                                            Text("تحديث", color = WinSky)
                                        }
                                    }
                                    installedEngines.forEach { engine ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(CarbonSurface)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(engine.displayName, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                            if (engine.isInstalled) {
                                                TextButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(termuxScript))
                                                        EngineLauncher.launchPackage(context, engine.packageName)
                                                        onShowMessage("تم فتح ${engine.displayName} ونسخ السكربت")
                                                    }
                                                ) {
                                                    Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(15.dp), tint = HyperEmerald)
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("فتح", color = HyperEmerald)
                                                }
                                            } else {
                                                Text("غير مثبّت", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SlateCard,
                                border = BorderStroke(1.dp, HairlineBorder)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("عنوان اتصال VNC اليدوي", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = hostInput,
                                            onValueChange = { hostInput = it },
                                            label = { Text("Host") },
                                            singleLine = true,
                                            modifier = Modifier.weight(2f)
                                        )
                                        OutlinedTextField(
                                            value = portInput,
                                            onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                                            label = { Text("Port") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            launchTermuxAndConnect(hostInput, portInput.toIntOrNull() ?: vm.vncPort)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("connect_live_vnc_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                                    ) {
                                        Text(
                                            if (termuxInstalled) "اتصال الآن (تشغيل Termux تلقائياً)" else "اتصال الآن"
                                        )
                                    }
                                }
                            }

                            QemuCodeCard(
                                title = "سكربت الإقلاع اليدوي (${vm.name})",
                                code = termuxScript,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(termuxScript))
                                    onShowMessage("تم نسخ سكربت الإقلاع")
                                },
                                onShare = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, termuxScript)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة"))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            containerColor = SlateCard,
            title = { Text("إنهاء الجلسة؟", color = TextPrimary) },
            text = {
                Text(
                    "جميع ملفاتك وإعداداتك داخل القرص الافتراضي (${vm.diskPath.substringAfterLast('/')}) تبقى محفوظة بشكل دائم ولا تُحذف. للخروج الآمن مع بقاء الجلسة تعمل في الخلفية اضغط زر الرجوع.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStopConfirm = false
                        onStopVm()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PowerRose)
                ) {
                    Text("إيقاف الجلسة", color = TextPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("البقاء", color = WinSky)
                }
            }
        )
    }

    if (showBootCdConfirm) {
        AlertDialog(
            onDismissRequest = { showBootCdConfirm = false },
            containerColor = SlateCard,
            title = { Text("إعادة الإقلاع من القرص؟", color = TextPrimary) },
            text = {
                Text(
                    "تنبيه: إذا كانت دائرة التحميل البيضاء تدور أسفل شعار TianoCore، فهذا يعني أن Windows 11 بدأ الإقلاع بالفعل. إعادة الإقلاع ستلغي التقدم الحالي وتبدأ من الصفر. استخدم هذا الخيار فقط إذا ظهرت رسالة Start PXE over IPv4.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBootCdConfirm = false
                        onRestartAndBootCd()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StandbyAmber)
                ) {
                    Text("إعادة الإقلاع", color = OnSkyDark)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBootCdConfirm = false }) {
                    Text("إلغاء والانتظار", color = HyperEmerald)
                }
            }
        )
    }
}

@Composable
private fun LiveVncDisplayPane(
    vncState: VncConnectionState.Connected,
    frameVersion: Long,
    stretchFill: Boolean,
    bitmapProvider: () -> Bitmap?,
    onPointerAction: (Float, Float, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var lastPos by remember { mutableStateOf(Offset.Zero) }
    val bitmap = remember(frameVersion) { bitmapProvider() }
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier.background(TerminalBg),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null && imageBitmap != null) {
                val bmpW = bitmap.width.coerceAtLeast(1)
                val bmpH = bitmap.height.coerceAtLeast(1)
                val targetRatio = bmpW.toFloat() / bmpH.toFloat()
                val containerRatio = if (maxHeight > 0.dp) maxWidth / maxHeight else targetRatio
                val imageModifier = if (stretchFill) {
                    Modifier.fillMaxSize()
                } else if (containerRatio > targetRatio) {
                    Modifier
                        .height(maxHeight)
                        .width(maxHeight * targetRatio)
                } else {
                    Modifier
                        .width(maxWidth)
                        .height(maxWidth / targetRatio)
                }

                Canvas(
                    modifier = imageModifier
                        .pointerInput(bmpW, bmpH) {
                            detectTapGestures(
                                onTap = { offset ->
                                    if (size.width > 0 && size.height > 0) {
                                        val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val ny = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        onPointerAction(nx, ny, 1)
                                        onPointerAction(nx, ny, 0)
                                    }
                                },
                                onDoubleTap = { offset ->
                                    if (size.width > 0 && size.height > 0) {
                                        val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val ny = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        onPointerAction(nx, ny, 1); onPointerAction(nx, ny, 0)
                                        onPointerAction(nx, ny, 1); onPointerAction(nx, ny, 0)
                                    }
                                },
                                onLongPress = { offset ->
                                    if (size.width > 0 && size.height > 0) {
                                        val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        val ny = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                        onPointerAction(nx, ny, 4)
                                        onPointerAction(nx, ny, 0)
                                    }
                                }
                            )
                        }
                        .pointerInput(bmpW, bmpH) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    lastPos = start
                                    if (size.width > 0 && size.height > 0) {
                                        onPointerAction(
                                            (start.x / size.width.toFloat()).coerceIn(0f, 1f),
                                            (start.y / size.height.toFloat()).coerceIn(0f, 1f),
                                            1
                                        )
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    lastPos = change.position
                                    if (size.width > 0 && size.height > 0) {
                                        onPointerAction(
                                            (change.position.x / size.width.toFloat()).coerceIn(0f, 1f),
                                            (change.position.y / size.height.toFloat()).coerceIn(0f, 1f),
                                            1
                                        )
                                    }
                                },
                                onDragEnd = {
                                    if (size.width > 0 && size.height > 0) {
                                        onPointerAction(
                                            (lastPos.x / size.width.toFloat()).coerceIn(0f, 1f),
                                            (lastPos.y / size.height.toFloat()).coerceIn(0f, 1f),
                                            0
                                        )
                                    }
                                },
                                onDragCancel = {
                                    if (size.width > 0 && size.height > 0) {
                                        onPointerAction(
                                            (lastPos.x / size.width.toFloat()).coerceIn(0f, 1f),
                                            (lastPos.y / size.height.toFloat()).coerceIn(0f, 1f),
                                            0
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    // Read frameVersion inside draw phase so Compose skips layout/recomposition churn
                    @Suppress("UNUSED_EXPRESSION")
                    frameVersion
                    drawImage(
                        image = imageBitmap,
                        dstSize = IntSize(
                            size.width.toInt().coerceAtLeast(1),
                            size.height.toInt().coerceAtLeast(1)
                        )
                    )
                }
            } else {
                CircularProgressIndicator(color = WinSky)
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun IsoDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CarbonSurface)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        LtrText(
            text = value,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            useMono = true,
            maxLines = 1
        )
    }
}

@Composable
private fun SpecialVncKey(
    label: String,
    accent: Color? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = accent?.copy(alpha = 0.16f) ?: ElevatedSlate,
        border = BorderStroke(1.dp, accent?.copy(alpha = 0.55f) ?: HairlineBorder),
        modifier = Modifier.height(48.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            LtrText(
                text = label,
                color = accent ?: TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                useMono = true
            )
        }
    }
}
