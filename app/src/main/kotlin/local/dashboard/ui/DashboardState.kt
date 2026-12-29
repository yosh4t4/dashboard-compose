package local.dashboard.ui

import java.time.LocalDate
import java.time.LocalDateTime
import local.dashboard.data.Dog
import local.dashboard.domain.Ics
import local.dashboard.domain.Sky
import local.dashboard.domain.TrashDays
import local.dashboard.domain.holidayName
import local.dashboard.domain.isDayOff
import local.dashboard.domain.on
import java.time.ZoneId

/** Where the content of a part of the screen is. While there is something to show, updates stay silent. */
enum class Fetch { LOADING, READY, FAILED }

data class Note(val text: String = "", val bad: Boolean = false)

/** A date as the screen writes it: "12月29日" and "（火）", red on days off. */
data class DateLabel(val text: String, val weekday: String, val off: Boolean, val holiday: String?)

fun LocalDate.label() = DateLabel("${monthValue}月${dayOfMonth}日", "（${"月火水木金土日"[dayOfWeek.value - 1]}）", isDayOff(this), holidayName(this))

data class CurrentWeather(val temperature: String, val sky: Sky, val place: String)
data class DayWeather(val date: LocalDate, val today: Boolean, val label: DateLabel, val sky: Sky, val temperatures: String, val rain: String)
data class WeatherState(val current: CurrentWeather? = null, val days: List<DayWeather> = emptyList(), val fetch: Fetch = Fetch.LOADING)

data class EventItem(val time: String, val allDay: Boolean, val title: String, val place: String, val past: Boolean)
data class DayPlan(val prefix: String, val label: DateLabel, val trash: String?, val events: List<EventItem>)

/** [configured] is false until a calendar has been registered. Unless [fetch] is READY, events may be missing. */
data class PlanState(val configured: Boolean = true, val days: List<DayPlan> = emptyList(), val fetch: Fetch = Fetch.LOADING)

enum class DogStatus { IDLE, LOADING, FAILED }
data class DogState(val dog: Dog? = null, val status: DogStatus = DogStatus.LOADING)

/** The next seven days, including the empty ones. */
fun planDays(events: List<Ics.Event>, trash: TrashDays, now: LocalDateTime, zone: ZoneId, count: Int = 7): List<DayPlan> {
    fun LocalDateTime.ms() = atZone(zone).toInstant().toEpochMilli()
    fun clock(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).run { "%d:%02d".format(hour, minute) }
    val nowMs = now.ms()
    return List(count) { i ->
        val date = now.toLocalDate().plusDays(i.toLong())
        val from = date.atStartOfDay().ms()
        val to = date.plusDays(1).atStartOfDay().ms()
        val items = Ics.expand(events, from, to).map { e ->
            val whole = e.allDay || (e.start < from && e.end >= to)
            EventItem(
                time = if (whole) "終日" else if (e.start < from) "〜" + clock(e.end) else clock(e.start),
                allDay = whole, title = e.title, place = e.place, past = !e.allDay && e.end <= nowMs && e.start < nowMs,
            )
        }
        DayPlan(if (i == 0) "今日 " else if (i == 1) "明日 " else "", date.label(), trash.on(date), items)
    }
}
