package app.nanahower.everday

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import app.nanahower.everday.ui.EverDayTheme
import app.nanahower.everday.ui.HistoryViewModel
import app.nanahower.everday.ui.PairingViewModel
import app.nanahower.everday.ui.SettingsViewModel
import app.nanahower.everday.ui.ThemeOptions
import app.nanahower.everday.ui.TodayViewModel
import app.nanahower.everday.ui.screens.HistoryScreen
import app.nanahower.everday.ui.screens.PairingScreen
import app.nanahower.everday.ui.screens.SettingsScreen
import app.nanahower.everday.ui.screens.TodayScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private enum class Screen { TODAY, HISTORY, SETTINGS, PAIRING }

class MainActivity : ComponentActivity() {

    private lateinit var settingsViewModel: SettingsViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as EverDayApp).container
        val todayViewModel = ViewModelProvider(this, TodayViewModel.Factory(container))[TodayViewModel::class.java]
        val historyViewModel = ViewModelProvider(this, HistoryViewModel.Factory(container))[HistoryViewModel::class.java]
        settingsViewModel = ViewModelProvider(this, SettingsViewModel.Factory(container))[SettingsViewModel::class.java]
        val pairingViewModel = ViewModelProvider(this, PairingViewModel.Factory(container))[PairingViewModel::class.java]

        // 冷启动时对齐提醒：闹钟可能在重启、清缓存后丢失。
        lifecycleScope.launch(Dispatchers.IO) { container.reminderScheduler.ensureScheduled() }

        setContent {
            val today by todayViewModel.state.collectAsState()
            val history by historyViewModel.state.collectAsState()
            val settings by settingsViewModel.state.collectAsState()
            val pairing by pairingViewModel.state.collectAsState()

            // 所有选择器都必须无条件注册：切换页面时重新注册会抛异常。
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri -> uri?.let(todayViewModel::exportTo) }

            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri -> uri?.let(todayViewModel::importFrom) }

            val identityExportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri -> uri?.let(pairingViewModel::exportIdentityTo) }

            val identityImportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri -> uri?.let(pairingViewModel::importIdentityFrom) }

            val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
                pairingViewModel.pairWith(result.contents)
            }

            val galleryQrLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.PickVisualMedia(),
            ) { uri -> uri?.let(pairingViewModel::pairFromImage) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted) settingsViewModel.refresh()
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
                    Screen.TODAY -> TodayScreen(
                        state = today,
                        onCheckIn = todayViewModel::checkIn,
                        onExport = { exportLauncher.launch(todayViewModel.suggestedExportName()) },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onOpenHistory = { screen = Screen.HISTORY },
                        onOpenSettings = { screen = Screen.SETTINGS },
                    )

                    Screen.HISTORY -> HistoryScreen(
                        state = history,
                        onPrevious = historyViewModel::previousDay,
                        onNext = historyViewModel::nextDay,
                        onToday = historyViewModel::backToToday,
                        onBack = { screen = Screen.TODAY },
                    )

                    Screen.SETTINGS -> {
                        // 从系统设置页返回时刷新权限状态（精确提醒、电池优化、通知）。
                        OnResume { settingsViewModel.refresh() }

                        SettingsScreen(
                            state = settings,
                            onBack = {
                                screen = Screen.TODAY
                                // 重置时间可能变了，回到今日页时重新归因。
                                todayViewModel.refresh()
                            },
                            onResetOffsetChange = settingsViewModel::setResetOffsetHours,
                            onCancelPendingReset = settingsViewModel::cancelPendingReset,
                            onThemeChange = settingsViewModel::setTheme,
                            onUnpair = settingsViewModel::unpair,
                            onOpenPairing = { screen = Screen.PAIRING },
                            onToggleReminder = settingsViewModel::setReminderEnabled,
                            onIntervalChange = settingsViewModel::setReminderIntervalHours,
                            onQuietStartChange = settingsViewModel::setQuietStart,
                            onQuietEndChange = settingsViewModel::setQuietEnd,
                            onOpenExactAlarmSettings = ::openExactAlarmSettings,
                            onRequestIgnoreBatteryOptimization = ::requestIgnoreBatteryOptimization,
                        )
                    }

                    Screen.PAIRING -> PairingScreen(
                        state = pairing,
                        onBack = {
                            screen = Screen.SETTINGS
                            settingsViewModel.refresh()
                            pairingViewModel.refresh()
                        },
                        onScan = {
                            val options = ScanOptions().apply {
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                setPrompt("扫描对方的配对码")
                                setBeepEnabled(false)
                                setOrientationLocked(false)
                            }
                            scanLauncher.launch(options)
                        },
                        onPickFromGallery = {
                            galleryQrLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onExportIdentity = {
                            identityExportLauncher.launch("ever-day-identity-${pairing.deviceId}.json")
                        },
                        onImportIdentity = { identityImportLauncher.launch(arrayOf("*/*")) },
                        onUnpair = pairingViewModel::unpair,
                    )
                }
            }
        }
    }

    /** 精确闹钟权限只能由用户在系统设置里授予（Android 12+）。 */
    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:$packageName"),
                ),
            )
        }
    }

    /**
     * 请求把本应用排除在电池优化之外。
     *
     * 优先直接弹系统确认框；部分国产 ROM 不认这个 intent，退回电池优化列表页，
     * 由用户自己找到 ever-day。
     */
    private fun requestIgnoreBatteryOptimization() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return

        val direct = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName"),
        )

        val opened = runCatching {
            startActivity(direct)
            true
        }.getOrElse {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                true
            }.getOrDefault(false)
        }

        if (!opened) {
            // 连列表页都打不开时，至少给出可照做的文字路径。
            settingsViewModel.showBatteryHint()
        }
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
