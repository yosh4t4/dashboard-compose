package local.dashboard.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** Nothing is set at first. Burnable: the same weekdays every week. Non-burnable: a weekday in some weeks of each month. */
data class TrashDays(
    val burn: Set<DayOfWeek> = emptySet(),
    val nonBurnWeeks: Set<Int> = emptySet(),
    val nonBurnDay: DayOfWeek = DayOfWeek.MONDAY,
)

fun TrashDays.on(d: LocalDate): String? {
    val a = d.dayOfWeek in burn
    val b = d.dayOfWeek == nonBurnDay && d.weekInMonth in nonBurnWeeks
    return if (a && b) "燃える・燃えないゴミ" else if (a) "燃えるゴミ" else if (b) "燃えないゴミ" else null
}
