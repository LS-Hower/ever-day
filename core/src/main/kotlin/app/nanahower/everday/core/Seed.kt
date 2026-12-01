package app.nanahower.everday.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 每日图片与一句话的种子（需求 §5.1、规范说明见 docs/requirements.md）。
 *
 * 种子 = 与基准日相差的天数，基准日为 0，早于基准日为负数。
 * 负数按 64 位补码位模式参与哈希，等价于「按 64 位无符号解释」。
 */
object Seed {

    /** 2026-12-16，甲子日。仅作锚点，不参与种子计算。 */
    val BASE_DATE: LocalDate = LocalDate.of(2026, 12, 16)

    fun relativeDay(date: LocalDate): Long = ChronoUnit.DAYS.between(BASE_DATE, date)

    fun hash(seed: Long): Long = splitmix64(seed)

    private fun splitmix64(seed: Long): Long {
        var z = seed + GOLDEN
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    private const val GOLDEN: Long = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
    private const val MIX_1: Long = -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
    private const val MIX_2: Long = -0x6b2fb644ecceee15L // 0x94D049BB133111EB
}

/**
 * splitmix64 生成器：同一个种子必须得到完全相同的序列，禁止依赖时间或环境。
 */
class SplitMix64(private var state: Long) {

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextDouble(): Double = (nextLong() ushr 11) * DOUBLE_UNIT

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        return Math.floorMod(nextLong() ushr 1, bound.toLong()).toInt()
    }

    private companion object {
        const val DOUBLE_UNIT = 1.0 / (1L shl 53)
    }
}
