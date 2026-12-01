package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

class PairingIdentityCodecTest {

    private val identity = PairingIdentity(
        deviceId = "a3f9c1d2e7b4",
        appVersion = "0.1.0",
        createdAt = Instant.parse("2026-12-01T12:00:00Z"),
    )

    @Test
    fun `encode then decode round trips`() {
        val decoded = PairingIdentityCodec.decode(PairingIdentityCodec.encode(identity))

        assertEquals(identity, decoded)
    }

    @Test
    fun `encoded text stays small enough for a comfortable qr code`() {
        val text = PairingIdentityCodec.encode(identity)

        // 140 字上下对应 QR 版本 6～7，仍然很容易扫；再长就该考虑换成短码了。
        assertEquals(true, text.length < 200)
        assertEquals(true, text.startsWith("{"))
    }

    @Test
    fun `rejects text that is not a pairing code`() {
        assertThrows(PairingFormatException::class.java) {
            PairingIdentityCodec.decode("https://example.com")
        }
    }

    @Test
    fun `rejects a foreign format`() {
        val foreign = """{"format":"everday-data-package","formatVersion":1,"deviceId":"a3f9c1d2e7b4"}"""

        assertThrows(PairingFormatException::class.java) {
            PairingIdentityCodec.decode(foreign)
        }
    }

    @Test
    fun `rejects a future version`() {
        val future = """{"format":"everday-identity","formatVersion":2,"deviceId":"a3f9c1d2e7b4"}"""

        assertThrows(PairingFormatException::class.java) {
            PairingIdentityCodec.decode(future)
        }
    }

    @Test
    fun `rejects an invalid device id`() {
        val bad = """{"format":"everday-identity","formatVersion":1,"deviceId":"AB"}"""

        assertThrows(PairingFormatException::class.java) {
            PairingIdentityCodec.decode(bad)
        }
    }

    @Test
    fun `tolerates missing optional fields`() {
        val minimal = """{"format":"everday-identity","formatVersion":1,"deviceId":"a3f9c1d2e7b4"}"""

        val decoded = PairingIdentityCodec.decode(minimal)

        assertEquals("a3f9c1d2e7b4", decoded.deviceId)
        assertEquals(Instant.EPOCH, decoded.createdAt)
    }
}
