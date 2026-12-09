package app.nanahower.everday.image

import androidx.compose.ui.graphics.ImageBitmap
import com.google.gson.JsonParser
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 维基共享资源“每日图片”（Picture of the day）。
 *
 * 用 Wikimedia 的 featured feed，按日期取当天的条目，再下载其中的图片。
 * 与必应不同，它不限制多久以前，理论上任意历史日期都能取到。
 */
class WikimediaImageSource(
    private val cache: DailyImageCache,
    private val fetcher: HttpFetcher,
) : DailyImageSource {

    override val id: String = "wikimedia-daily"
    override val displayName: String = "维基共享资源每日图片"
    override val requiresNetwork: Boolean = true

    override fun cached(date: LocalDate): ImageBitmap? = cache.bitmapOrNull(date)

    override fun credit(date: LocalDate): String? = cache.readCredit(date)

    override suspend fun load(date: LocalDate): ImageBitmap? {
        cached(date)?.let { return it }
        if (date.isAfter(LocalDate.now())) return null

        val json = fetcher.getText(feedUrl(date)) ?: return null
        val imageUrl = parseImageUrl(json) ?: return null
        val bytes = fetcher.getBytes(imageUrl) ?: return null

        cache.writeBytes(date, bytes)
        parseCredit(json)?.let { cache.writeCredit(date, it) }
        return cache.bitmapOrNull(date)
    }

    companion object {
        private const val DATE_PATH = "yyyy/MM/dd"

        fun feedUrl(date: LocalDate): String {
            val path = date.format(DateTimeFormatter.ofPattern(DATE_PATH))
            return "https://api.wikimedia.org/feed/v1/wikipedia/en/featured/$path"
        }

        /**
         * 优先用 960px 的缩略图：原图常有 4000px 以上、好几 MB，
         * 而界面只需要约 1000px，没必要下载整张原图。
         */
        fun parseImageUrl(json: String): String? {
            val image = runCatching {
                JsonParser.parseString(json).asJsonObject.getAsJsonObject("image")
            }.getOrNull() ?: return null

            fun sourceOf(key: String): String? = image.get(key)
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("source")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.takeIf { it.isNotBlank() }

            return sourceOf("thumbnail") ?: sourceOf("image")
        }

        /**
         * 出处：作者 · 许可协议 · Wikimedia Commons。
         * 例如“Giles Laurent · CC BY-SA 4.0 · Wikimedia Commons”。
         */
        fun parseCredit(json: String): String? = runCatching {
            val image = JsonParser.parseString(json)
                .asJsonObject
                .getAsJsonObject("image")
                ?: return null

            fun text(field: String): String? = image.get(field)
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("text")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            val license = image.get("license")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("type")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            val parts = listOfNotNull(text("artist"), license)
            parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        }.getOrNull()
    }
}
