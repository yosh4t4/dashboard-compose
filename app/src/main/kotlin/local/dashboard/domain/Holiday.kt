package local.dashboard.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.floor

private val FIXED = mapOf(
    (1 to 1) to "元日", (2 to 11) to "建国記念の日", (2 to 23) to "天皇誕生日", (4 to 29) to "昭和の日",
    (5 to 3) to "憲法記念日", (5 to 4) to "みどりの日", (5 to 5) to "こどもの日", (8 to 11) to "山の日",
    (11 to 3) to "文化の日", (11 to 23) to "勤労感謝の日",
)
/** Month to (which Monday, name). */
private val MONDAYS = mapOf(1 to (2 to "成人の日"), 7 to (3 to "海の日"), 9 to (3 to "敬老の日"), 10 to (2 to "スポーツの日"))

/** Which one of its weekday in the month a day is: 1 for the first Wednesday, and so on. */
val LocalDate.weekInMonth get() = (dayOfMonth + 6) / 7

/** Good until 2099. */
private fun equinox(year: Int, base: Double) = floor(base + 0.242194 * (year - 1980)).toInt() - (year - 1980) / 4

private fun named(d: LocalDate): String? {
    MONDAYS[d.monthValue]?.let { (nth, name) -> if (d.dayOfWeek == DayOfWeek.MONDAY && d.weekInMonth == nth) return name }
    if (d.monthValue == 3 && d.dayOfMonth == equinox(d.year, 20.8431)) return "春分の日"
    if (d.monthValue == 9 && d.dayOfMonth == equinox(d.year, 23.2488)) return "秋分の日"
    return FIXED[d.monthValue to d.dayOfMonth]
}

/** Name of the Japanese national holiday, by the rules in force since 2022, or null on an ordinary day. */
fun holidayName(d: LocalDate): String? {
    named(d)?.let { return it }
    // A holiday on a Sunday moves to the next day that is not itself a holiday.
    var before = d.minusDays(1)
    while (named(before) != null) {
        if (before.dayOfWeek == DayOfWeek.SUNDAY) return "振替休日"
        before = before.minusDays(1)
    }
    return if (named(d.minusDays(1)) != null && named(d.plusDays(1)) != null) "国民の休日" else null
}

fun isDayOff(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY || holidayName(d) != null
