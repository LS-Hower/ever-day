package app.nanahower.everday.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nanahower.everday.ui.TodayUiState

@Composable
fun TodayScreen(
    state: TodayUiState,
    onCheckIn: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = state.date.format(DateStyles.DATE),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(text = "种子 ${state.seed}", style = MaterialTheme.typography.labelMedium)

            Spacer(Modifier.height(16.dp))
            DailyImage(image = state.image)
            Spacer(Modifier.height(16.dp))

            val checkedAt = state.checkedAtLocal
            if (checkedAt == null) {
                Text(text = "今天还没打卡", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onCheckIn, enabled = !state.loading) {
                    Text("打卡")
                }
            } else {
                Text(text = "今天已打卡 · $checkedAt", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Button(onClick = {}, enabled = false) {
                    Text("今天已打卡")
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "打卡记录值 ${state.recordValue}　累计 ${state.totalCheckedDays} 天",
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(8.dp))
            Text(text = state.peerStatus, style = MaterialTheme.typography.bodySmall)
            state.peerDataUpdatedAt?.let { updatedAt ->
                Text(text = "对方数据更新至 $updatedAt", style = MaterialTheme.typography.labelSmall)
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onExport) { Text("导出数据包") }
                OutlinedButton(onClick = onImport) { Text("导入数据包") }
            }

            state.exportReminder?.let { reminder ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = reminder,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }

            state.message?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = state.quote,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenHistory) { Text("查看历史") }
                TextButton(onClick = onOpenSettings) { Text("设置") }
            }
        }
    }
}
