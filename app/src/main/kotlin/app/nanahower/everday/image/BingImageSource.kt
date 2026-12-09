package app.nanahower.everday.image

import androidx.compose.ui.graphics.ImageBitmap
import com.google.gson.JsonParser
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 必应每日一图。
 *
 * 必应首页的图片接口按“距今几天”索引，只保留最近 8 天：
 * `idx=0` 是今天，`idx=7` 是 7 天前。更早的日期拿不到，返回 null。
 */
class BingImageSource(
    private val cache: DailyImageCache,
    private val fetcher: HttpFetcher,
    private val today: () -> LocalDate = { LocalDate.now() },
) : DailyImageSource {

    override val id: String = "bing-daily"
    override val displayName: String = "必应每日一图"
    override val requiresNetwork: Boolean = true

    override fun cached(date: LocalDate): ImageBitmap? = cache.bitmapOrNull(date)

    override fun credit(date: LocalDate): String? = cache.readCredit(date)

    override suspend fun load(date: LocalDate): ImageBitmap? {
        cached(date)?.let { return it }

        val daysAgo = ChronoUnit.DAYS.between(date, today()).toInt()
        if (daysAgo < 0 || daysAgo > MAX_DAYS_BACK) return null

        val json = fetcher.getText(apiUrl(daysAgo)) ?: return null
        val path = parseImagePath(json) ?: return null
        val bytes = fetcher.getBytes(BASE_URL + path) ?: return null

        cache.writeBytes(date, bytes)
        parseCredit(json)?.let { cache.writeCredit(date, it) }
        return cache.bitmapOrNull(date)
    }

    companion object {
        private const val BASE_URL = "https://www.bing.com"
        private const val MAX_DAYS_BACK = 7

        fun apiUrl(daysAgo: Int): String =
            "https://www.bing.com/HPImageArchive.aspx?format=js&idx=$daysAgo&n=1&mkt=zh-CN"

        /** 从接口返回里取出图片路径；优先用 `urlbase` 拼固定尺寸。 */
        fun parseImagePath(json: String): String? {
            val images = runCatching {
                JsonParser.parseString(json).asJsonObject.getAsJsonArray("images")
            }.getOrNull() ?: return null

            val first = images.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject ?: return null

            val base = first.get("urlbase")?.takeIf { it.isJsonPrimitive }?.asString
            if (!base.isNullOrBlank()) return "${base}_1920x1080.jpg"

            val url = first.get("url")?.takeIf { it.isJsonPrimitive }?.asString
            return url?.takeIf { it.isNotBlank() }
        }

        /** 必应自带的版权说明，例如“某某 (© someone/Getty Images)”。 */
        fun parseCredit(json: String): String? = runCatching {
            JsonParser.parseString(json)
                .asJsonObject
                .getAsJsonArray("images")
                ?.firstOrNull()
                ?.asJsonObject
                ?.get("copyright")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
}
