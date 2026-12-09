package app.nanahower.everday.image

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * 只读 HTTP 获取。抽成接口是为了让联网图源能在单元测试里用假数据跑通。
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
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "*/*")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching null
                connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }
}
