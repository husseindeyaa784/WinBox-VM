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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.system.EngineLauncher
import com.example.data.system.RootKvmHelper
import com.example.data.system.RootKvmStatus
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnSkyDark
import com.example.ui.theme.PowerRose
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StandbyAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky

@Composable
fun SettingsScreen(
    rootKvmStatus: RootKvmStatus,
    isCheckingRoot: Boolean,
    turboTcgEnabled: Boolean,
    rootKvmEnabled: Boolean,
    rootPhantomFixEnabled: Boolean,
    rootBigCoreAffinityEnabled: Boolean,
    rootPerfModeEnabled: Boolean,
    onCheckRoot: () -> Unit,
    onApplyPhantomFixRoot: () -> Unit,
    onTurboTcgChanged: (Boolean) -> Unit,
    onRootKvmChanged: (Boolean) -> Unit,
    onRootPhantomFixChanged: (Boolean) -> Unit,
    onRootBigCoreAffinityChanged: (Boolean) -> Unit,
    onRootPerfModeChanged: (Boolean) -> Unit,
    onResetOnboarding: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "الإعدادات",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "ميزات الروت و KVM للمستقبل + تحسينات الأداء العامة",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Live Root & /dev/kvm Status Card
        item {
            val accent = when {
                rootKvmStatus.kvmReadWrite -> HyperEmerald
                rootKvmStatus.rootAccessGranted == true -> WinSky
                else -> StandbyAmber
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "حالة الروت و /dev/kvm",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "فحص حقيقي للجهاز (لا يُطلب إذن الروت إلا عند الضغط)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusChip(
                            label = "الروت (su)",
                            value = when {
                                rootKvmStatus.rootAccessGranted == true -> "مفعّل"
                                rootKvmStatus.suBinaryFound -> "موجود"
                                else -> "غير متوفر"
                            },
                            active = rootKvmStatus.rootAccessGranted == true || rootKvmStatus.suBinaryFound,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(
                            label = "/dev/kvm",
                            value = when {
                                rootKvmStatus.kvmReadWrite -> "جاهز RW"
                                rootKvmStatus.kvmDeviceExists -> "مقيّد"
                                else -> "غير موجود"
                            },
                            active = rootKvmStatus.kvmReadWrite,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CarbonSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = rootKvmStatus.summaryAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Button(
                        onClick = onCheckRoot,
                        enabled = !isCheckingRoot,
                        colors = ButtonDefaults.buttonColors(containerColor = WinSky, contentColor = OnSkyDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("check_root_kvm_button")
                    ) {
                        if (isCheckingRoot) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = OnSkyDark
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("جارٍ فحص الروت و KVM...")
                        } else {
                            Icon(Icons.Outlined.Security, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("فحص الروت و /dev/kvm الآن")
                        }
                    }
                }
            }
        }

        // Future Root Features Section
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ميزات الروت (للمستقبل)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يمكنك تجهيزها الآن، وإذا لم يتوفر روت سيعمل التطبيق تلقائياً بالوضع العادي بدون أخطاء.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    SettingsToggleRow(
                        icon = Icons.Outlined.Bolt,
                        tint = HyperEmerald,
                        title = "تسريع KVM العتادي (Windows ARM64)",
                        subtitle = "يستخدم -accel kvm -cpu host فور توفر روت ونواة تدعم /dev/kvm (يرتد تلقائياً لـ TCG إن لم يتوفر).",
                        checked = rootKvmEnabled,
                        onCheckedChange = onRootKvmChanged,
                        tag = "settings_root_kvm_switch"
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    SettingsToggleRow(
                        icon = Icons.Outlined.Security,
                        tint = WinSky,
                        title = "تعطيل قتل العمليات الخلفية (Phantom Killer)",
                        subtitle = "يمنع أندرويد من إيقاف Termux في الخلفية عبر الروت عند تشغيل QEMU.",
                        checked = rootPhantomFixEnabled,
                        onCheckedChange = onRootPhantomFixChanged,
                        tag = "settings_root_phantom_switch"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(RootKvmHelper.PHANTOM_KILLER_DISABLE_CMD))
                                onShowMessage("تم نسخ الأمر — يمكنك تشغيله عبر Shizuku / ADB أو Root")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_phantom_cmd_btn"),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, tint = WinSky, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("نسخ لـ Shizuku", color = WinSky, fontSize = 11.5.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onApplyPhantomFixRoot,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("apply_phantom_root_btn"),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            border = BorderStroke(1.dp, HyperEmerald.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, null, tint = HyperEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تطبيق بالروت", color = HyperEmerald, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    SettingsToggleRow(
                        icon = Icons.Outlined.Tune,
                        tint = StandbyAmber,
                        title = "تثبيت QEMU على أنوية الأداء (Big Cores)",
                        subtitle = "يوجه المعالجة عبر taskset للأنوية القوية لتقليل التقطيع في Snapdragon.",
                        checked = rootBigCoreAffinityEnabled,
                        onCheckedChange = onRootBigCoreAffinityChanged,
                        tag = "settings_root_affinity_switch"
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    SettingsToggleRow(
                        icon = Icons.Outlined.Speed,
                        tint = PowerRose,
                        title = "وضع الأداء الثابت أثناء التشغيل (Fixed Perf)",
                        subtitle = "يطلب عبر الروت إبقاء تردد المعالج مرتفعاً طوال جلسة Windows ويعيده تلقائياً عند الإغلاق.",
                        checked = rootPerfModeEnabled,
                        onCheckedChange = onRootPerfModeChanged,
                        tag = "settings_root_perf_switch"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StandbyAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, StandbyAmber.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "تنبيه صادق: فتح البوتلودر وعمل الروت يمسح بيانات الهاتف وقد يعطّل بعض تطبيقات البنوك والضمان، وتسريع KVM يعمل لأنظمة ARM64 فقط على معالج ARM64.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StandbyAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // General Performance & Help Settings
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "إعدادات الأداء العامة",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    SettingsToggleRow(
                        icon = Icons.Outlined.Bolt,
                        tint = HyperEmerald,
                        title = "وضع السرعة القصوى (Turbo TCG)",
                        subtitle = "يعمل بدون روت: كاش ترجمة 512–768MB + كاش قرص 8MB لملفات qcow2.",
                        checked = turboTcgEnabled,
                        onCheckedChange = onTurboTcgChanged,
                        tag = "settings_turbo_tcg_switch"
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { EngineLauncher.openTermuxAppSettings(context) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.BatteryChargingFull, null, tint = StandbyAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("بطارية Termux", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { EngineLauncher.openSystemSettings(context) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.Memory, null, tint = WinSky, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إعدادات الهاتف", color = TextPrimary, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = onResetOnboarding,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_show_onboarding_btn")
                    ) {
                        Icon(Icons.Outlined.HelpOutline, null, tint = WinSky, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إعادة عرض شرح طريقة عمل التطبيق", color = WinSky)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val color = if (active) HyperEmerald else TextSecondary
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CarbonSurface,
        border = BorderStroke(1.dp, if (active) HyperEmerald.copy(alpha = 0.45f) else HairlineBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
