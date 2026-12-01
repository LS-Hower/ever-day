package app.nanahower.everday.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.nanahower.everday.core.ArtImageV1

/**
 * 把 [ArtImageV1] 的像素数组变成可显示的图片。
 *
 * 规范要求两台设备对同一天生成**逐像素一致**的图片，因此这里固定用
 * [CANONICAL_SIZE] 生成，显示时由 Compose 自行缩放——绝不能按屏幕尺寸生成，
 * 否则不同机型的图片会不同。
 */
object ArtImageRenderer {

    const val CANONICAL_SIZE = ArtImageV1.DEFAULT_SIZE

    private const val CACHE_ENTRIES = 3

    private val cache = object : LruCache<Long, Bitmap>(
        CACHE_ENTRIES * CANONICAL_SIZE * CANONICAL_SIZE * 4 / 1024,
    ) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount / 1024
    }

    /** 阻塞调用，必须在后台线程执行。 */
    fun render(seed: Long): ImageBitmap {
        cache.get(seed)?.let { return it.asImageBitmap() }

        val pixels = ArtImageV1.render(seed, CANONICAL_SIZE)
        val bitmap = Bitmap.createBitmap(pixels, CANONICAL_SIZE, CANONICAL_SIZE, Bitmap.Config.ARGB_8888)
        cache.put(seed, bitmap)
        return bitmap.asImageBitmap()
    }
}
