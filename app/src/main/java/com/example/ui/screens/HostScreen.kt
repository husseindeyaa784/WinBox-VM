package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.VmLogEntity
import com.example.data.model.HostHardwareInfo
import com.example.ui.components.LtrText
import com.example.ui.components.MetricProgressGauge
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatBytesHuman
import com.example.ui.components.formatTimestampArabic
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PowerRose
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StandbyAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky
import java.util.Locale

@Composable
fun HostScreen(
    hostInfo: HostHardwareInfo,
    configDirBytes: Long,
    logs: List<VmLogEntity>,
    onRefresh: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "مراقب النظام المضيف",
                subtitle = "قراءات مباشرة وحقيقية من عتاد جهاز أندرويد",
                trailing = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("host_refresh_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "تحديث", tint = WinSky)
                    }
                }
            )
        }

        // Device Identity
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.PhoneAndroid, null, tint = WinSky)
                        Text("هوية الجهاز والمعمارية", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    HostSpecLine("الطراز", "${hostInfo.manufacturer} ${hostInfo.deviceModel}")
                    HostSpecLine("نظام أندرويد", "Android ${hostInfo.androidVersion} (API ${hostInfo.sdkInt})")
                    HostSpecLine("المعماريات المدعومة", hostInfo.supportedAbis.joinToString(", "))
                    HostSpecLine("أنوية المعالج الفعلية", "${hostInfo.cpuCores} Cores")
                    HostSpecLine("دعم 64-bit", if (hostInfo.is64Bit) "نعم (64-bit)" else "32-bit فقط")
                }
            }
        }

        // Live Memory & Storage Gauges
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Memory, null, tint = HyperEmerald)
                        Text("الذاكرة والتخزين (مباشر)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    MetricProgressGauge(
                        title = "استخدام الذاكرة العشوائية (RAM)",
                        valueText = "${hostInfo.usedRamMb} / ${hostInfo.totalRamMb} MB",
                        subtitle = "المتاح لتخصيص الأجهزة الافتراضية: ${hostInfo.availableRamMb} MB",
                        fraction = hostInfo.ramUsageFraction,
                        accent = WinSky
                    )

                    MetricProgressGauge(
                        title = "استخدام مساحة التخزين الداخلية",
                        valueText = String.format(
                            Locale.US,
                            "%.1f / %.1f GB",
                            hostInfo.usedStorageGb,
                            hostInfo.totalStorageGb
                        ),
                        subtitle = String.format(
                            Locale.US,
                            "المتاح حالياً: %.1f GB • إعدادات WinBox: %s",
                            hostInfo.availableStorageGb,
                            formatBytesHuman(configDirBytes)
                        ),
                        fraction = hostInfo.storageUsageFraction,
                        accent = Color(0xFFA78BFA)
                    )
                }
            }
        }

        // Real /dev/kvm Readiness Check
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(
                    1.dp,
                    if (hostInfo.kvmAccessible) HyperEmerald.copy(alpha = 0.5f) else StandbyAmber.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (hostInfo.kvmAccessible) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = if (hostInfo.kvmAccessible) HyperEmerald else StandbyAmber
                        )
                        Text(
                            text = "حالة تسريع KVM المادي",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = when {
                            hostInfo.kvmAccessible -> "ملف /dev/kvm متاح للقراءة والكتابة. يمكن تسريع الأنظمة ARM64 عند التشغيل عبر QEMU."
                            hostInfo.kvmDevicePresent -> "ملف /dev/kvm موجود لكن صلاحياته مقيّدة من نظام أندرويد. سيعمل QEMU بوضع TCG البرمجي."
                            else -> "مسار /dev/kvm غير متاح في هذه النواة. يمكنك إدارة أجهزتك وملفات ISO، واستخدام بيئة التحكم والمعاينة أو تصدير أوامر QEMU."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Honest Architecture Note
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CarbonSurface,
                border = BorderStroke(1.dp, WinSky.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Outlined.Info, null, tint = WinSky, modifier = Modifier.size(22.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "ملاحظة تقنية حول تشغيل ويندوز على أندرويد",
                            style = MaterialTheme.typography.titleSmall,
                            color = WinSky
                        )
                        Text(
                            text = "بسبب سياسات أمان أندرويد وعدم تضمين نواة QEMU التنفيذية (C/C++) داخل التطبيق، يوفّر WinBox VM فحصاً حقيقياً لترويسات ملفات Windows ISO (ISO 9660 / UDF / El Torito)، واكتشاف محركات التشغيل المثبتة مثل Termux/Limbo/Vectras مع سكربت إقلاع تلقائي، بالإضافة إلى عميل VNC مدمج (RFB 3.8) يعرض شاشة Windows الحقيقية مباشرة عند تشغيل QEMU.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Activity Logs
        item {
            SectionHeader(
                title = "سجل العمليات",
                subtitle = "${logs.size} حدث محفوظ",
                trailing = {
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Icon(Icons.Outlined.DeleteSweep, null, tint = PowerRose, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("مسح", color = PowerRose)
                        }
                    }
                }
            )
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    text = "لا توجد أحداث مسجّلة حالياً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(logs.take(15), key = { it.id }) { log ->
                val accent = when (log.level) {
                    "OK" -> HyperEmerald
                    "WARN" -> StandbyAmber
                    else -> WinSky
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SlateCard)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.DeveloperBoard, null, tint = accent, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(log.messageAr, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        LtrText(
                            text = formatTimestampArabic(log.createdAt),
                            color = TextMuted,
                            fontSize = 10.sp,
                            useMono = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HostSpecLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CarbonSurface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        LtrText(
            text = value,
            color = TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            useMono = true,
            maxLines = 1
        )
    }
}
