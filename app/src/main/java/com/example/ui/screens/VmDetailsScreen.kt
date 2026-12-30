package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Eject
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VirtualMachineEntity
import com.example.data.model.CpuArch
import com.example.data.model.DisplayDriver
import com.example.data.model.HostHardwareInfo
import com.example.data.model.NetworkAdapter
import com.example.data.model.OsPreset
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController
import com.example.data.model.VmStatus
import com.example.data.model.VncProbeResult
import com.example.data.system.QemuCommandBuilder
import com.example.ui.components.LtrText
import com.example.ui.components.QemuCodeCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VmSpecChip
import com.example.ui.components.WindowsLogoMark
import com.example.ui.components.formatBytesHuman
import com.example.ui.components.formatTimestampArabic
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnSkyDark
import com.example.ui.theme.PowerRose
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StandbyAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky

@Composable
fun VmDetailsScreen(
    vm: VirtualMachineEntity,
    hostInfo: HostHardwareInfo,
    isProbingVnc: Boolean,
    lastVncProbe: VncProbeResult?,
    fullScript: String,
    onBack: () -> Unit,
    onOpenConsole: () -> Unit,
    onStopVm: () -> Unit,
    onCloneVm: () -> Unit,
    onDeleteVm: () -> Unit,
    onTakeSnapshot: (String, String) -> Unit,
    onSaveChanges: (VirtualMachineEntity) -> Unit,
    onAttachIso: (Uri) -> Unit,
    onEjectIso: () -> Unit,
    onProbeVnc: (String, Int) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val preset = remember(vm.osPresetKey) { OsPreset.fromKey(vm.osPresetKey) }
    val status = remember(vm.statusKey) { VmStatus.fromKey(vm.statusKey) }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("عام", "العتاد", "الوسائط", "QEMU / VNC")

    // Editable fields
    var editName by remember(vm.id, vm.name) { mutableStateOf(vm.name) }
    var editRam by remember(vm.id, vm.ramMb) { mutableIntStateOf(vm.ramMb) }
    var editCores by remember(vm.id, vm.cpuCores) { mutableIntStateOf(vm.cpuCores) }
    var editDiskSizeGb by remember(vm.id, vm.diskSizeGb) { mutableIntStateOf(vm.diskSizeGb) }
    var editArch by remember(vm.id, vm.archKey) { mutableStateOf(CpuArch.fromKey(vm.archKey)) }
    var editDisplay by remember(vm.id, vm.displayDriverKey) { mutableStateOf(DisplayDriver.fromKey(vm.displayDriverKey)) }
    var editNetwork by remember(vm.id, vm.networkAdapterKey) { mutableStateOf(NetworkAdapter.fromKey(vm.networkAdapterKey)) }
    var editStorage by remember(vm.id, vm.storageControllerKey) { mutableStateOf(StorageController.fromKey(vm.storageControllerKey)) }
    var editPerf by remember(vm.id, vm.performanceProfileKey) { mutableStateOf(PerformanceProfile.fromKey(vm.performanceProfileKey)) }
    var editAudio by remember(vm.id, vm.enableAudio) { mutableStateOf(vm.enableAudio) }
    var editTpm by remember(vm.id, vm.enableTpm) { mutableStateOf(vm.enableTpm) }
    var editUefi by remember(vm.id, vm.enableUefi) { mutableStateOf(vm.enableUefi) }
    var editVncHost by remember(vm.id, vm.vncHost) { mutableStateOf(vm.vncHost) }
    var editVncPort by remember(vm.id, vm.vncPort) { mutableStateOf(vm.vncPort.toString()) }
    var showSnapshotDialog by remember { mutableStateOf(false) }

    val isoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onAttachIso(uri)
    }

    val maxRamMb = hostInfo.totalRamMb.toInt().coerceAtLeast(2048)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("details_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "رجوع",
                    tint = TextPrimary
                )
            }
            WindowsLogoMark(preset = preset, size = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = vm.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1
                )
                LtrText(
                    text = preset.versionTag,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    useMono = true
                )
            }
            StatusPill(status = status)
        }

        // Tabs
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CarbonSurface,
            contentColor = WinSky,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = WinSky
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedTab == index) WinSky else TextSecondary
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("الإجراءات السريعة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onOpenConsole,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (status == VmStatus.RUNNING) "فتح الشاشة" else "تشغيل")
                                    }
                                    if (status != VmStatus.STOPPED) {
                                        OutlinedButton(
                                            onClick = onStopVm,
                                            modifier = Modifier.height(48.dp),
                                            border = BorderStroke(1.dp, PowerRose.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Outlined.Stop, null, tint = PowerRose, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("إيقاف", color = PowerRose)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showSnapshotDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.CameraAlt, null, tint = WinSky, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("لقطة", color = TextPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = onCloneVm,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("نسخ", color = TextPrimary)
                                    }
                                    OutlinedButton(
                                        onClick = onDeleteVm,
                                        modifier = Modifier.height(48.dp),
                                        border = BorderStroke(1.dp, PowerRose.copy(alpha = 0.45f))
                                    ) {
                                        Icon(Icons.Outlined.Delete, null, tint = PowerRose, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = editName,
                                    onValueChange = { editName = it },
                                    label = { Text("اسم الجهاز") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VmSpecChip(icon = Icons.Outlined.Memory, label = "${vm.ramMb} MB", tint = WinSky)
                                    VmSpecChip(icon = Icons.Outlined.Speed, label = "${vm.cpuCores} vCPU", tint = HyperEmerald)
                                    VmSpecChip(icon = Icons.Outlined.SdStorage, label = "${vm.diskSizeGb} GB", tint = Color(0xFFA78BFA))
                                }
                                Text(
                                    text = "تاريخ الإنشاء: ${formatTimestampArabic(vm.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                                LtrText(
                                    text = vm.diskPath,
                                    color = TextMuted,
                                    fontSize = 11.sp,
                                    useMono = true,
                                    maxLines = 2
                                )
                                Button(
                                    onClick = { onSaveChanges(vm.copy(name = editName.ifBlank { vm.name })) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElevatedSlate, contentColor = WinSky)
                                ) {
                                    Icon(Icons.Outlined.Save, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ الاسم")
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("الذاكرة المخصصة", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    LtrText("$editRam MB", color = WinSky, fontWeight = FontWeight.Bold, useMono = true)
                                }
                                Slider(
                                    value = editRam.toFloat().coerceIn(512f, maxRamMb.toFloat()),
                                    onValueChange = { raw ->
                                        editRam = (((raw + 128f) / 256f).toInt() * 256).coerceIn(512, maxRamMb)
                                    },
                                    valueRange = 512f..maxRamMb.toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = WinSky, activeTrackColor = WinSky)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "إجمالي الهاتف: ${hostInfo.totalRamMb} MB • متاح: ${hostInfo.availableRamMb} MB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (editRam > (hostInfo.totalRamMb * 0.75f)) StandbyAmber else TextMuted,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { editRam = ((maxRamMb / 256) * 256).coerceAtLeast(512) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("أقصى ذاكرة", color = WinSky, fontSize = 11.5.sp)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("أنوية المعالج", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    LtrText("$editCores / ${hostInfo.cpuCores}", color = HyperEmerald, fontWeight = FontWeight.Bold, useMono = true)
                                }
                                if (hostInfo.cpuCores > 1) {
                                    Slider(
                                        value = editCores.toFloat().coerceIn(1f, hostInfo.cpuCores.toFloat()),
                                        onValueChange = { editCores = it.toInt().coerceIn(1, hostInfo.cpuCores) },
                                        valueRange = 1f..hostInfo.cpuCores.toFloat(),
                                        steps = (hostInfo.cpuCores - 2).coerceAtLeast(0),
                                        colors = SliderDefaults.colors(thumbColor = HyperEmerald, activeTrackColor = HyperEmerald)
                                    )
                                }

                                val maxDiskGb = maxOf(hostInfo.totalStorageGb.toInt(), hostInfo.availableStorageGb.toInt(), vm.diskSizeGb)
                                val minDiskGb = vm.diskSizeGb.coerceAtLeast(12)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("مساحة القرص الافتراضي", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    LtrText("$editDiskSizeGb GB", color = Color(0xFFA78BFA), fontWeight = FontWeight.Bold, useMono = true)
                                }
                                if (maxDiskGb > minDiskGb) {
                                    Slider(
                                        value = editDiskSizeGb.toFloat().coerceIn(minDiskGb.toFloat(), maxDiskGb.toFloat()),
                                        onValueChange = { editDiskSizeGb = it.toInt().coerceIn(minDiskGb, maxDiskGb) },
                                        valueRange = minDiskGb.toFloat()..maxDiskGb.toFloat(),
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFFA78BFA), activeTrackColor = Color(0xFFA78BFA))
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "ديناميكي (يتوسع فقط ولا يملأ الهاتف فوراً) • متاح: ${hostInfo.availableStorageGb.toInt()} GB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { editDiskSizeGb = maxDiskGb },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("كامل المساحة", color = Color(0xFFA78BFA), fontSize = 11.5.sp)
                                    }
                                }

                                Text("المعمارية", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CpuArch.entries.forEach { arch ->
                                        FilterChip(
                                            selected = editArch == arch,
                                            onClick = { editArch = arch },
                                            label = { Text(arch.name) }
                                        )
                                    }
                                }

                                Text("بطاقة الرسوميات", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DisplayDriver.entries.forEach { d ->
                                        FilterChip(
                                            selected = editDisplay == d,
                                            onClick = { editDisplay = d },
                                            label = { Text(d.label) }
                                        )
                                    }
                                }

                                Text("بطاقة الشبكة", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NetworkAdapter.entries.forEach { n ->
                                        FilterChip(
                                            selected = editNetwork == n,
                                            onClick = { editNetwork = n },
                                            label = { Text(n.label) }
                                        )
                                    }
                                }

                                Text("متحكّم القرص", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StorageController.entries.forEach { s ->
                                        FilterChip(
                                            selected = editStorage == s,
                                            onClick = { editStorage = s },
                                            label = { Text(s.label) }
                                        )
                                    }
                                }

                                Text("وضع الأداء", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PerformanceProfile.entries.forEach { p ->
                                        FilterChip(
                                            selected = editPerf == p,
                                            onClick = { editPerf = p },
                                            label = { Text(p.labelAr) }
                                        )
                                    }
                                }

                                SettingSwitchRow("UEFI Firmware", editUefi) { editUefi = it }
                                SettingSwitchRow("TPM 2.0", editTpm) { editTpm = it }
                                SettingSwitchRow("الصوت الافتراضي", editAudio) { editAudio = it }

                                Button(
                                    onClick = {
                                        onSaveChanges(
                                            vm.copy(
                                                ramMb = editRam,
                                                cpuCores = editCores,
                                                diskSizeGb = editDiskSizeGb.coerceAtLeast(vm.diskSizeGb),
                                                archKey = editArch.name,
                                                displayDriverKey = editDisplay.name,
                                                networkAdapterKey = editNetwork.name,
                                                storageControllerKey = editStorage.name,
                                                performanceProfileKey = editPerf.name,
                                                enableUefi = editUefi,
                                                enableTpm = editTpm,
                                                enableAudio = editAudio
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                                ) {
                                    Icon(Icons.Outlined.Save, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ إعدادات العتاد")
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Album, null, tint = WinSky)
                                    Text("محرك الأقراص الضوئية (ISO)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                }
                                if (!vm.isoName.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CarbonSurface,
                                        border = BorderStroke(1.dp, HyperEmerald.copy(alpha = 0.45f))
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(vm.isoName, style = MaterialTheme.typography.titleSmall, color = HyperEmerald)
                                            LtrText(
                                                text = "الحجم: ${formatBytesHuman(vm.isoSizeBytes)}",
                                                color = TextSecondary,
                                                fontSize = 11.5.sp,
                                                useMono = true
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        "لم يتم إرفاق ملف ISO بعد. يمكنك اختيار أي صورة تثبيت ويندوز من جهازك بدون صلاحيات تخزين شاملة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { isoLauncher.launch(arrayOf("*/*")) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                                    ) {
                                        Icon(Icons.Outlined.Album, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (vm.isoName.isNullOrBlank()) "إرفاق ISO" else "استبدال")
                                    }
                                    if (!vm.isoName.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = onEjectIso,
                                            modifier = Modifier.height(48.dp),
                                            border = BorderStroke(1.dp, PowerRose.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Outlined.Eject, null, tint = PowerRose, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("إخراج", color = PowerRose)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SlateCard,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Lan, null, tint = WinSky)
                                    Text("فحص اتصال خادم QEMU / VNC", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                }
                                Text(
                                    "إذا كنت تشغّل QEMU داخل Termux أو على حاسوب بالشبكة المحلية، يمكنك التحقق فعلياً من جاهزية منفذ VNC.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editVncHost,
                                        onValueChange = { editVncHost = it },
                                        label = { Text("العنوان") },
                                        singleLine = true,
                                        modifier = Modifier.weight(2f)
                                    )
                                    OutlinedTextField(
                                        value = editVncPort,
                                        onValueChange = { editVncPort = it.filter(Char::isDigit).take(5) },
                                        label = { Text("المنفذ") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Button(
                                    onClick = {
                                        val parsedPort = editVncPort.toIntOrNull() ?: 5900
                                        onSaveChanges(vm.copy(vncHost = editVncHost.trim(), vncPort = parsedPort))
                                        onProbeVnc(editVncHost, parsedPort)
                                    },
                                    enabled = !isProbingVnc,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("probe_vnc_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                                ) {
                                    if (isProbingVnc) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = OnSkyDark
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("جارٍ الفحص...")
                                    } else {
                                        Text("فحص وحفظ اتصال VNC")
                                    }
                                }

                                lastVncProbe?.let { result ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (result.reachable) HyperEmerald.copy(alpha = 0.14f) else StandbyAmber.copy(alpha = 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (result.reachable) HyperEmerald.copy(alpha = 0.45f) else StandbyAmber.copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (result.reachable) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (result.reachable) HyperEmerald else StandbyAmber
                                            )
                                            Text(
                                                text = result.messageAr,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        val diskCmd = remember(vm) { QemuCommandBuilder.buildCreateDiskCommand(vm) }
                        QemuCodeCard(
                            title = "1) إنشاء ملف القرص الافتراضي",
                            code = diskCmd,
                            onCopy = {
                                clipboard.setText(AnnotatedString(diskCmd))
                                onShowMessage("تم نسخ أمر إنشاء القرص")
                            },
                            onShare = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, diskCmd)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة"))
                            }
                        )
                    }

                    item {
                        QemuCodeCard(
                            title = "2) سكربت التشغيل الكامل (Termux / QEMU)",
                            code = fullScript,
                            onCopy = {
                                clipboard.setText(AnnotatedString(fullScript))
                                onShowMessage("تم نسخ سكربت التشغيل الكامل")
                            },
                            onShare = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, fullScript)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة سكربت QEMU"))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSnapshotDialog) {
        TakeSnapshotDialog(
            vmName = vm.name,
            onDismiss = { showSnapshotDialog = false },
            onConfirm = { title, desc ->
                onTakeSnapshot(title, desc)
                showSnapshotDialog = false
            }
        )
    }
}
