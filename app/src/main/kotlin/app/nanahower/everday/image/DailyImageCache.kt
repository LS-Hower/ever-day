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
 * （必应只保留最近 8 天），这与“历史可回看”冲突。
 *
 * 因此这里自己做上限：超过 [maxBytes] 时按最后修改时间从旧到新删除，
 * 避免成年累月把存储吃满。
 */
class DailyImageCache(
    context: Context,
    sourceId: String,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
) {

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
            enforceLimit()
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
            enforceLimit()
        }
    }

    /** 当前缓存占用的字节数（含出处文件），便于测试与排障。 */
    fun totalBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    /** 从最旧的一天开始删，直到总量不超过上限。文件名形如 `yyyy-MM-dd`，按名字排序即按日期排序。 */
    private fun enforceLimit() {
        val files = dir.listFiles { file -> file.isFile }?.sortedBy { it.name } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return

        for (file in files) {
            if (total <= maxBytes) break
            val length = file.length()
            if (file.delete()) total -= length
        }
    }

    private fun fileFor(date: LocalDate): File = File(dir, "$date.img")

    private fun creditFileFor(date: LocalDate): File = File(dir, "$date.credit")

    companion object {
        /** 每个图源最多占 40 MB，按单张 300 KB 算约 130 天。 */
        const val DEFAULT_MAX_BYTES: Long = 40L * 1024 * 1024
        private const val MAX_DIMENSION = 1600
    }
}
