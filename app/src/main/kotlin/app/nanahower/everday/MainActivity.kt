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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nanahower.everday.core.QuotePickerV1
import app.nanahower.everday.core.Seed
import app.nanahower.everday.ui.EverDayTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            EverDayTheme {
                TodayScreen()
            }
        }
    }
}

private val placeholderQuotes = listOf(
    "把今天过成值得记住的一天。",
    "慢一点也没关系。",
    "连续不是天赋，是选择。",
    "今天也在这里。",
    "小事做久了，就成了自己的形状。",
)

@Composable
private fun TodayScreen() {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val seed = remember(today) { Seed.relativeDay(today) }
    val quote = remember(today) { QuotePickerV1.pick(seed, placeholderQuotes) }

    var checkedAt by remember { mutableStateOf<Instant?>(null) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = today.format(DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "种子 $seed",
                style = MaterialTheme.typography.labelMedium,
            )

            Spacer(Modifier.height(24.dp))

            val current = checkedAt
            if (current == null) {
                Text(text = "今天还没打卡", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { checkedAt = Instant.now() }) {
                    Text("打卡")
                }
            } else {
                val local = current.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
                Text(text = "今天已打卡 · $local", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { }, enabled = false) {
                    Text("今天已打卡")
                }
            }

            Spacer(Modifier.height(32.dp))

            Text(
                text = quote,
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
