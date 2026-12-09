package app.nanahower.everday.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `device id is generated once and stays stable`() {
        val first = SettingsStore(context).deviceId
        val second = SettingsStore(context).deviceId

        assertEquals(first, second)
        assertTrue(first.matches(Regex("^[a-z0-9-]{6,32}$")))
    }

    @Test
    fun `device id can be adopted from a backup`() {
        val settings = SettingsStore(context)

        assertEquals(true, settings.adoptDeviceId("olddevice001"))
        assertEquals("olddevice001", SettingsStore(context).deviceId)

        // 非法值被拒绝，且不会把手上的 id 弄坏
        assertEquals(false, settings.adoptDeviceId("BAD ID!"))
        assertEquals("olddevice001", settings.deviceId)
    }

    @Test
    fun `window delays default to midnight and are clamped`() {
        val settings = SettingsStore(context)

        assertEquals(0, settings.startDelayHours)
        assertEquals(24, settings.endDelayHours)

        settings.startDelayHours = 8
        settings.endDelayHours = 20
        assertEquals(8, settings.startDelayHours)
        assertEquals(20, settings.endDelayHours)

        settings.startDelayHours = 30
        settings.endDelayHours = 30
        assertEquals(23, settings.startDelayHours)
        assertEquals(24, settings.endDelayHours)

        settings.startDelayHours = -5
        settings.endDelayHours = -5
        assertEquals(0, settings.startDelayHours)
        assertEquals(0, settings.endDelayHours)
    }

    @Test
    fun `legacy reset offset migrates into the start delay`() {
        val prefs = context.getSharedPreferences("ever-day-settings", Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("reset_offset_minutes", 480)
            .remove("window_start_delay_hours")
            .apply()

        val settings = SettingsStore(context)

        assertEquals(8, settings.startDelayHours)
        assertEquals(24, settings.endDelayHours)
    }

    @Test
    fun `theme index persists`() {
        val settings = SettingsStore(context)

        assertEquals(0, settings.themeIndex)
        settings.themeIndex = 3
        assertEquals(3, SettingsStore(context).themeIndex)
    }

    @Test
    fun `image sources default to the abstract one and can be multi-selected`() {
        val settings = SettingsStore(context)

        assertEquals(listOf("abstract-v1"), settings.enabledImageSourceIds)

        settings.enabledImageSourceIds = listOf("abstract-v1", "bing-daily", "abstract-v1")
        assertEquals(listOf("abstract-v1", "bing-daily"), SettingsStore(context).enabledImageSourceIds)

        // 空列表被拒绝，不会把用户弄成“一个图源都没有”
        settings.enabledImageSourceIds = emptyList()
        assertEquals(listOf("abstract-v1", "bing-daily"), settings.enabledImageSourceIds)
    }

    @Test
    fun `export and import timestamps round trip`() {
        val settings = SettingsStore(context)
        assertNull(settings.lastExportAtEpochMillis)

        settings.lastExportAtEpochMillis = 1_700_000_000_000L
        settings.lastImportGeneratedAtEpochMillis = 1_700_000_100_000L

        val reloaded = SettingsStore(context)
        assertEquals(1_700_000_000_000L, reloaded.lastExportAtEpochMillis)
        assertEquals(1_700_000_100_000L, reloaded.lastImportGeneratedAtEpochMillis)
    }
}
