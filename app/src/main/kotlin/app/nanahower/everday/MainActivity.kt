package app.nanahower.everday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import app.nanahower.everday.ui.EverDayTheme
import app.nanahower.everday.ui.TodayUiState
import app.nanahower.everday.ui.TodayViewModel
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as EverDayApp).container
        val viewModel = ViewModelProvider(this, TodayViewModel.Factory(container))[TodayViewModel::class.java]

        setContent {
            EverDayTheme {
                val state by viewModel.state.collectAsState()

                val exportLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/json"),
                ) { uri -> uri?.let(viewModel::exportTo) }

                val importLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri -> uri?.let(viewModel::importFrom) }

                TodayScreen(
                    state = state,
                    onCheckIn = viewModel::checkIn,
                    onExport = { exportLauncher.launch(viewModel.suggestedExportName()) },
                    onImport = { importLauncher.launch(arrayOf("*/*")) },
                )
            }
        }
    }
}

@Composable
private fun TodayScreen(
    state: TodayUiState,
    onCheckIn: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = state.date.format(DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(text = "种子 ${state.seed}", style = MaterialTheme.typography.labelMedium)

            Spacer(Modifier.height(24.dp))

            val checkedAt = state.checkedAtLocal
            if (checkedAt == null) {
                Text(text = "今天还没打卡", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onCheckIn, enabled = !state.loading) {
                    Text("打卡")
                }
            } else {
                Text(text = "今天已打卡 · $checkedAt", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = {}, enabled = false) {
                    Text("今天已打卡")
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "打卡记录值 ${state.recordValue}　累计 ${state.totalCheckedDays} 天",
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(8.dp))
            Text(text = state.peerStatus, style = MaterialTheme.typography.bodySmall)
            state.peerDataUpdatedAt?.let { updatedAt ->
                Text(
                    text = "对方数据更新至 $updatedAt",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            Spacer(Modifier.height(24.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onExport) { Text("导出数据包") }
                OutlinedButton(onClick = onImport) { Text("导入数据包") }
            }

            val message = state.message
            if (message != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = state.quote,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}
