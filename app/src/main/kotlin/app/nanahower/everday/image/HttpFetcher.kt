package app.nanahower.everday.image

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 只读 HTTP 获取。抽成接口是为了让联网图源能在单元测试里用假数据跑通。
 *
 * 语义约定：**网络故障抛异常，只有“对方明确说没有”才返回 null**。
 * 这样界面才能区分“这一天没有图”和“网络不好、请重试”。
 */
interface HttpFetcher {
    suspend fun getText(url: String): String?
    suspend fun getBytes(url: String): ByteArray?
}

class HttpUrlFetcher(
    private val userAgent: String = "ever-day/1.0 (personal check-in app)",
) : HttpFetcher {

    override suspend fun getText(url: String): String? =
        getBytes(url)?.toString(Charsets.UTF_8)

    override suspend fun getBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept", "*/*")

            when (val code = connection.responseCode) {
                in 200..299 -> connection.inputStream.use { it.readBytes() }
                // 对方明确表示这一天没有东西：交给上层显示“无图”
                404, 410 -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
    }
}
