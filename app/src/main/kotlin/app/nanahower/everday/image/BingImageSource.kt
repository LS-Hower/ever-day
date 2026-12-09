package app.nanahower.everday.image

import androidx.compose.ui.graphics.ImageBitmap
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 必应每日一图。
 *
 * 必应**没有**按日期查询的接口，只有“最近 8 天的归档”（`idx=0..7`）。
 * 因此不能假设 `idx = 距今天数` 就一定对得上——跨时区或必应更新晚了都会差一天。
 * 做法是一次取回整段归档，再用每条记录的 `startdate` 精确匹配目标日期；
 * 匹配不到就认为这一天没有图，不做猜测。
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
        if (date.isAfter(today())) return null

        val json = fetcher.getText(ARCHIVE_URL) ?: return null

        // 历史日期严格按 startdate 匹配；今天允许退回最新一张，
        // 因为必应的归档常常比本地日期滞后一天（实测 12-09 时最新是 12-08）。
        val entry = parseEntryForDate(json, date)
            ?: (if (date == today()) parseNewest(json) else null)
            ?: return null

        val bytes = fetcher.getBytes(BASE_URL + entry.path) ?: return null

        cache.writeBytes(date, bytes)
        entry.credit?.let { cache.writeCredit(date, it) }
        return cache.bitmapOrNull(date)
    }

    data class Entry(val path: String, val credit: String?)

    companion object {
        private const val BASE_URL = "https://www.bing.com"
        private const val DATE_PATTERN = "yyyyMMdd"

        /** 一次取回 8 天归档，按日期在本地挑。 */
        const val ARCHIVE_URL: String =
            "https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=zh-CN"

        private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern(DATE_PATTERN)

        /** 在归档里找 `startdate == date` 的那一条。 */
        fun parseEntryForDate(json: String, date: LocalDate): Entry? {
            val images = runCatching {
                JsonParser.parseString(json).asJsonObject.getAsJsonArray("images")
            }.getOrNull() ?: return null

            val wanted = date.format(DATE)

            return images.firstOrNull { element ->
                element.isJsonObject && element.asJsonObject.startDate() == wanted
            }?.asJsonObject?.let { obj ->
                val path = imagePath(obj) ?: return null
                Entry(path = path, credit = obj.credit())
            }
        }

        /** 归档里的第一张（必应当前展示的那张）。 */
        fun parseNewest(json: String): Entry? {
            val images = runCatching {
                JsonParser.parseString(json).asJsonObject.getAsJsonArray("images")
            }.getOrNull() ?: return null

            val first = images.firstOrNull { it.isJsonObject }?.asJsonObject ?: return null
            val path = imagePath(first) ?: return null
            return Entry(path = path, credit = first.credit())
        }

        private fun JsonObject.startDate(): String? =
            get("startdate")?.takeIf { it.isJsonPrimitive }?.asString

        private fun JsonObject.credit(): String? =
            get("copyright")?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() }

        /** 优先用 `urlbase` 拼固定尺寸；没有就退回 `url`。 */
        private fun imagePath(obj: JsonObject): String? {
            val base = obj.get("urlbase")?.takeIf { it.isJsonPrimitive }?.asString
            if (!base.isNullOrBlank()) return "${base}_1920x1080.jpg"

            return obj.get("url")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
        }

        /** 仅供测试与排障：把归档里的日期列出来。 */
        fun archivedDates(json: String): List<String> = runCatching {
            JsonParser.parseString(json).asJsonObject.getAsJsonArray("images")
                .mapNotNull { (it as? JsonObject)?.startDate() }
        }.getOrElse { emptyList() }
    }
}
