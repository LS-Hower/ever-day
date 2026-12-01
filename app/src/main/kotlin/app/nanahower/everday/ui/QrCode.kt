package app.nanahower.everday.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/**
 * 把配对身份编码成二维码。
 *
 * zxing 是纯 Java 实现，生成过程不联网、不依赖相机；显示与扫描分离，
 * 扫描由 zxing-android-embedded 的处理 Activity 负责。
 */
object QrCode {

    const val DEFAULT_SIZE = 640

    /** 阻塞调用，需在后台线程执行。 */
    fun render(text: String, sizePx: Int = DEFAULT_SIZE): ImageBitmap {
        val matrix = QRCodeWriter().encode(
            text,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            mapOf(
                // 留 4 个模块的空白边：屏幕上的一点缩放或裁切才不会伤到定位图案。
                EncodeHintType.MARGIN to 4,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            ),
        )

        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            for (x in 0 until sizePx) {
                pixels[y * sizePx + x] = if (matrix[x, y]) BLACK else WHITE
            }
        }

        val bitmap = Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
        return bitmap.asImageBitmap()
    }

    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
}
