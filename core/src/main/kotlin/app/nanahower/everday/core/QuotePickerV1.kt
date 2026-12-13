package app.nanahower.everday.core

import java.time.LocalDate

/**
 * 一句话（需求 §5.2）。
 *
 * [from] 是出处，可能为空；数据来自一言的开源句子库。
 */
data class Quote(val text: String, val from: String? = null)

/**
 * 每日一句话 v1：从冻结的句子库里按种子抽取。
 *
 * 句子库是**内嵌的固定快照**（由 tools/build_quotes.py 生成），不在运行时联网，
 * 因此同一个种子永远得到同一句，两台设备也一致。
 */
object QuotePickerV1 {

    const val VERSION = 1

    fun pick(seed: Long, quotes: List<Quote>): Quote {
        require(quotes.isNotEmpty()) { "quotes must not be empty" }
        val index = Math.floorMod(Seed.hash(seed), quotes.size.toLong()).toInt()
        return quotes[index]
    }

    fun pickFor(date: LocalDate, quotes: List<Quote>): Quote =
        pick(Seed.relativeDay(date), quotes)
}
