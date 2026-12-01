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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import app.nanahower.everday.ui.EverDayTheme
import app.nanahower.everday.ui.HistoryViewModel
import app.nanahower.everday.ui.PairingViewModel
import app.nanahower.everday.ui.SettingsViewModel
import app.nanahower.everday.ui.TodayViewModel
import app.nanahower.everday.ui.screens.HistoryScreen
import app.nanahower.everday.ui.screens.PairingScreen
import app.nanahower.everday.ui.screens.SettingsScreen
import app.nanahower.everday.ui.screens.TodayScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private enum class Screen { TODAY, HISTORY, SETTINGS, PAIRING }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as EverDayApp).container
        val todayViewModel = ViewModelProvider(this, TodayViewModel.Factory(container))[TodayViewModel::class.java]
        val historyViewModel = ViewModelProvider(this, HistoryViewModel.Factory(container))[HistoryViewModel::class.java]
        val settingsViewModel = ViewModelProvider(this, SettingsViewModel.Factory(container))[SettingsViewModel::class.java]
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

                    Screen.SETTINGS -> SettingsScreen(
                        state = settings,
                        onBack = {
                            screen = Screen.TODAY
                            // 重置时间可能变了，回到今日页时重新归因。
                            todayViewModel.refresh()
                        },
                        onResetOffsetChange = settingsViewModel::setResetOffsetHours,
                        onThemeChange = settingsViewModel::setTheme,
                        onUnpair = settingsViewModel::unpair,
                        onOpenPairing = { screen = Screen.PAIRING },
                        onToggleReminder = settingsViewModel::setReminderEnabled,
                        onIntervalChange = settingsViewModel::setReminderIntervalHours,
                        onQuietStartChange = settingsViewModel::setQuietStart,
                        onQuietEndChange = settingsViewModel::setQuietEnd,
                        onOpenExactAlarmSettings = ::openExactAlarmSettings,
                    )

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
}
