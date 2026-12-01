package app.nanahower.everday.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakV1Test {

    private fun dates(vararg days: String) = days.map { LocalDate.parse(it) }

    @Test
    fun `consecutive check-ins increase by one`() {
        val checked = dates("2026-12-01", "2026-12-02", "2026-12-03")

        val history = StreakV1.history(checked)

        assertEquals(1, history[LocalDate.parse("2026-12-01")])
        assertEquals(2, history[LocalDate.parse("2026-12-02")])
        assertEquals(3, history[LocalDate.parse("2026-12-03")])
    }

    @Test
    fun `one missed day subtracts one`() {
        val checked = dates("2026-12-01", "2026-12-02", "2026-12-04")

        val history = StreakV1.history(checked)

        assertEquals(2, history[LocalDate.parse("2026-12-02")])
        assertEquals(1, history[LocalDate.parse("2026-12-03")])
        assertEquals(2, history[LocalDate.parse("2026-12-04")])
    }

    @Test
    fun `two missed days subtract one then two`() {
        val checked = dates("2026-12-01", "2026-12-02", "2026-12-05")

        val history = StreakV1.history(checked)

        assertEquals(1, history[LocalDate.parse("2026-12-03")])
        assertEquals(0, history[LocalDate.parse("2026-12-04")])
        assertEquals(1, history[LocalDate.parse("2026-12-05")])
    }

    @Test
    fun `long gap clamps at zero`() {
        val checked = dates("2026-12-01")

        val history = StreakV1.history(checked)

        assertEquals(1, history[LocalDate.parse("2026-12-01")])
        assertEquals(0, StreakV1.valueAt(checked, LocalDate.parse("2026-12-02")))
        assertEquals(0, StreakV1.valueAt(checked, LocalDate.parse("2026-12-31")))
    }

    @Test
    fun `ten missed days clear a ten day streak`() {
        val streakDays = (1..10).map { "2026-11-%02d".format(it) }
        val checked = streakDays.map { LocalDate.parse(it) }

        val valueOnLastDay = StreakV1.valueAt(checked, LocalDate.parse("2026-11-10"))
        val valueAfterTenMisses = StreakV1.valueAt(checked, LocalDate.parse("2026-11-20"))

        assertEquals(10, valueOnLastDay)
        assertEquals(0, valueAfterTenMisses)
    }

    @Test
    fun `restart after decay continues from one`() {
        val checked = dates("2026-12-01", "2026-12-02", "2026-12-05")

        val history = StreakV1.history(checked)

        assertEquals(0, history[LocalDate.parse("2026-12-04")])
        assertEquals(1, history[LocalDate.parse("2026-12-05")])
    }

    @Test
    fun `value before first record is zero`() {
        val checked = dates("2026-12-10")

        assertEquals(0, StreakV1.valueAt(checked, LocalDate.parse("2026-12-01")))
    }

    @Test
    fun `empty history is handled`() {
        assertEquals(emptyMap<LocalDate, Int>(), StreakV1.history(emptyList()))
        assertEquals(0, StreakV1.valueAt(emptyList(), LocalDate.parse("2026-12-01")))
    }

    @Test
    fun `decay does not overflow on very long gaps`() {
        val checked = dates("2020-01-01")

        assertEquals(0, StreakV1.valueAt(checked, LocalDate.parse("2020-01-03")))
        assertEquals(0, StreakV1.valueAt(checked, LocalDate.parse("2020-02-01")))
    }
}
