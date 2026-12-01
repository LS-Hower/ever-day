package app.nanahower.everday.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import app.nanahower.everday.core.PairingIdentity
import app.nanahower.everday.core.PairingIdentityCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrDecoderTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val code = PairingIdentityCodec.encode(
        PairingIdentity(
            deviceId = "a3f9c1d2e7b4",
            appVersion = "0.1.0",
            createdAt = Instant.parse("2026-12-01T12:00:00Z"),
        ),
    )

    @Test
    fun `decodes a rendered pairing code`() {
        val bitmap = QrCode.render(code, 640).asAndroidBitmap()

        assertEquals(code, QrDecoder.decode(bitmap))
    }

    @Test
    fun `decodes from a png file like the gallery picker would`() {
        val file = File(context.cacheDir, "pairing.png")
        QrCode.render(code, 640).asAndroidBitmap()
            .compress(Bitmap.CompressFormat.PNG, 100, file.outputStream())

        val decoded = QrDecoder.decode(context, Uri.fromFile(file))

        assertEquals(code, decoded)
    }

    @Test
    fun `returns null when there is no code in the image`() {
        val blank = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)

        assertNull(QrDecoder.decode(blank))
    }
}
