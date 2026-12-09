package app.nanahower.everday.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.time.LocalDate

/**
 * 联网图源的本地缓存：`filesDir/daily-images/<图源 id>/<yyyy-MM-dd>.img`。
 *
 * 放在 filesDir 而不是 cacheDir：一旦系统清理缓存，历史日期的图片就再也拿不回来
 * （必应只保留最近 8 天），这与“历史可回看”冲突。代价是文件会一直增长，
 * 单张约 200–400 KB。
 */
class DailyImageCache(context: Context, sourceId: String) {

    private val dir = File(context.filesDir, "daily-images/$sourceId")

    fun readBytes(date: LocalDate): ByteArray? {
        val file = fileFor(date)
        if (!file.isFile) return null
        return runCatching { file.readBytes() }.getOrNull()
    }

    fun writeBytes(date: LocalDate, bytes: ByteArray) {
        runCatching {
            dir.mkdirs()
            fileFor(date).writeBytes(bytes)
        }
    }

    /** 解码到最长边不超过 [MAX_DIMENSION]，避免把原图整张读进内存。 */
    fun readBitmap(date: LocalDate): Bitmap? {
        val file = fileFor(date)
        if (!file.isFile) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_DIMENSION || bounds.outHeight / sampleSize > MAX_DIMENSION) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    }

    fun isCached(date: LocalDate): Boolean = fileFor(date).isFile

    /** 图片出处（版权/作者），与图片一起缓存，离线也能标注。 */
    fun readCredit(date: LocalDate): String? {
        val file = creditFileFor(date)
        if (!file.isFile) return null
        return runCatching { file.readText().trim().takeIf { it.isNotEmpty() } }.getOrNull()
    }

    fun writeCredit(date: LocalDate, credit: String) {
        if (credit.isBlank()) return
        runCatching {
            dir.mkdirs()
            creditFileFor(date).writeText(credit)
        }
    }

    private fun fileFor(date: LocalDate): File = File(dir, "$date.img")

    private fun creditFileFor(date: LocalDate): File = File(dir, "$date.credit")

    private companion object {
        const val MAX_DIMENSION = 1600
    }
}
