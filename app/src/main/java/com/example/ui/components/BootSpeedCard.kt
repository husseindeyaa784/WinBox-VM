package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.system.EngineLauncher
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StandbyAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinSky

private data class OfficialLink(
    val label: String,
    val url: String,
    val accent: Color
)

private val officialWindowsLinks = listOf(
    OfficialLink(
        label = "Windows 10 الرسمي",
        url = "https://www.microsoft.com/en-us/software-download/windows10",
        accent = WinSky
    ),
    OfficialLink(
        label = "Win 11 LTSC",
        url = "https://www.microsoft.com/en-us/evalcenter",
        accent = HyperEmerald
    ),
    OfficialLink(
        label = "Tiny11 Builder",
        url = "https://github.com/ntdevlabs/tiny11builder/releases",
        accent = StandbyAmber
    ),
    OfficialLink(
        label = "Winlator للبرامج",
        url = "https://github.com/brunodev85/winlator/releases",
        accent = Color(0xFFA78BFA)
    )
)

@Composable
fun BootSpeedCard(
    turboTcgEnabled: Boolean,
    hasVm: Boolean,
    onTurboTcgChanged: (Boolean) -> Unit,
    onTuneSpecsClick: () -> Unit,
    onOpenVmClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(true) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("boot_speed_options_card"),
        shape = RoundedCornerShape(20.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, HyperEmerald.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(HyperEmerald.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RocketLaunch,
                            contentDescription = null,
                            tint = HyperEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "خيارات لتسريع الإقلاع",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "اضغط الزر بجانب كل خيار للانتقال مباشرة لتفعيله",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("toggle_boot_speed_card")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (expanded) "إخفاء خيارات التسريع" else "إظهار خيارات التسريع",
                        tint = TextSecondary
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CarbonSurface)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Turbo TCG Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Bolt, null, tint = HyperEmerald, modifier = Modifier.size(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "وضع السرعة القصوى (Turbo TCG)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "كاش ترجمة 512–768MB + كاش قرص 8MB (آمن بدون تجميد)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = turboTcgEnabled,
                            onCheckedChange = onTurboTcgChanged,
                            modifier = Modifier.testTag("turbo_tcg_switch")
                        )
                    }

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    // 2. Termux battery optimization
                    SpeedActionRow(
                        icon = Icons.Outlined.BatteryChargingFull,
                        tint = StandbyAmber,
                        title = "بطارية Termux «بلا قيود»",
                        subtitle = "ادخل البطارية واختر بلا قيود ثم اقفله في الخلفية",
                        buttonText = "فتح الإعداد",
                        tag = "speed_termux_battery_btn",
                        onClick = {
                            EngineLauncher.openTermuxAppSettings(context)
                            onShowMessage("اختر البطارية ← بلا قيود لـ Termux")
                        }
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    // 3. WinBox VM battery optimization
                    SpeedActionRow(
                        icon = Icons.Outlined.BatteryChargingFull,
                        tint = WinSky,
                        title = "بطارية WinBox VM «بلا قيود»",
                        subtitle = "يمنع HyperOS من تجميد الشاشة عند التصغير",
                        buttonText = "فتح الإعداد",
                        tag = "speed_winbox_battery_btn",
                        onClick = {
                            EngineLauncher.openAppSettings(context, context.packageName)
                            onShowMessage("اختر البطارية ← بلا قيود لـ WinBox VM")
                        }
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    // 4. Disable RAM Extension
                    SpeedActionRow(
                        icon = Icons.Outlined.Memory,
                        tint = Color(0xFFF87171),
                        title = "إيقاف «زيادة الرام» (RAM Ext)",
                        subtitle = "الإعدادات الإضافية ← زيادة الذاكرة ← إيقاف",
                        buttonText = "فتح الإعداد",
                        tag = "speed_ram_ext_btn",
                        onClick = {
                            EngineLauncher.openSystemSettings(context)
                            onShowMessage("في HyperOS: الإعدادات الإضافية ← زيادة الذاكرة ← إيقاف")
                        }
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    // 5. Optimal CPU cores / RAM preset
                    SpeedActionRow(
                        icon = Icons.Outlined.Tune,
                        tint = HyperEmerald,
                        title = "ضبط الأنوية والرام المثالي",
                        subtitle = "يضبط 4 أنوية و4–6GB RAM لتقليل تعارض TCG",
                        buttonText = if (hasVm) "ضبط الآن" else "إنشاء",
                        tag = "speed_tune_specs_btn",
                        onClick = onTuneSpecsClick
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    // 6. Snapshot / Resolution tip
                    SpeedActionRow(
                        icon = Icons.Outlined.Speed,
                        tint = WinSky,
                        title = "الحفظ الفوري ودقة 1024×768",
                        subtitle = "افتح الجهاز لاستخدام «حفظ فوري» وخفض الدقة",
                        buttonText = if (hasVm) "فتح الجهاز" else "البدء",
                        tag = "speed_open_vm_btn",
                        onClick = onOpenVmClick
                    )

                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))

                    // 7. Official lightweight Windows & Winlator links
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "روابط Windows الرسمية والخفيفة + Winlator",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            officialWindowsLinks.forEach { link ->
                                OutlinedButton(
                                    onClick = { EngineLauncher.openExternalUrl(context, link.url) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("official_link_${link.label}"),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    border = BorderStroke(1.dp, link.accent.copy(alpha = 0.55f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInNew,
                                        contentDescription = null,
                                        tint = link.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = link.label,
                                        color = link.accent,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    buttonText: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(
            onClick = onClick,
            colors = ButtonDefaults.textButtonColors(
                containerColor = tint.copy(alpha = 0.14f),
                contentColor = tint
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag(tag)
        ) {
            Text(
                text = buttonText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
