package app.nanahower.everday.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 预设主题色（需求 §6：用户可自行切换主题色）。
 *
 * 存在 SettingsStore 里的是下标，新增主题只能追加，不能调整顺序。
 */
data class ThemeOption(val name: String, val primary: Color, val container: Color)

val ThemeOptions: List<ThemeOption> = listOf(
    ThemeOption("松绿", Color(0xFF2E7D5B), Color(0xFFD6E9DF)),
    ThemeOption("靛蓝", Color(0xFF3F51B5), Color(0xFFDDE1F7)),
    ThemeOption("朱红", Color(0xFFC62828), Color(0xFFF7DADA)),
    ThemeOption("暖橙", Color(0xFFEF6C00), Color(0xFFFCE4CC)),
    ThemeOption("墨紫", Color(0xFF6A1B9A), Color(0xFFEBDCF5)),
)

@Composable
fun EverDayTheme(themeIndex: Int = 0, content: @Composable () -> Unit) {
    val option = ThemeOptions.getOrElse(themeIndex) { ThemeOptions.first() }
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = option.primary,
            primaryContainer = option.container,
        ),
        content = content,
    )
}
