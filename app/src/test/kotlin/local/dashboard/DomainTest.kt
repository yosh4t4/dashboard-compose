package local.dashboard

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import local.dashboard.domain.Ics
import local.dashboard.domain.TrashDays
import local.dashboard.domain.breedName
import local.dashboard.domain.holidayName
import local.dashboard.domain.isDayOff
import local.dashboard.domain.on
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    @Before fun zone() = TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))

    private fun at(s: String) = LocalDateTime.parse(s).atZone(ZoneId.of("Asia/Tokyo")).toInstant().toEpochMilli()
    private fun cal(vararg events: String) = "BEGIN:VCALENDAR\r\n" + events.joinToString("") { "BEGIN:VEVENT\r\n" + it.replace("\n", "\r\n") + "\r\nEND:VEVENT\r\n" } + "END:VCALENDAR"
    private fun run(c: String, from: String, to: String) = Ics.expand(Ics.parse(c), at(from), at(to))
        .map { java.time.Instant.ofEpochMilli(it.start).atZone(ZoneId.of("Asia/Tokyo")).toLocalDateTime().toString() }

    @Test fun `same answers as the WebView version`() {
        val cases = JSONArray(javaClass.getResource("/ics-golden.json")!!.readText())
        val wrong = (0 until cases.length()).map(cases::getJSONObject).mapNotNull { c ->
            val got = Ics.expand(Ics.parse(c.getString("ics")), c.getLong("from"), c.getLong("to")).map { "${it.start}|${it.end}|${it.allDay}|${it.title}" }
            val want = c.getJSONArray("want").let { a -> List(a.length(), a::getString) }
            if (got == want) null else "${c.getString("ics")}\nwant-got ${want - got.toSet()}\ngot-want ${got - want.toSet()}"
        }
        assertEquals(wrong.take(3).joinToString("\n\n"), 0, wrong.size)
    }

    @Test fun `text, folding, alarms and zones`() {
        val c = cal("UID:1\nSUMMARY:会議\\, 長\n い\nDTSTART:20261228T010000Z\nDTEND:20261228T020000Z\nBEGIN:VALARM\nSUMMARY:x\nEND:VALARM", "UID:2\nDTSTART;TZID=America/New_York:20260701T090000\nDURATION:PT1H")
        assertEquals("会議, 長い", Ics.parse(c)[0].title)
        assertEquals(listOf("2026-12-28T10:00"), run(c, "2026-12-28T00:00", "2026-12-29T00:00"))
        assertEquals(listOf("2026-07-01T22:00"), run(c, "2026-07-01T00:00", "2026-07-02T00:00"))
    }

    @Test fun `exception and moved instance`() {
        val c = cal("UID:1\nDTSTART;TZID=Asia/Tokyo:20261201T090000\nDTEND;TZID=Asia/Tokyo:20261201T100000\nRRULE:FREQ=WEEKLY;BYDAY=TU,TH\nEXDATE;TZID=Asia/Tokyo:20261203T090000", "UID:1\nRECURRENCE-ID;TZID=Asia/Tokyo:20261208T090000\nDTSTART;TZID=Asia/Tokyo:20261209T130000\nDURATION:PT1H")
        assertEquals(listOf("2026-12-01T09:00", "2026-12-09T13:00", "2026-12-10T09:00", "2026-12-15T09:00"), run(c, "2026-12-01T00:00", "2026-12-16T00:00"))
    }

    @Test fun `rejects a web page and skips cancelled`() {
        assertThrows(IllegalArgumentException::class.java) { Ics.parse("<html>") }
        assertEquals(emptyList<String>(), run(cal("UID:1\nSTATUS:CANCELLED\nDTSTART:20261228T010000Z"), "2026-12-01T00:00", "2027-01-01T00:00"))
    }

    @Test fun `holidays of 2026 and weekends`() {
        val names = generateSequence(LocalDate.of(2026, 1, 1)) { it.plusDays(1) }.takeWhile { it.year == 2026 }.mapNotNull { d -> holidayName(d)?.let { "${d.monthValue}/${d.dayOfMonth}$it" } }.joinToString(" ")
        assertEquals("1/1元日 1/12成人の日 2/11建国記念の日 2/23天皇誕生日 3/20春分の日 4/29昭和の日 5/3憲法記念日 5/4みどりの日 5/5こどもの日 5/6振替休日 7/20海の日 8/11山の日 9/21敬老の日 9/22国民の休日 9/23秋分の日 10/12スポーツの日 11/3文化の日 11/23勤労感謝の日", names)
        assertEquals(listOf(true, true, true, false), (1..4).map { isDayOff(LocalDate.of(2027, 1, it)) })
    }

    @Test fun `garbage days`() {
        val days = (1..8).map { TrashDays(setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), setOf(1), DayOfWeek.THURSDAY).on(LocalDate.of(2027, 1, it)) }
        assertEquals(listOf(null, null, null, "燃えるゴミ", null, null, "燃える・燃えないゴミ", null), days)
        assertTrue("nothing is set at first", (1..31).all { TrashDays().on(LocalDate.of(2027, 1, it)) == null })
        val other = TrashDays(burn = emptySet(), nonBurnWeeks = setOf(2, 4), nonBurnDay = FRIDAY)
        assertEquals(listOf(8, 22), (1..31).filter { other.on(LocalDate.of(2027, 1, it)) != null })
    }

    @Test fun `breed names`() {
        fun of(b: String) = breedName("https://images.dog.ceo/breeds/$b/n02113023_6140.jpg")
        assertEquals(listOf("レオンベルガー", "アフガンハウンド", "柴犬", "コーギー・ペンブローク", "Newbreed", "New Hound"), listOf("leonberg", "hound-afghan", "shiba", "pembroke", "newbreed", "hound-new").map(::of))
        assertEquals("", breedName("https://images.dog.ceo/other/1.jpg"))
    }
}
