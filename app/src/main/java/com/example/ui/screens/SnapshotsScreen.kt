package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VirtualMachineEntity
import com.example.data.local.VmSnapshotEntity
import com.example.data.model.VmStatus
import com.example.ui.components.LtrText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VmSpecChip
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky

@Composable
fun SnapshotsScreen(
    snapshots: List<VmSnapshotEntity>,
    vms: List<VirtualMachineEntity>,
    configDirBytes: Long,
    onRestoreSnapshot: (VmSnapshotEntity) -> Unit,
    onDeleteSnapshot: (VmSnapshotEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val allocatedVirtualDiskGb = remember(vms) { vms.sumOf { it.diskSizeGb } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "اللقطات ونقاط الاستعادة",
                subtitle = "احفظ واستعد إعدادات وحالة أي جهاز افتراضي فوراً"
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SnapshotStatBox(
                        label = "إجمالي اللقطات",
                        value = "${snapshots.size}",
                        accent = WinSky,
                        modifier = Modifier.weight(1f)
                    )
                    SnapshotStatBox(
                        label = "سعة الأقراص المخططة",
                        value = "$allocatedVirtualDiskGb GB",
                        accent = Color(0xFFA78BFA),
                        modifier = Modifier.weight(1f)
                    )
                    SnapshotStatBox(
                        label = "حجم ملفات الإعداد",
                        value = formatBytesHuman(configDirBytes),
                        accent = HyperEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (snapshots.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = SlateCard,
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(WinSky.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = WinSky,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "لا توجد لقطات محفوظة حالياً",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "افتح شاشة الأجهزة واضغط زر الكاميرا بجانب أي جهاز لحفظ نقطة استعادة.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(snapshots, key = { it.id }) { snapshot ->
                SnapshotTimelineCard(
                    snapshot = snapshot,
                    onRestore = { onRestoreSnapshot(snapshot) },
                    onDelete = { onDeleteSnapshot(snapshot) }
                )
            }
        }
    }
}

@Composable
private fun SnapshotStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CarbonSurface)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LtrText(
            text = value,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            useMono = true
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SnapshotTimelineCard(
    snapshot: VmSnapshotEntity,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val status = remember(snapshot.statusAtCapture) { VmStatus.fromKey(snapshot.statusAtCapture) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("snapshot_card_${snapshot.id}"),
        shape = RoundedCornerShape(18.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = snapshot.vmName,
                        style = MaterialTheme.typography.labelMedium,
                        color = WinSky
                    )
                }
                StatusPill(status = status)
            }

            if (snapshot.description.isNotBlank()) {
                Text(
                    text = snapshot.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VmSpecChip(icon = Icons.Outlined.Memory, label = "${snapshot.ramMb} MB", tint = WinSky)
                VmSpecChip(icon = Icons.Outlined.Speed, label = "${snapshot.cpuCores} vCPU", tint = HyperEmerald)
                VmSpecChip(icon = Icons.Outlined.SdStorage, label = "${snapshot.diskSizeGb} GB", tint = Color(0xFFA78BFA))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LtrText(
                    text = formatTimestampArabic(snapshot.createdAt),
                    color = TextMuted,
                    fontSize = 11.sp,
                    useMono = true
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElevatedSlate)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "حذف اللقطة",
                            tint = PowerRose,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Button(
                        onClick = onRestore,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Restore, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استعادة", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
