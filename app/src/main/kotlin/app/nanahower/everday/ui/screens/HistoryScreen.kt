package app.nanahower.everday.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
import app.nanahower.everday.ui.HistoryUiState
import app.nanahower.everday.ui.ImageLoadState

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onSelectSource: (String) -> Unit,
    onLoadImage: () -> Unit,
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

            // 图源切换器：只影响本页查看，不改全局设置。
            if (state.availableSources.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.availableSources.forEach { source ->
                        FilterChip(
                            selected = source.id == state.selectedSourceId,
                            onClick = { onSelectSource(source.id) },
                            label = { Text(source.name) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            DailyImage(image = state.image, size = 240.dp)

            // 联网图源的历史日期不自动抓取，等用户明确点一下。
            when (state.imageState) {
                ImageLoadState.Loading -> {
                    Spacer(Modifier.height(8.dp))
                    Text(text = "正在加载图片…", style = MaterialTheme.typography.labelMedium)
                }

                ImageLoadState.Failed -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "图片加载失败，请检查网络后重试",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(onClick = onLoadImage) { Text("重试") }
                }

                ImageLoadState.Unavailable -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "这一天没有可用的图片（${state.sourceName}）",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(onClick = onLoadImage) { Text("重新加载") }
                }

                else -> {
                    if (state.canLoadOnDemand) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "「${state.sourceName}」需要联网，历史图片按需加载",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = onLoadImage) { Text("加载当日图片") }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = state.myCheckedAt?.let {
                    if (state.backfilled) "已打卡 $it（补签）" else "已打卡 $it"
                } ?: "未打卡",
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
            state.quoteFrom?.let { from ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "—— $from",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "图片源：${state.sourceName}",
                style = MaterialTheme.typography.labelSmall,
            )

            if (state.isFuture) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "未来日期没有打卡记录，但图片与一句话是确定的",
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.size(24.dp))
        }
    }
}
