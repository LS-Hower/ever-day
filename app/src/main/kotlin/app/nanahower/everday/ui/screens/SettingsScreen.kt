package app.nanahower.everday.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.nanahower.everday.ui.SettingsUiState
import app.nanahower.everday.ui.ThemeOptions
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onResetOffsetChange: (Int) -> Unit,
    onCancelPendingReset: () -> Unit,
    onThemeChange: (Int) -> Unit,
    onUnpair: () -> Unit,
    onOpenPairing: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onQuietStartChange: (Int) -> Unit,
    onQuietEndChange: (Int) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestIgnoreBatteryOptimization: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("返回") }
                Text(text = "设置", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle("重置时间")
            Text(
                text = "推迟 ${state.resetOffsetHours} 小时",
                style = MaterialTheme.typography.bodyLarge,
            )
            Slider(
                value = state.resetOffsetHours.toFloat(),
                onValueChange = { onResetOffsetChange(it.roundToInt()) },
                valueRange = 0f..23f,
                steps = 22,
            )
            Text(
                text = "默认 0 点重置：凌晨 3 点打卡会记到前一天。推迟 8 小时后，凌晨 3 点就算当天。",
                style = MaterialTheme.typography.labelSmall,
            )
            state.pendingResetOffsetMinutes?.let { pending ->
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已预约：${pending / 60} 小时，将于 ${state.pendingEffectiveFrom} 生效",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onCancelPendingReset) { Text("取消预约") }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionTitle("打卡提醒")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "提醒我打卡", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = state.reminderEnabled, onCheckedChange = onToggleReminder)
            }

            if (state.reminderEnabled) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "每 ${state.reminderIntervalHours} 小时提醒一次，直到当天打卡",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = state.reminderIntervalHours.toFloat(),
                    onValueChange = { onIntervalChange(it.roundToInt()) },
                    valueRange = 1f..12f,
                    steps = 10,
                )

                HourRow(
                    label = "静默时段开始",
                    value = state.quietStartLabel,
                    onMinus = { onQuietStartChange((state.quietStartMinutes - 60 + 1440) % 1440) },
                    onPlus = { onQuietStartChange((state.quietStartMinutes + 60) % 1440) },
                )
                HourRow(
                    label = "静默时段结束",
                    value = state.quietEndLabel,
                    onMinus = { onQuietEndChange((state.quietEndMinutes - 60 + 1440) % 1440) },
                    onPlus = { onQuietEndChange((state.quietEndMinutes + 60) % 1440) },
                )
                Text(
                    text = "静默时段内不提醒；落在里面的提醒会推迟到结束后再发。",
                    style = MaterialTheme.typography.labelSmall,
                )

                Spacer(Modifier.height(8.dp))
                InfoRow("下次提醒", state.nextReminderAt ?: "—")

                if (!state.exactAlarmAllowed) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "没有精确提醒权限，提醒可能晚几分钟到一小时。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(onClick = onOpenExactAlarmSettings) { Text("去允许精确提醒") }
                }

                if (state.batteryOptimizationIgnored) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = "已允许后台运行", style = MaterialTheme.typography.labelSmall)
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "有些系统会限制后台运行，导致提醒不准时。把 ever-day 加入电池优化白名单可以缓解。",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    TextButton(onClick = onRequestIgnoreBatteryOptimization) { Text("关闭电池优化") }
                }
            }

            if (!state.notificationsAllowed) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "通知权限未开启，提醒不会显示。请在系统设置里允许 ever-day 发送通知。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(24.dp))
            SectionTitle("主题色")
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ThemeOptions.forEachIndexed { index, option ->
                    val selected = index == state.themeIndex
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(option.primary)
                            .then(
                                if (selected) {
                                    Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onThemeChange(index) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = ThemeOptions.getOrNull(state.themeIndex)?.name ?: "",
                style = MaterialTheme.typography.labelMedium,
            )

            Spacer(Modifier.height(24.dp))
            SectionTitle("设备")
            InfoRow("我的设备标识", state.deviceId)
            InfoRow("对方", state.peerDeviceId ?: "还没配对")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenPairing) {
                    Text(if (state.peerDeviceId == null) "去配对" else "重新配对")
                }
                if (state.peerDeviceId != null) {
                    TextButton(onClick = onUnpair) { Text("解除配对") }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            SectionTitle("数据")
            InfoRow("上次导出", state.lastExportAt ?: "还没有导出过")
            InfoRow("上次导入", state.lastImportAt ?: "还没有导入过")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "没有服务器：数据只在本机和导出的数据包里。建议定期导出备份。",
                style = MaterialTheme.typography.labelSmall,
            )

            state.message?.let { message ->
                Spacer(Modifier.height(16.dp))
                Text(text = message, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun HourRow(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onMinus) { Text("−") }
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onPlus) { Text("+") }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall)
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}
