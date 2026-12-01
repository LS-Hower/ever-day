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
    fun `reset offset defaults to zero and is clamped`() {
        val settings = SettingsStore(context)

        assertEquals(0, settings.resetOffsetMinutes)

        settings.resetOffsetMinutes = 480
        assertEquals(480, settings.resetOffsetMinutes)

        settings.resetOffsetMinutes = 5000
        assertEquals(1439, settings.resetOffsetMinutes)

        settings.resetOffsetMinutes = -30
        assertEquals(0, settings.resetOffsetMinutes)
    }

    @Test
    fun `peer device id starts empty`() {
        assertNull(SettingsStore(context).peerDeviceId)
    }

    @Test
    fun `theme index persists`() {
        val settings = SettingsStore(context)

        assertEquals(0, settings.themeIndex)
        settings.themeIndex = 3
        assertEquals(3, SettingsStore(context).themeIndex)
    }

    @Test
    fun `pending reset offset only applies after its effective time`() {
        val settings = SettingsStore(context)
        settings.resetOffsetMinutes = 0
        settings.pendingResetOffsetMinutes = 480
        settings.pendingResetOffsetEffectiveFromMillis = 1_000_000L

        assertEquals(0, settings.effectiveResetOffsetMinutes(999_999L))
        assertEquals(480, settings.effectiveResetOffsetMinutes(1_000_000L))

        // 生效后待生效值应当被清空
        assertNull(settings.pendingResetOffsetMinutes)
        assertNull(settings.pendingResetOffsetEffectiveFromMillis)
        assertEquals(480, settings.resetOffsetMinutes)
    }

    @Test
    fun `no pending offset means current value is used`() {
        val settings = SettingsStore(context)
        settings.resetOffsetMinutes = 120

        assertEquals(120, settings.effectiveResetOffsetMinutes(System.currentTimeMillis()))
    }

    @Test
    fun `clearing the pending offset keeps the current one`() {
        val settings = SettingsStore(context)
        settings.resetOffsetMinutes = 480
        settings.pendingResetOffsetMinutes = 600
        settings.pendingResetOffsetEffectiveFromMillis = 1_000L

        settings.pendingResetOffsetMinutes = null
        settings.pendingResetOffsetEffectiveFromMillis = null

        assertEquals(480, settings.effectiveResetOffsetMinutes(2_000L))
        assertNull(settings.pendingResetOffsetMinutes)
    }

    @Test
    fun `reminder settings have sensible defaults`() {
        val settings = SettingsStore(context)

        assertEquals(true, settings.reminderEnabled)
        assertEquals(3, settings.reminderIntervalHours)
        assertEquals(23 * 60, settings.quietStartMinutes)
        assertEquals(8 * 60, settings.quietEndMinutes)
        assertNull(settings.nextReminderAtMillis)
    }

    @Test
    fun `reminder interval and quiet hours are clamped`() {
        val settings = SettingsStore(context)

        settings.reminderIntervalHours = 0
        assertEquals(1, settings.reminderIntervalHours)

        settings.reminderIntervalHours = 99
        assertEquals(12, settings.reminderIntervalHours)

        settings.quietStartMinutes = -1
        assertEquals(0, settings.quietStartMinutes)

        settings.quietEndMinutes = 2000
        assertEquals(1439, settings.quietEndMinutes)
    }
}
