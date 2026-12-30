package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VirtualMachineEntity
import com.example.data.model.CpuArch
import com.example.data.model.DiskFormat
import com.example.data.model.DisplayDriver
import com.example.data.model.HostHardwareInfo
import com.example.data.model.NetworkAdapter
import com.example.data.model.OsPreset
import com.example.data.model.PerformanceProfile
import com.example.data.model.StorageController
import com.example.data.model.VmStatus
import com.example.data.system.QemuCommandBuilder
import com.example.ui.components.LtrText
import com.example.ui.components.QemuCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.WindowsLogoMark
import com.example.ui.components.formatBytesHuman
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnSkyDark
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StandbyAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky
import com.example.ui.viewmodel.VmWizardDraft

@Composable
fun CreateVmScreen(
    draft: VmWizardDraft,
    hostInfo: HostHardwareInfo,
    onSelectPreset: (OsPreset) -> Unit,
    onUpdateDraft: ((VmWizardDraft) -> VmWizardDraft) -> Unit,
    onIsoPicked: (Uri) -> Unit,
    onCreateVm: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val isoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onIsoPicked(uri)
        }
    }

    val maxRamMb = hostInfo.totalRamMb.toInt().coerceAtLeast(2048)
    val safeRamThreshold = (hostInfo.totalRamMb * 0.75f).toInt()
    val maxDiskGb = maxOf(hostInfo.totalStorageGb.toInt(), hostInfo.availableStorageGb.toInt(), 64)

    val previewEntity = remember(draft) {
        VirtualMachineEntity(
            name = draft.name.ifBlank { draft.osPreset.displayName },
            osPresetKey = draft.osPreset.name,
            archKey = draft.arch.name,
            ramMb = draft.ramMb,
            cpuCores = draft.cpuCores,
            diskSizeGb = draft.diskSizeGb,
            diskFormatKey = draft.diskFormat.name,
            displayDriverKey = draft.displayDriver.name,
            networkAdapterKey = draft.networkAdapter.name,
            storageControllerKey = draft.storageController.name,
            performanceProfileKey = draft.performanceProfile.name,
            enableAudio = draft.enableAudio,
            enableTpm = draft.enableTpm,
            enableKvm = draft.enableKvm,
            enableUefi = draft.enableUefi,
            isoUri = draft.isoInfo?.uriString,
            isoName = draft.isoInfo?.displayName,
            isoSizeBytes = draft.isoInfo?.sizeBytes ?: 0L,
            vncPort = draft.vncPort,
            diskPath = "/vms/${draft.osPreset.shortName.lowercase().replace(" ", "_")}.${draft.diskFormat.extension}",
            statusKey = VmStatus.STOPPED.name
        )
    }
    val previewQemuCommand = remember(previewEntity) { QemuCommandBuilder.buildCommand(previewEntity) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "إنشاء جهاز افتراضي",
                subtitle = "اضبط مواصفات ويندوز بما يتناسب مع موارد جهازك الحقيقية"
            )
        }

        // 1. OS Preset Selector
        item {
            Text(
                text = "اختر إصدار النظام",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OsPreset.entries.forEach { preset ->
                    val isSelected = draft.osPreset == preset
                    val accent = Color(preset.accentHex)
                    Surface(
                        onClick = { onSelectPreset(preset) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) accent.copy(alpha = 0.14f) else SlateCard,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else HairlineBorder
                        ),
                        modifier = Modifier
                            .width(146.dp)
                            .testTag("preset_${preset.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WindowsLogoMark(preset = preset, size = 36.dp)
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "محدد",
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = preset.shortName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1
                            )
                            LtrText(
                                text = preset.versionTag,
                                color = accent,
                                fontSize = 10.5.sp,
                                useMono = true
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = draft.osPreset.descriptionAr,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        // 2. Name & Architecture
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
                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { value -> onUpdateDraft { it.copy(name = value) } },
                        label = { Text("اسم الجهاز الافتراضي") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vm_name_input")
                    )

                    Text(
                        text = "معمارية المعالج (CPU Architecture)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CpuArch.entries.forEach { arch ->
                            val selected = draft.arch == arch
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateDraft { it.copy(arch = arch) } },
                                label = {
                                    LtrText(
                                        text = arch.label,
                                        color = if (selected) WinSky else TextSecondary,
                                        fontSize = 11.5.sp,
                                        useMono = true
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WinSky.copy(alpha = 0.16f)
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = HairlineBorder,
                                    selectedBorderColor = WinSky.copy(alpha = 0.6f)
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = { value -> onUpdateDraft { it.copy(notes = value) } },
                        label = { Text("ملاحظات (اختياري)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3. Real SAF ISO Picker
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(
                    1.dp,
                    if (draft.isoInfo != null) HyperEmerald.copy(alpha = 0.5f) else HairlineBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Album,
                            contentDescription = null,
                            tint = WinSky
                        )
                        Text(
                            text = "قرص الإقلاع (ISO / IMG)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    if (draft.isoInfo != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CarbonSurface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = draft.isoInfo.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = HyperEmerald,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                LtrText(
                                    text = formatBytesHuman(draft.isoInfo.sizeBytes),
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    useMono = true
                                )
                            }
                            IconButton(
                                onClick = { onUpdateDraft { it.copy(isoInfo = null) } }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "إزالة الملف",
                                    tint = TextSecondary
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "اختر ملف تثبيت ويندوز (.iso أو .img) من ذاكرة جهازك عبر منتقي الملفات الآمن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { isoPickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_iso_button"),
                        border = BorderStroke(1.dp, WinSky.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Outlined.Album, null, tint = WinSky, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (draft.isoInfo == null) "اختيار ملف ISO من الجهاز" else "استبدال ملف ISO",
                            color = WinSky
                        )
                    }
                }
            }
        }

        // 4. Hardware Resources (Clamped to REAL host hardware!)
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
                    // RAM Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Memory, null, tint = WinSky, modifier = Modifier.size(18.dp))
                                Text("الذاكرة العشوائية (RAM)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            }
                            LtrText(
                                text = "${draft.ramMb} MB",
                                color = if (draft.ramMb > safeRamThreshold) StandbyAmber else WinSky,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                useMono = true
                            )
                        }
                        Slider(
                            value = draft.ramMb.toFloat().coerceIn(512f, maxRamMb.toFloat()),
                            onValueChange = { raw ->
                                val rounded = (((raw + 128f) / 256f).toInt() * 256).coerceIn(512, maxRamMb)
                                onUpdateDraft { it.copy(ramMb = rounded) }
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
                                text = "الإجمالي: ${hostInfo.totalRamMb} MB • المتاح الآن: ${hostInfo.availableRamMb} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (draft.ramMb > safeRamThreshold) StandbyAmber else TextMuted,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val fullRam = ((maxRamMb / 256) * 256).coerceAtLeast(512)
                                    onUpdateDraft { it.copy(ramMb = fullRam) }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("أقصى ذاكرة", color = WinSky, fontSize = 11.5.sp)
                            }
                        }
                    }

                    // CPU Cores Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Speed, null, tint = HyperEmerald, modifier = Modifier.size(18.dp))
                                Text("أنوية المعالج (vCPU)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            }
                            LtrText(
                                text = "${draft.cpuCores} / ${hostInfo.cpuCores}",
                                color = HyperEmerald,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                useMono = true
                            )
                        }
                        if (hostInfo.cpuCores > 1) {
                            Slider(
                                value = draft.cpuCores.toFloat().coerceIn(1f, hostInfo.cpuCores.toFloat()),
                                onValueChange = { raw ->
                                    onUpdateDraft { it.copy(cpuCores = raw.toInt().coerceIn(1, hostInfo.cpuCores)) }
                                },
                                valueRange = 1f..hostInfo.cpuCores.toFloat(),
                                steps = (hostInfo.cpuCores - 2).coerceAtLeast(0),
                                colors = SliderDefaults.colors(thumbColor = HyperEmerald, activeTrackColor = HyperEmerald)
                            )
                        }
                    }

                    // Disk Size & Format
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.SdStorage, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(18.dp))
                                Text("القرص الافتراضي", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            }
                            LtrText(
                                text = "${draft.diskSizeGb} GB",
                                color = Color(0xFFA78BFA),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                useMono = true
                            )
                        }
                        Slider(
                            value = draft.diskSizeGb.toFloat().coerceIn(12f, maxDiskGb.toFloat()),
                            onValueChange = { raw ->
                                onUpdateDraft { it.copy(diskSizeGb = raw.toInt().coerceIn(12, maxDiskGb)) }
                            },
                            valueRange = 12f..maxDiskGb.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFA78BFA),
                                activeTrackColor = Color(0xFFA78BFA)
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "متاح فعلياً: ${hostInfo.availableStorageGb.toInt()} GB • قرص ديناميكي (لا يمتلئ فوراً)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val fullSize = hostInfo.availableStorageGb.toInt().coerceAtLeast(maxDiskGb)
                                    onUpdateDraft { it.copy(diskSizeGb = fullSize) }
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("كامل المساحة", color = Color(0xFFA78BFA), fontSize = 11.5.sp)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiskFormat.entries.forEach { fmt ->
                                val selected = draft.diskFormat == fmt
                                FilterChip(
                                    selected = selected,
                                    onClick = { onUpdateDraft { it.copy(diskFormat = fmt) } },
                                    label = { Text(fmt.name, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFA78BFA).copy(alpha = 0.2f),
                                        selectedLabelColor = Color(0xFFA78BFA)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Display, Network & Firmware toggles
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Tune, null, tint = WinSky, modifier = Modifier.size(18.dp))
                        Text("العتاد المتقدم والإقلاع", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    Text("بطاقة العرض", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DisplayDriver.entries.forEach { driver ->
                            FilterChip(
                                selected = draft.displayDriver == driver,
                                onClick = { onUpdateDraft { it.copy(displayDriver = driver) } },
                                label = { Text(driver.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text("محوّل الشبكة", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NetworkAdapter.entries.forEach { net ->
                            FilterChip(
                                selected = draft.networkAdapter == net,
                                onClick = { onUpdateDraft { it.copy(networkAdapter = net) } },
                                label = { Text(net.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text("متحكّم القرص (لتوافق النسخ الرسمية والمعدلة بدون تعريفات)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StorageController.entries.forEach { ctrl ->
                            FilterChip(
                                selected = draft.storageController == ctrl,
                                onClick = { onUpdateDraft { it.copy(storageController = ctrl) } },
                                label = { Text(ctrl.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    Text("وضع الأداء (للبرامج والألعاب 64-bit)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PerformanceProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = draft.performanceProfile == profile,
                                onClick = { onUpdateDraft { it.copy(performanceProfile = profile) } },
                                label = { Text(profile.labelAr, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "إقلاع UEFI (موصى به لـ Win 10/11)",
                        checked = draft.enableUefi,
                        onCheckedChange = { v -> onUpdateDraft { it.copy(enableUefi = v) } }
                    )
                    SettingSwitchRow(
                        title = "وحدة TPM 2.0 (مطلوب لـ Windows 11)",
                        checked = draft.enableTpm,
                        onCheckedChange = { v -> onUpdateDraft { it.copy(enableTpm = v) } }
                    )
                    SettingSwitchRow(
                        title = "تمكين الصوت الافتراضي (Intel HDA)",
                        checked = draft.enableAudio,
                        onCheckedChange = { v -> onUpdateDraft { it.copy(enableAudio = v) } }
                    )
                    SettingSwitchRow(
                        title = if (hostInfo.kvmAccessible) "تسريع KVM المادي" else "تسريع KVM (غير متاح على هذا الجهاز)",
                        checked = draft.enableKvm && hostInfo.kvmAccessible,
                        enabled = hostInfo.kvmAccessible,
                        onCheckedChange = { v -> onUpdateDraft { it.copy(enableKvm = v) } }
                    )
                }
            }
        }

        // 6. Live Generated QEMU Preview
        item {
            QemuCodeCard(
                title = "معاينة أمر QEMU المولّد",
                code = previewQemuCommand,
                onCopy = {
                    clipboard.setText(AnnotatedString(previewQemuCommand))
                    onShowMessage("تم نسخ أمر QEMU إلى الحافظة")
                },
                onShare = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, previewQemuCommand)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "مشاركة أمر QEMU"))
                }
            )
        }

        // 7. Submit Button
        item {
            Button(
                onClick = onCreateVm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_create_vm_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark)
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "إنشاء الجهاز الافتراضي",
                    style = MaterialTheme.typography.titleMedium,
                    color = OnSkyDark
                )
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) TextPrimary else TextMuted,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnSkyDark,
                checkedTrackColor = WinSky
            )
        )
    }
}
