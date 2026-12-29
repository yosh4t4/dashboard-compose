package local.dashboard.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Minimal iCalendar reader: single and recurring events, time zones, exceptions. */
object Ics {
    private const val DAY = 86_400_000L
    private val WEEKDAYS = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
    private val ALIAS = mapOf("Tokyo Standard Time" to "Asia/Tokyo")

    /** [wall] is the clock reading encoded as if it were UTC, [ms] the real instant. */
    class Time(val wall: Long, val tz: String?, val date: Boolean, val ms: Long)

    class Event(
        val uid: String, val title: String, val place: String, val start: Time, val end: Time?, val duration: Long,
        val cancelled: Boolean, val recurrenceId: Time?, val excluded: List<Time>, val rule: Map<String, String>?,
    )

    data class Occurrence(val start: Long, val end: Long, val allDay: Boolean, val title: String, val place: String)

    private val zones = java.util.concurrent.ConcurrentHashMap<String, ZoneId>()

    /** An unknown or missing zone means the device's own. */
    private fun zone(tz: String?): ZoneId = when (tz) {
        null -> ZoneId.systemDefault()
        "UTC" -> ZoneOffset.UTC
        else -> zones[tz] ?: runCatching { ZoneId.of(ALIAS[tz] ?: tz) }.getOrNull()?.also { zones[tz] = it } ?: ZoneId.systemDefault()
    }

    private fun toEpoch(wall: Long, tz: String?): Long =
        LocalDateTime.ofEpochSecond(Math.floorDiv(wall, 1000L), 0, ZoneOffset.UTC).atZone(zone(tz)).toInstant().toEpochMilli()

    private val TIME = Regex("""^(\d{4})(\d\d)(\d\d)(?:T(\d\d)(\d\d)(\d\d)?(Z)?)?""")

    private fun time(value: String, tzid: String?): Time? {
        val g = TIME.find(value.trim())?.groupValues ?: return null
        fun n(i: Int) = g[i].ifEmpty { "0" }.toLong()
        val day = LocalDate.of(n(1).toInt(), 1, 1).plusMonths(n(2) - 1).plusDays(n(3) - 1).toEpochDay()
        val wall = day * DAY + (n(4) * 3600 + n(5) * 60 + n(6)) * 1000
        val dateOnly = g[4].isEmpty()
        val tz = if (g[7].isNotEmpty()) "UTC" else if (dateOnly) null else tzid
        return Time(wall, tz, dateOnly, toEpoch(wall, tz))
    }

    private val DURATION = Regex("""^([+-])?P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""")

    private fun duration(value: String): Long {
        val g = DURATION.find(value)?.groupValues ?: return 0
        fun n(i: Int) = g[i].toLongOrNull() ?: 0
        val seconds = (n(2) * 7 + n(3)) * 86400 + n(4) * 3600 + n(5) * 60 + n(6)
        return seconds * if (g[1] == "-") -1000 else 1000
    }

    private val ESCAPE = Regex("""\\([nN,;\\])""")
    private fun text(s: String) = ESCAPE.replace(s) { if (it.groupValues[1].equals("n", true)) " " else it.groupValues[1] }.trim()

    private val FOLD = Regex("\r?\n[ \t]")
    private val NEWLINE = Regex("\r?\n")
    private val LINE = Regex("""^([A-Za-z0-9-]+)((?:;[^=:;]+=(?:"[^"]*"|[^;:]*))*):(.*)$""", RegexOption.DOT_MATCHES_ALL)
    private val PARAM = Regex(""";([^=:;]+)=("[^"]*"|[^;:]*)""")

    /** [source] keeps the UIDs of different calendars apart. */
    fun parse(src: String, source: String = ""): List<Event> {
        require("BEGIN:VCALENDAR" in src) { "カレンダー形式ではありません" }
        val out = mutableListOf<Event>()
        var fields: MutableMap<String, Pair<String, String?>>? = null // name to (value, TZID)
        var excluded = mutableListOf<Time>()
        var depth = 0
        for (line in FOLD.replace(src, "").split(NEWLINE)) {
            val (name, params, value) = LINE.find(line)?.destructured ?: continue
            val key = name.uppercase()
            val f = fields
            if (key == "BEGIN") {
                if (value == "VEVENT") { fields = mutableMapOf(); excluded = mutableListOf(); depth = 0 } else if (f != null) depth++
            } else if (key == "END") {
                if (value == "VEVENT") { if (f != null) event(f, excluded, source)?.let(out::add); fields = null } else if (f != null) depth--
            } else if (f != null && depth == 0) {
                val tz = PARAM.findAll(params).lastOrNull { it.groupValues[1].equals("TZID", true) }?.groupValues?.get(2)?.removeSurrounding("\"")
                if (key == "EXDATE") value.split(',').mapNotNullTo(excluded) { time(it, tz) } else f[key] = value to tz
            }
        }
        return out
    }

    private fun event(f: Map<String, Pair<String, String?>>, excluded: List<Time>, source: String): Event? {
        fun at(key: String) = f[key]?.let { (v, tz) -> time(v, tz) }
        return Event(
            uid = source + f["UID"]?.first.orEmpty(), title = text(f["SUMMARY"]?.first.orEmpty()), place = text(f["LOCATION"]?.first.orEmpty()),
            start = at("DTSTART") ?: return null, end = at("DTEND"), duration = f["DURATION"]?.let { duration(it.first) } ?: 0,
            cancelled = f["STATUS"]?.first == "CANCELLED", recurrenceId = at("RECURRENCE-ID"), excluded = excluded,
            rule = f["RRULE"]?.first?.split(';')?.associate { it.substringBefore('=').uppercase() to it.substringAfter('=', "") },
        )
    }

    private class ByDay(val nth: Int, val day: Int)

    private val BYDAY = Regex("""^([+-]?\d+)?([A-Z]{2})$""")
    private fun date(t: Long): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(t, DAY))
    private val LocalDate.sundayFirst get() = dayOfWeek.value % 7

    /** Whether the rule, for a series starting on day [s0], falls on a given day. */
    private fun matcher(r: Map<String, String>, s0: Long): (Long) -> Boolean {
        val s = date(s0)
        val interval = (r["INTERVAL"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
        fun list(key: String) = r[key]?.takeIf { it.isNotEmpty() }?.split(',').orEmpty()
        val byDay = list("BYDAY").mapNotNull { x -> BYDAY.find(x)?.groupValues?.let { ByDay(it[1].toIntOrNull() ?: 0, WEEKDAYS.indexOf(it[2])) } }
        val monthDays = list("BYMONTHDAY").mapNotNull(String::toIntOrNull)
        val months = list("BYMONTH").mapNotNull(String::toIntOrNull)
        val positions = list("BYSETPOS").mapNotNull(String::toIntOrNull)
        val weekStart = WEEKDAYS.indexOf(r["WKST"] ?: "MO")
        fun week(d: LocalDate) = Math.floorDiv(d.toEpochDay() - (d.sundayFirst - weekStart + 7) % 7, 7L)
        fun onWeekday(d: LocalDate) = byDay.any { it.day == d.sundayFirst }
        fun inSet(d: LocalDate): Boolean {
            val day = d.dayOfMonth
            val last = d.lengthOfMonth()
            if (monthDays.isNotEmpty() && day !in monthDays && day - last - 1 !in monthDays) return false
            if (byDay.isNotEmpty() && byDay.none { it.day == d.sundayFirst && (it.nth == 0 || it.nth == (day + 6) / 7 || it.nth == -((last - day + 7) / 7)) }) return false
            return monthDays.isNotEmpty() || byDay.isNotEmpty() || day == s.dayOfMonth
        }
        fun monthly(d: LocalDate): Boolean {
            if (!inSet(d)) return false
            if (positions.isEmpty()) return true
            val all = (1..d.lengthOfMonth()).filter { inSet(d.withDayOfMonth(it)) }
            val i = all.indexOf(d.dayOfMonth)
            return i + 1 in positions || i - all.size in positions
        }
        return fun(t: Long): Boolean {
            val d = date(t)
            val inMonth = months.isEmpty() || d.monthValue in months
            return when (r["FREQ"]) {
                "DAILY" -> inMonth && (d.toEpochDay() - s.toEpochDay()) % interval == 0L && (byDay.isEmpty() || onWeekday(d)) && (monthDays.isEmpty() || inSet(d))
                "WEEKLY" -> inMonth && (week(d) - week(s)) % interval == 0L && if (byDay.isEmpty()) d.dayOfWeek == s.dayOfWeek else onWeekday(d)
                "MONTHLY" -> inMonth && ((d.year - s.year) * 12 + d.monthValue - s.monthValue) % interval == 0 && monthly(d)
                "YEARLY" -> (d.year - s.year) % interval == 0 && (if (months.isEmpty()) d.monthValue == s.monthValue else inMonth) && monthly(d)
                else -> false
            }
        }
    }

    /** Occurrences that touch the time from [from] until [to], in order, all-day ones first. */
    fun expand(events: List<Event>, from: Long, to: Long): List<Occurrence> {
        val out = mutableListOf<Occurrence>()
        val moved = events.mapNotNullTo(HashSet()) { e -> e.recurrenceId?.let { e.uid to it.ms } }
        for (e in events) {
            if (e.cancelled) continue
            val s = e.start
            val length = when {
                e.end != null -> if (s.date) e.end.wall - s.wall else e.end.ms - s.ms
                e.duration != 0L -> e.duration
                else -> if (s.date) DAY else 0
            }
            fun add(wall: Long, ms: Long) {
                val end = if (s.date) toEpoch(wall + length, null) else ms + length
                if (ms < to && (end > from || (end == ms && ms >= from))) out += Occurrence(ms, end, s.date, e.title.ifEmpty { "（無題）" }, e.place)
            }
            val r = e.rule
            if (r == null || e.recurrenceId != null) { add(s.wall, s.ms); continue }
            val day0 = Math.floorDiv(s.wall, DAY) * DAY
            val clock = s.wall - day0
            val match = matcher(r, day0)
            val until = r["UNTIL"]?.let { time(it, s.tz) }?.let { if (it.date) toEpoch(it.wall + DAY, s.tz) - 1 else it.ms } ?: Long.MAX_VALUE
            val excluded = e.excluded.mapTo(HashSet()) { it.ms }
            var count = r["COUNT"]?.toLongOrNull()
            // Without a count there is no need to walk through the days before the asked time.
            var t = if (count == null) maxOf(day0, Math.floorDiv(from - length, DAY) * DAY - 2 * DAY) else day0
            while (t < to + 2 * DAY && (count == null || count > 0)) {
                if (t == day0 || match(t)) {
                    val ms = toEpoch(t + clock, s.tz)
                    if (ms > until) break
                    count = count?.minus(1)
                    if (ms !in excluded && (e.uid to ms) !in moved) add(t + clock, ms)
                }
                t += DAY
            }
        }
        return out.sortedWith(compareBy<Occurrence> { it.start }.thenByDescending { it.allDay })
    }
}
