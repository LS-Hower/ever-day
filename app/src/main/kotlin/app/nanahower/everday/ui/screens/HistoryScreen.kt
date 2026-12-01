package app.nanahower.everday.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nanahower.everday.ui.HistoryUiState

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onBack: () -> Unit,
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
                Text(text = state.date.format(DateStyles.DATE), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onToday) { Text("今天") }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TextButton(onClick = onPrevious) { Text("‹ 前一天") }
                TextButton(onClick = onNext) { Text("后一天 ›") }
            }

            Spacer(Modifier.height(12.dp))
            DailyImage(image = state.image, size = 240.dp)

            Spacer(Modifier.height(16.dp))
            Text(text = "种子 ${state.seed}", style = MaterialTheme.typography.labelMedium)

            Spacer(Modifier.height(12.dp))
            Text(
                text = state.myCheckedAt?.let { "我：已打卡 $it" } ?: "我：未打卡",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    !state.peerKnown -> "对方：还没配对"
                    state.peerCheckedAt != null -> "对方：已打卡 ${state.peerCheckedAt}"
                    else -> "对方：未打卡"
                },
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "当日打卡记录值 ${state.recordValue}",
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(16.dp))
            Text(
                text = state.quote,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            if (state.isFuture) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "未来日期没有打卡记录，但图片与一句话是确定的",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
