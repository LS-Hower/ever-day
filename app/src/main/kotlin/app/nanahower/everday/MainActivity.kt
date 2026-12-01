package app.nanahower.everday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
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
                TodayScreen(state = state, onCheckIn = viewModel::checkIn)
            }
        }
    }
}

@Composable
private fun TodayScreen(state: TodayUiState, onCheckIn: () -> Unit) {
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

            Spacer(Modifier.height(24.dp))
            Text(
                text = state.quote,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "对方：还没有数据（导入数据包后显示）",
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}
