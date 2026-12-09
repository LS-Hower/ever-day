package app.nanahower.everday

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import app.nanahower.everday.ui.EverDayTheme
import app.nanahower.everday.ui.HistoryViewModel
import app.nanahower.everday.ui.SettingsViewModel
import app.nanahower.everday.ui.ThemeOptions
import app.nanahower.everday.ui.TodayViewModel
import app.nanahower.everday.ui.screens.HistoryScreen
import app.nanahower.everday.ui.screens.SettingsScreen
import app.nanahower.everday.ui.screens.TodayScreen

private enum class Screen { TODAY, HISTORY, SETTINGS }

class MainActivity : ComponentActivity() {

    private lateinit var todayViewModel: TodayViewModel
    private lateinit var settingsViewModel: SettingsViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as EverDayApp).container
        todayViewModel = ViewModelProvider(this, TodayViewModel.Factory(container))[TodayViewModel::class.java]
        val historyViewModel = ViewModelProvider(this, HistoryViewModel.Factory(container))[HistoryViewModel::class.java]
        settingsViewModel = ViewModelProvider(this, SettingsViewModel.Factory(container))[SettingsViewModel::class.java]

        setContent {
            val today by todayViewModel.state.collectAsState()
            val history by historyViewModel.state.collectAsState()
            val settings by settingsViewModel.state.collectAsState()

            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri -> uri?.let(todayViewModel::exportTo) }

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri -> uri?.let(todayViewModel::importFrom) }

            val storagePermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) {
                    todayViewModel.shareToday()
                } else {
                    todayViewModel.showMessage("没有相册权限，无法保存分享图")
                }
            }

            EverDayTheme(themeIndex = settings.themeIndex) {
                // 状态栏跟着主题色走；启动主题里的绿色只在冷启动瞬间出现。
                val primary = ThemeOptions.getOrElse(settings.themeIndex) { ThemeOptions.first() }.primary
                val rootView = LocalView.current
                SideEffect {
                    window.statusBarColor = primary.toArgb()
                    WindowCompat.getInsetsController(window, rootView).isAppearanceLightStatusBars = false
                }

                var screen by rememberSaveable { mutableStateOf(Screen.TODAY) }

                when (screen) {
                    Screen.TODAY -> {
                        OnResume { todayViewModel.refresh() }

                        TodayScreen(
                            state = today,
                            onCheckIn = { todayViewModel.checkIn() },
                            onBackfill = { today.backfillDate?.let { todayViewModel.checkIn(it) } },
                            onShare = {
                                if (needsLegacyStoragePermission()) {
                                    storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                } else {
                                    todayViewModel.shareToday()
                                }
                            },
                            onExport = { exportLauncher.launch(todayViewModel.suggestedExportName()) },
                            onImport = { importLauncher.launch(arrayOf("*/*")) },
                            onOpenHistory = { screen = Screen.HISTORY },
                            onOpenSettings = { screen = Screen.SETTINGS },
                        )
                    }

                    Screen.HISTORY -> HistoryScreen(
                        state = history,
                        onPrevious = historyViewModel::previousDay,
                        onNext = historyViewModel::nextDay,
                        onToday = historyViewModel::backToToday,
                        onSelectSource = historyViewModel::selectSource,
                        onLoadImage = historyViewModel::loadImageOnDemand,
                        onBack = { screen = Screen.TODAY },
                    )

                    Screen.SETTINGS -> SettingsScreen(
                        state = settings,
                        onBack = {
                            screen = Screen.TODAY
                            // 重置时间或图片源可能变了，回今日页时重新归因与取图。
                            todayViewModel.refresh()
                        },
                        onResetOffsetChange = settingsViewModel::setResetOffsetHours,
                        onCancelPendingReset = settingsViewModel::cancelPendingReset,
                        onThemeChange = settingsViewModel::setTheme,
                        onToggleImageSource = settingsViewModel::toggleImageSource,
                    )
                }
            }
        }
    }

    /** Android 10 起写相册不需要权限；8–9 需要 WRITE_EXTERNAL_STORAGE。 */
    private fun needsLegacyStoragePermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) != PackageManager.PERMISSION_GRANTED
    }
}

/** 在宿主 Activity 每次回到前台时执行一次 [action]。 */
@Composable
private fun OnResume(action: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) action()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
