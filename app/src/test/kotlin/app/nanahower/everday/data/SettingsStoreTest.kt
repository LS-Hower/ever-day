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
}
