package app.nanahower.everday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import app.nanahower.everday.ui.EverDayTheme
import app.nanahower.everday.ui.HistoryUiState
import app.nanahower.everday.ui.HistoryViewModel
import app.nanahower.everday.ui.TodayUiState
import app.nanahower.everday.ui.TodayViewModel
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as EverDayApp).container
        val todayViewModel = ViewModelProvider(this, TodayViewModel.Factory(container))[TodayViewModel::class.java]
        val historyViewModel = ViewModelProvider(this, HistoryViewModel.Factory(container))[HistoryViewModel::class.java]

        setContent {
            EverDayTheme {
                val today by todayViewModel.state.collectAsState()
                val history by historyViewModel.state.collectAsState()
                var showHistory by rememberSaveable { mutableStateOf(false) }

                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri -> uri?.let(todayViewModel::exportTo) }

                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri -> uri?.let(todayViewModel::importFrom) }

                if (showHistory) {
                    HistoryScreen(
                        state = history,
                        onPrevious = historyViewModel::previousDay,
                        onNext = historyViewModel::nextDay,
                        onToday = historyViewModel::backToToday,
                        onBack = { showHistory = false },
                    )
                } else {
                    TodayScreen(
                        state = today,
                        onCheckIn = todayViewModel::checkIn,
                        onExport = { exportLauncher.launch(todayViewModel.suggestedExportName()) },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onOpenHistory = { showHistory = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyImage(image: ImageBitmap?, size: Dp = 180.dp) {
    val shape = RoundedCornerShape(12.dp)
    if (image == null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    } else {
        Image(
            bitmap = image,
            contentDescription = "每日图片",
            modifier = Modifier.size(size).clip(shape),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun TodayScreen(
    state: TodayUiState,
    onCheckIn: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onOpenHistory: () -> Unit,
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

            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenHistory) { Text("查看历史") }
        }
    }
}

@Composable
private fun HistoryScreen(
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

private object DateStyles {
    val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")
}
