package app.nanahower.everday.data

import android.content.Context
import app.nanahower.everday.core.Quote
import com.google.gson.JsonParser

/**
 * 内嵌的句子库。
 *
 * 资产由 `tools/build_quotes.py` 从一言的 sentences-bundle 生成：
 * `assets/quotes/v1.json` 是句子本体，`assets/quotes/manifest.json` 记录来源、
 * commit、条数与内容 hash。
 *
 * 读取是阻塞的，必须在线程池里调用；解析结果会缓存，进程内只解析一次。
 */
class QuoteRepository(private val context: Context) {

    data class Manifest(
        val version: Int,
        val count: Int,
        val sourceCommit: String,
        val bundleVersion: String,
        val license: String,
    )

    @Volatile
    private var cachedQuotes: List<Quote>? = null

    @Volatile
    private var cachedManifest: Manifest? = null

    fun quotes(): List<Quote> {
        cachedQuotes?.let { return it }

        val parsed = runCatching { parseQuotes() }.getOrElse { emptyList() }
        // 资产缺失或损坏时至少不要崩：退化成一句中性文案。
        val result = parsed.ifEmpty { listOf(Quote("把今天过成值得记住的一天。")) }
        cachedQuotes = result
        return result
    }

    fun manifest(): Manifest? {
        cachedManifest?.let { return it }
        val parsed = runCatching { parseManifest() }.getOrNull()
        cachedManifest = parsed
        return parsed
    }

    private fun parseQuotes(): List<Quote> {
        val root = context.assets.open(QUOTES_ASSET).use { stream ->
            JsonParser.parseString(stream.readBytes().toString(Charsets.UTF_8)).asJsonObject
        }
        val array = root.getAsJsonArray("quotes") ?: return emptyList()

        return array.mapNotNull { element ->
            val obj = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val text = obj.get("text")?.takeIf { it.isJsonPrimitive }?.asString ?: return@mapNotNull null
            if (text.isBlank()) return@mapNotNull null
            val from = obj.get("from")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.takeIf { it.isNotBlank() }
            Quote(text = text, from = from)
        }
    }

    private fun parseManifest(): Manifest? {
        val root = context.assets.open(MANIFEST_ASSET).use { stream ->
            JsonParser.parseString(stream.readBytes().toString(Charsets.UTF_8)).asJsonObject
        }
        return Manifest(
            version = root.get("version")?.asInt ?: 1,
            count = root.get("count")?.asInt ?: 0,
            sourceCommit = root.get("source_commit")?.asString ?: "",
            bundleVersion = root.get("bundle_version")?.asString ?: "",
            license = root.get("license")?.asString ?: "",
        )
    }

    private companion object {
        /**
         * 当前内嵌的数据集版本。
         *
         * v1 是 2026-12-15 的冻结快照（commit d0f43f2 / bundle v1.0.1422），保留在仓库中。
         * 之前的 v0 草稿已删除。以后更新句子库时新增 v2、改这里，并保留 v1。
         */
        const val DATASET = "v1"

        const val QUOTES_ASSET = "quotes/$DATASET.json"
        const val MANIFEST_ASSET = "quotes/manifest.json"
    }
}
