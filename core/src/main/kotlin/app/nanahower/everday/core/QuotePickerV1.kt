package app.nanahower.everday.core

import java.time.LocalDate

/**
 * 每日一句话 v1：从预置文案库按种子抽取（需求 §5.1）。
 *
 * 文案库本身按版本冻结；条数变化即代表新版本，因此这里只做“同版本内确定性抽取”。
 */
object QuotePickerV1 {

    const val VERSION = 1

    fun pick(seed: Long, quotes: List<String>): String {
        require(quotes.isNotEmpty()) { "quotes must not be empty" }
        val index = Math.floorMod(Seed.hash(seed), quotes.size.toLong()).toInt()
        return quotes[index]
    }

    fun pickFor(date: LocalDate, quotes: List<String>): String =
        pick(Seed.relativeDay(date), quotes)
}
