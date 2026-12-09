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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.nanahower.everday.image.DailyImageSources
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
    onImageSourceChange: (String) -> Unit,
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
            SectionTitle("每日图片")
            DailyImageSources.all.forEach { source ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onImageSourceChange(source.id) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (source.deprecated) "${source.displayName}（已停用）" else source.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = if (source.requiresNetwork) "需要联网，会缓存在本机" else "本机生成，离线可用",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    RadioDot(selected = source.id == state.imageSourceId)
                }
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
            InfoRow("本机标识", state.deviceId)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "这台设备的唯一标识，导出的备份里会带上它，用于区分记录归属。",
                style = MaterialTheme.typography.labelSmall,
            )

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            SectionTitle("数据")
            InfoRow("上次导出", state.lastExportAt ?: "还没有导出过")
            InfoRow("上次导入", state.lastImportAt ?: "还没有导入过")
            Spacer(Modifier.height(8.dp))
            Text(
                text = "没有服务器：数据只在本机和导出的备份里。建议定期导出。",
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
private fun RadioDot(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            ),
    )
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
