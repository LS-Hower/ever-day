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
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    state: TodayUiState,
    onCheckIn: () -> Unit,
    onBackfill: () -> Unit,
    onShare: () -> Unit,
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

            state.backfillDate?.let { backfill ->
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onBackfill) {
                    Text("补签 ${backfill.format(DateTimeFormatter.ofPattern("M 月 d 日"))}")
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "打卡记录值 ${state.recordValue}　累计 ${state.totalCheckedDays} 天",
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(20.dp))
            Button(onClick = onShare) { Text("生成分享图") }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onExport) { Text("导出备份") }
                OutlinedButton(onClick = onImport) { Text("恢复备份") }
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
