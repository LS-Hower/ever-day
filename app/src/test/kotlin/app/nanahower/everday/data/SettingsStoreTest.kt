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
    fun `theme index persists`() {
        val settings = SettingsStore(context)

        assertEquals(0, settings.themeIndex)
        settings.themeIndex = 3
        assertEquals(3, SettingsStore(context).themeIndex)
    }

    @Test
    fun `device id can be adopted from a backup`() {
        val settings = SettingsStore(context)
        val original = settings.deviceId

        assertEquals(true, settings.adoptDeviceId("olddevice001"))
        assertEquals("olddevice001", SettingsStore(context).deviceId)

        // 非法值被拒绝，且不会把手上的 id 弄坏
        assertEquals(false, settings.adoptDeviceId("BAD ID!"))
        assertEquals("olddevice001", settings.deviceId)
        assertEquals(true, original.isNotEmpty())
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
    fun `no pending offset means current value is used`() {
        val settings = SettingsStore(context)
        settings.resetOffsetMinutes = 120

        assertEquals(120, settings.effectiveResetOffsetMinutes(System.currentTimeMillis()))
    }
}
