package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.VirtualMachineEntity
import com.example.data.model.CpuArch
import com.example.data.model.HostHardwareInfo
import com.example.data.model.OsPreset
import com.example.data.model.VmStatus
import com.example.ui.components.BootSpeedCard
import com.example.ui.components.LtrText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VmSpecChip
import com.example.ui.components.WindowsLogoMark
import com.example.ui.components.formatBytesHuman
import com.example.ui.components.formatUptime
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
fun MachinesScreen(
    vms: List<VirtualMachineEntity>,
    hostInfo: HostHardwareInfo,
    isInspectingIso: Boolean,
    onRefreshHost: () -> Unit,
    onQuickBootIso: (Uri) -> Unit,
    onNavigateCreate: () -> Unit,
    onOpenConsole: (VirtualMachineEntity) -> Unit,
    onOpenDetails: (Long) -> Unit,
    onPauseVm: (VirtualMachineEntity) -> Unit,
    onResumeVm: (VirtualMachineEntity) -> Unit,
    onStopVm: (VirtualMachineEntity) -> Unit,
    onCloneVm: (VirtualMachineEntity) -> Unit,
    onDeleteVm: (VirtualMachineEntity) -> Unit,
    onTakeSnapshot: (VirtualMachineEntity, String, String) -> Unit,
    turboTcgEnabled: Boolean = true,
    onTurboTcgChanged: (Boolean) -> Unit = {},
    onTuneSpecsClick: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf<VmStatus?>(null) }
    var snapshotTarget by remember { mutableStateOf<VirtualMachineEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<VirtualMachineEntity?>(null) }

    val quickIsoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onQuickBootIso(uri)
    }

    val filteredVms = remember(vms, activeFilter) {
        if (activeFilter == null) vms
        else vms.filter { VmStatus.fromKey(it.statusKey) == activeFilter }
    }

    val runningCount = remember(vms) { vms.count { it.statusKey == VmStatus.RUNNING.name } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "WinBox VM",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "مدير أجهزة ويندوز الافتراضية على أندرويد",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onRefreshHost,
                        modifier = Modifier.testTag("refresh_host_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "تحديث قراءات العتاد",
                            tint = WinSky
                        )
                    }
                    Surface(
                        onClick = onNavigateCreate,
                        shape = RoundedCornerShape(14.dp),
                        color = WinSky,
                        modifier = Modifier.testTag("top_create_vm_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "إنشاء جهاز جديد",
                                tint = OnSkyDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "جديد",
                                style = MaterialTheme.typography.labelLarge,
                                color = OnSkyDark
                            )
                        }
                    }
                }
            }
        }

        item {
            BootSpeedCard(
                turboTcgEnabled = turboTcgEnabled,
                hasVm = vms.isNotEmpty(),
                onTurboTcgChanged = onTurboTcgChanged,
                onTuneSpecsClick = onTuneSpecsClick,
                onOpenVmClick = {
                    val firstVm = vms.firstOrNull()
                    if (firstVm != null) onOpenConsole(firstVm) else onNavigateCreate()
                },
                onShowMessage = onShowMessage
            )
        }

        item {
            HypervisorHeroBanner(
                hostInfo = hostInfo,
                totalVms = vms.size,
                runningVms = runningCount,
                onCreateClick = onNavigateCreate
            )
        }

        item {
            Surface(
                onClick = { quickIsoLauncher.launch(arrayOf("*/*")) },
                enabled = !isInspectingIso,
                shape = RoundedCornerShape(18.dp),
                color = WinSky.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, WinSky.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_boot_iso_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(WinSky),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isInspectingIso) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = OnSkyDark
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Album,
                                contentDescription = null,
                                tint = OnSkyDark,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isInspectingIso) "جارٍ فحص ترويسة ISO..." else "اختيار ملف Windows ISO للإقلاع",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "يفحص ملف ISO 9660/UDF فعلياً ويجهّز محرك QEMU وعرض VNC الحي مباشرة",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "الأجهزة الافتراضية",
                    subtitle = "${vms.size} جهاز محفوظ • $runningCount قيد التشغيل الآن"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeFilter == null,
                        onClick = { activeFilter = null },
                        label = { Text("الكل (${vms.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WinSky.copy(alpha = 0.2f),
                            selectedLabelColor = WinSky
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = activeFilter == null,
                            borderColor = HairlineBorder,
                            selectedBorderColor = WinSky.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("filter_all")
                    )
                    VmStatus.entries.forEach { status ->
                        val count = vms.count { it.statusKey == status.name }
                        FilterChip(
                            selected = activeFilter == status,
                            onClick = { activeFilter = if (activeFilter == status) null else status },
                            label = { Text("${status.labelAr} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WinSky.copy(alpha = 0.2f),
                                selectedLabelColor = WinSky
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = activeFilter == status,
                                borderColor = HairlineBorder,
                                selectedBorderColor = WinSky.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("filter_${status.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filteredVms.isEmpty()) {
            item {
                EmptyVmCard(
                    hasAnyVms = vms.isNotEmpty(),
                    onCreateClick = onNavigateCreate,
                    onResetFilter = { activeFilter = null }
                )
            }
        } else {
            items(filteredVms, key = { it.id }) { vm ->
                VirtualMachineCard(
                    vm = vm,
                    onOpenConsole = { onOpenConsole(vm) },
                    onOpenDetails = { onOpenDetails(vm.id) },
                    onPause = { onPauseVm(vm) },
                    onResume = { onResumeVm(vm) },
                    onStop = { onStopVm(vm) },
                    onClone = { onCloneVm(vm) },
                    onSnapshot = { snapshotTarget = vm },
                    onDelete = { deleteTarget = vm }
                )
            }
        }
    }

    snapshotTarget?.let { vm ->
        TakeSnapshotDialog(
            vmName = vm.name,
            onDismiss = { snapshotTarget = null },
            onConfirm = { title, desc ->
                onTakeSnapshot(vm, title, desc)
                snapshotTarget = null
            }
        )
    }

    deleteTarget?.let { vm ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SlateCard,
            title = { Text("حذف الجهاز الافتراضي؟", color = TextPrimary) },
            text = {
                Text(
                    "سيتم حذف ملف تعريف \"${vm.name}\" وكافة اللقطات المرتبطة به من قاعدة البيانات المحلية.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVm(vm)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PowerRose)
                ) {
                    Text("حذف نهائي", color = TextPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("إلغاء", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun HypervisorHeroBanner(
    hostInfo: HostHardwareInfo,
    totalVms: Int,
    runningVms: Int,
    onCreateClick: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_hypervisor_1798458341138)
    } else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(192.dp),
        shape = RoundedCornerShape(22.dp),
        color = CarbonSurface,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = R.drawable.img_hero_hypervisor_1798458341138,
                contentDescription = "صورة توضيحية لطبقات الأجهزة الافتراضية",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.25f),
                                ObsidianBg.copy(alpha = 0.72f),
                                ObsidianBg.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianBg.copy(alpha = 0.7f))
                            .border(
                                1.dp,
                                if (hostInfo.kvmAccessible) HyperEmerald.copy(alpha = 0.5f) else StandbyAmber.copy(alpha = 0.45f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (hostInfo.kvmAccessible) HyperEmerald else StandbyAmber)
                        )
                        Text(
                            text = if (hostInfo.kvmAccessible) "KVM متاح للتسريع" else "وضع TCG / تحكم ومعاينة",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }

                    LtrText(
                        text = hostInfo.primaryAbi,
                        color = WinSky,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        useMono = true,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObsidianBg.copy(alpha = 0.72f))
                            .border(1.dp, WinSky.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "عتاد الجهاز المضيف الفعلي",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeroMetricTile(
                            label = "الذاكرة المتاحة",
                            value = "${hostInfo.availableRamMb} MB",
                            accent = WinSky,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "أنوية المعالج",
                            value = "${hostInfo.cpuCores} Cores",
                            accent = HyperEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        HeroMetricTile(
                            label = "الأجهزة",
                            value = "$runningVms / $totalVms",
                            accent = Color(0xFFA78BFA),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg.copy(alpha = 0.76f))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        LtrText(
            text = value,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            useMono = true
        )
    }
}

@Composable
private fun VirtualMachineCard(
    vm: VirtualMachineEntity,
    onOpenConsole: () -> Unit,
    onOpenDetails: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onClone: () -> Unit,
    onSnapshot: () -> Unit,
    onDelete: () -> Unit
) {
    val preset = remember(vm.osPresetKey) { OsPreset.fromKey(vm.osPresetKey) }
    val status = remember(vm.statusKey) { VmStatus.fromKey(vm.statusKey) }
    val arch = remember(vm.archKey) { CpuArch.fromKey(vm.archKey) }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onOpenDetails,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vm_card_${vm.id}"),
        shape = RoundedCornerShape(20.dp),
        color = SlateCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (status == VmStatus.RUNNING) HyperEmerald.copy(alpha = 0.55f) else HairlineBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WindowsLogoMark(preset = preset, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = vm.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LtrText(
                        text = "${preset.versionTag} • VNC :${vm.vncPort}",
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        useMono = true
                    )
                }
                StatusPill(status = status)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VmSpecChip(icon = Icons.Outlined.Memory, label = "${vm.ramMb} MB", tint = WinSky)
                VmSpecChip(icon = Icons.Outlined.Speed, label = "${vm.cpuCores} vCPU", tint = HyperEmerald)
                VmSpecChip(icon = Icons.Outlined.SdStorage, label = "${vm.diskSizeGb} GB", tint = Color(0xFFA78BFA))
                VmSpecChip(icon = Icons.Outlined.Terminal, label = arch.name, tint = StandbyAmber)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CarbonSurface)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Album,
                    contentDescription = null,
                    tint = if (!vm.isoName.isNullOrBlank()) WinSky else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (!vm.isoName.isNullOrBlank()) {
                        "${vm.isoName} (${formatBytesHuman(vm.isoSizeBytes)})"
                    } else {
                        "لا يوجد ملف ISO مرتبط — اضغط الإعدادات لإرفاق صورة"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!vm.isoName.isNullOrBlank()) TextPrimary else TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (vm.totalUptimeSeconds > 0L) {
                    LtrText(
                        text = formatUptime(vm.totalUptimeSeconds),
                        color = HyperEmerald,
                        fontSize = 11.sp,
                        useMono = true
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (status == VmStatus.PAUSED) onResume() else onOpenConsole()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("launch_vm_${vm.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (status == VmStatus.RUNNING) HyperEmerald else WinSky,
                        contentColor = OnSkyDark
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (status) {
                            VmStatus.RUNNING -> "فتح الشاشة"
                            VmStatus.PAUSED -> "استئناف"
                            VmStatus.STOPPED -> "تشغيل الجهاز"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                IconButton(
                    onClick = onOpenDetails,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedSlate)
                        .testTag("settings_vm_${vm.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "إعدادات الجهاز",
                        tint = TextPrimary
                    )
                }

                IconButton(
                    onClick = onSnapshot,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedSlate)
                        .testTag("snapshot_vm_${vm.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = "أخذ لقطة",
                        tint = WinSky
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ElevatedSlate)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "المزيد",
                            tint = TextSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = ElevatedSlate
                    ) {
                        if (status == VmStatus.RUNNING) {
                            DropdownMenuItem(
                                text = { Text("إيقاف مؤقت", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Pause, null, tint = StandbyAmber) },
                                onClick = {
                                    menuExpanded = false
                                    onPause()
                                }
                            )
                        }
                        if (status != VmStatus.STOPPED) {
                            DropdownMenuItem(
                                text = { Text("إيقاف التشغيل", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Stop, null, tint = PowerRose) },
                                onClick = {
                                    menuExpanded = false
                                    onStop()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("نسخ الجهاز (Clone)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = WinSky) },
                            onClick = {
                                menuExpanded = false
                                onClone()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("حذف الجهاز", color = PowerRose) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = PowerRose) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyVmCard(
    hasAnyVms: Boolean,
    onCreateClick: () -> Unit,
    onResetFilter: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(WinSky.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Computer,
                    contentDescription = null,
                    tint = WinSky,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = if (hasAnyVms) "لا توجد أجهزة مطابقة للفلتر" else "لا توجد أجهزة افتراضية بعد",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = if (hasAnyVms) {
                    "جرّب عرض جميع الأجهزة أو قم بتشغيل أحد الأنظمة المحفوظة."
                } else {
                    "أنشئ أول جهاز ويندوز افتراضي وحدد الذاكرة والأنوية واربط ملف ISO الخاص بك."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            AnimatedVisibility(visible = true) {
                if (hasAnyVms) {
                    OutlinedButton(onClick = onResetFilter) {
                        Text("عرض كل الأجهزة", color = WinSky)
                    }
                } else {
                    Button(
                        onClick = onCreateClick,
                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إنشاء جهاز افتراضي")
                    }
                }
            }
        }
    }
}

@Composable
fun TakeSnapshotDialog(
    vmName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("نقطة حفظ ${System.currentTimeMillis() % 1000}") }
    var description by remember { mutableStateOf("حفظ سريع لإعدادات الجهاز الحالية") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Text("حفظ لقطة جديدة", color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "الجهاز: $vmName",
                    style = MaterialTheme.typography.bodySmall,
                    color = WinSky
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم اللقطة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, description) },
                colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
            ) {
                Text("حفظ اللقطة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        }
    )
}
