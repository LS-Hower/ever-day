package app.nanahower.everday.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

/**
 * 从图片里识别二维码（相册导入配对码）。
 *
 * 截图和相机画面差别很大：QR 可能只占画面一小块、带有界面元素、边缘被缩放模糊。
 * 所以这里不指望一次成功，而是按几种常见的二值化与尺度组合逐个尝试。
 */
object QrDecoder {

    private const val MAX_DIMENSION = 2000
    private const val RETRY_DOWNSCALE_THRESHOLD = 900

    private val HINTS: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    fun decode(bitmap: Bitmap): String? {
        if (bitmap.width <= 0 || bitmap.height <= 0) return null

        decodeOnce(bitmap, invert = false, globalHistogram = false)?.let { return it }
        decodeOnce(bitmap, invert = false, globalHistogram = true)?.let { return it }
        // 深色模式下的截图可能把 QR 变成亮模块、暗背景。
        decodeOnce(bitmap, invert = true, globalHistogram = false)?.let { return it }

        // 图片太大时缩小一点再试：手机截图里 QR 常常只占几百像素。
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide > RETRY_DOWNSCALE_THRESHOLD) {
            val scale = RETRY_DOWNSCALE_THRESHOLD.toFloat() / longSide
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true,
            )
            try {
                decodeOnce(scaled, invert = false, globalHistogram = false)?.let { return it }
                decodeOnce(scaled, invert = false, globalHistogram = true)?.let { return it }
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
        }

        return null
    }

    /** 阻塞调用，需在后台线程执行。 */
    fun decode(context: Context, uri: Uri): String? {
        // 只打开一次流：部分内容提供方（云相册等）不允许重复打开同一个 URI。
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_DIMENSION || bounds.outHeight / sampleSize > MAX_DIMENSION) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        return try {
            decode(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeOnce(bitmap: Bitmap, invert: Boolean, globalHistogram: Boolean): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        if (invert) {
            for (index in pixels.indices) {
                pixels[index] = pixels[index] xor 0x00FFFFFF
            }
        }

        val source = RGBLuminanceSource(width, height, pixels)
        val binarizer = if (globalHistogram) GlobalHistogramBinarizer(source) else HybridBinarizer(source)
        return runCatching { MultiFormatReader().decode(BinaryBitmap(binarizer), HINTS).text }.getOrNull()
    }
}
