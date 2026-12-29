package local.dashboard

import java.io.IOException
import java.nio.file.Files
import java.time.DayOfWeek
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import local.dashboard.data.CalendarRepository
import local.dashboard.data.DogRepository
import local.dashboard.data.Http
import local.dashboard.data.Settings
import local.dashboard.data.SettingsRepository
import local.dashboard.data.Store
import local.dashboard.data.WeatherRepository
import local.dashboard.ui.DashboardViewModel
import local.dashboard.ui.DogStatus
import local.dashboard.ui.Fetch
import local.dashboard.ui.SettingsViewModel
import local.dashboard.ui.isNight
import local.dashboard.domain.TrashDays
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
    private val folder = Files.createTempDirectory("dashboard").toFile()
    private val dispatcher = StandardTestDispatcher()
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val calendarUrl = "https://calendar.example/secret-address/basic.ics"
    private var start = Instant.parse("2027-01-06T03:00:00Z") // 12:00 in Tokyo, a Wednesday
    private var offline = false
    private var gate: CompletableDeferred<Unit>? = null // holds every answer back
    private val requests: MutableList<String> = mutableListOf<String>()

    private val clock: Clock = object : Clock() {
        override fun getZone(): ZoneId = tokyo
        override fun withZone(z: ZoneId): Clock = this
        override fun instant(): Instant = start.plusMillis(dispatcher.scheduler.currentTime)
    }
    private val http: Http = Http { url ->
        requests += url
        gate?.await()
        if (offline) throw IOException("cannot reach $url")
        when {
            "geocoding" in url -> """{"results":[{"name":"横浜市","admin1":"神奈川県","country":"日本","country_code":"JP","latitude":35.44778,"longitude":139.6425}]}"""
            "//api.open-meteo" in url -> """{"current":{"temperature_2m":10.4,"weather_code":2},"daily":{"time":["2027-01-06","2027-01-07"],"weather_code":[2,61],"temperature_2m_max":[11.6,9],"temperature_2m_min":[-0.4,2],"precipitation_probability_max":[0,null]}}"""
            "dog.ceo/api" in url -> """{"message":"https://images.dog.ceo/breeds/shiba/${requests.size}.jpg"}"""
            "images.dog.ceo" in url -> "photo"
            else -> "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nUID:1\r\nSUMMARY:買い物\r\nLOCATION:駅前\r\nDTSTART;TZID=Asia/Tokyo:20270106T100000\r\nDTEND;TZID=Asia/Tokyo:20270106T110000\r\nEND:VEVENT\r\nEND:VCALENDAR"
        }.encodeToByteArray()
    }
    private val settings by lazy { SettingsRepository(Store(folder)) }
    private fun weather() = WeatherRepository(http, Store(folder.resolve("w")), clock)
    private fun model() = DashboardViewModel(settings, weather(), CalendarRepository(http, Store(folder.resolve("c"))), DogRepository(http, Store(folder.resolve("d")), clock) { null }, clock, dispatcher)

    @Before fun before() { TimeZone.setDefault(TimeZone.getTimeZone(tokyo)); Dispatchers.setMain(dispatcher) }
    @After fun after() { Dispatchers.resetMain(); folder.deleteRecursively() }

    /** Real file access happens on other threads, so let both the virtual and the real time pass. */
    private fun TestScope.pass(ms: Long = 0) {
        testScheduler.advanceTimeBy(ms)
        repeat(40) { testScheduler.runCurrent(); Thread.sleep(3) }
        testScheduler.runCurrent()
    }
    private fun count(part: String) = requests.count { part in it }

    @Test fun `shows weather, events, garbage and the dog`() = runTest(dispatcher) {
        settings.save(Settings(calendarUrls = listOf(calendarUrl), trash = TrashDays(burn = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))))
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        assertEquals("10°", vm.weather.value.current!!.temperature)
        assertEquals(listOf("12° / 0° 雨 0%", "9° / 2° 雨 –%"), vm.weather.value.days.map { "${it.temperatures} ${it.rain}" })
        assertEquals("天気 12:00 更新・Open-Meteo", vm.weatherNote.value.text)
        val today = vm.plan.value.days[0]
        assertEquals(7, vm.plan.value.days.size)
        assertEquals("燃えるゴミ", today.trash)
        assertEquals("10:00 買い物 駅前 true", today.events.single().run { "$time $title $place $past" })
        assertEquals("柴犬", vm.dog.value.dog!!.breed)
        screen.cancel()
    }

    @Test fun `refreshes on schedule and sooner after a failure`() = runTest(dispatcher) {
        settings.save(Settings(calendarUrls = listOf(calendarUrl)))
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        assertEquals(listOf(1, 1, 1), listOf("//api.open-meteo", "calendar.example", "dog.ceo/api").map(::count))
        pass(15 * 60_000L); assertEquals(listOf(1, 2, 1), listOf("//api.open-meteo", "calendar.example", "dog.ceo/api").map(::count))
        offline = true
        pass(15 * 60_000L); assertTrue(vm.weatherNote.value.bad)
        assertEquals("天気を更新できません：取得に失敗しました（12:00 の情報）", vm.weatherNote.value.text)
        assertFalse("secret" in vm.calendarNote.value.text)
        assertEquals("the last events stay", 1, vm.plan.value.days[0].events.size)
        offline = false
        // Ends inside 12:32, so the time is the same however late the other threads answer.
        pass(150_000L); assertEquals("天気 12:32 更新・Open-Meteo", vm.weatherNote.value.text)
        screen.cancel()
    }

    @Test fun `the first start is loading, not empty`() = runTest(dispatcher) {
        settings.save(Settings(calendarUrls = listOf(calendarUrl)))
        val answers = CompletableDeferred<Unit>().also { gate = it }
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        fun fetches() = listOf(vm.weather.value.fetch, vm.plan.value.fetch, vm.dog.value.status)
        assertEquals(listOf(Fetch.LOADING, Fetch.LOADING, DogStatus.LOADING), fetches())
        answers.complete(Unit); pass(1000)
        assertEquals(listOf(Fetch.READY, Fetch.READY, DogStatus.IDLE), fetches())
        gate = CompletableDeferred(); pass(15 * 60_000L)
        assertEquals("updates stay silent", listOf(Fetch.READY, Fetch.READY, DogStatus.IDLE), fetches())
        settings.save(Settings(calendarUrls = listOf(calendarUrl, "https://calendar.example/new.ics"))); pass(1000)
        assertEquals("a calendar that was never read", Fetch.LOADING, vm.plan.value.fetch)
        assertEquals("the known events stay", 1, vm.plan.value.days[0].events.size)
        gate!!.complete(Unit); screen.cancel()
    }

    @Test fun `a failed first start says so and recovers`() = runTest(dispatcher) {
        settings.save(Settings(calendarUrls = listOf(calendarUrl))); offline = true
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        fun fetches() = listOf(vm.weather.value.fetch, vm.plan.value.fetch, vm.dog.value.status)
        assertEquals(listOf(Fetch.FAILED, Fetch.FAILED, DogStatus.FAILED), fetches())
        pass(10_000); assertEquals("the message stays until the next try", DogStatus.FAILED, vm.dog.value.status)
        offline = false; vm.onTouch(); vm.onDogTap(); pass(1000)
        assertEquals("a tap tries again", DogStatus.IDLE, vm.dog.value.status)
        pass(2 * 60_000L); assertEquals(listOf(Fetch.READY, Fetch.READY, DogStatus.IDLE), fetches())
        screen.cancel()
    }

    @Test fun `starts offline with what was saved`() = runTest(dispatcher) {
        settings.save(Settings(calendarUrls = listOf(calendarUrl)))
        val first = backgroundScope.launch { model().run() }; pass(1000); first.cancel()
        offline = true; start = start.plusSeconds(4 * 3600)
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        assertNull("old current weather is hidden", vm.weather.value.current)
        assertEquals(2, vm.weather.value.days.size)
        assertEquals(1, vm.plan.value.days[0].events.size)
        assertEquals("柴犬", vm.dog.value.dog!!.breed)
        screen.cancel()
    }

    @Test fun `a tap changes the dog, repeated taps ask once`() = runTest(dispatcher) {
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        val before = vm.dog.value.dog
        repeat(5) { vm.onTouch(); vm.onDogTap() }; pass(500)
        assertEquals(2, count("dog.ceo/api")); assertTrue(before !== vm.dog.value.dog)
        offline = true; val kept = vm.dog.value.dog
        vm.onTouch(); vm.onDogTap(); pass(500)
        assertEquals(DogStatus.FAILED, vm.dog.value.status); assertTrue(kept === vm.dog.value.dog)
        pass(3100); assertEquals(DogStatus.IDLE, vm.dog.value.status)
        screen.cancel()
    }

    @Test fun `at night the first tap only brightens the screen`() = runTest(dispatcher) {
        start = Instant.parse("2027-01-06T15:00:00Z") // midnight
        val vm = model(); val screen = backgroundScope.launch { vm.run() }; pass(1000)
        assertTrue(vm.night.value)
        vm.onTouch(); vm.onDogTap(); pass(500)
        assertFalse(vm.night.value); assertEquals(1, count("dog.ceo/api"))
        vm.onTouch(); vm.onDogTap(); pass(500)
        assertEquals(2, count("dog.ceo/api"))
        pass(32_000); assertTrue(vm.night.value)
        screen.cancel()
    }

    @Test fun `night hours`() {
        fun at(h: Int, a: Int, b: Int) = isNight(LocalTime.of(h, 0), LocalTime.of(a, 0), LocalTime.of(b, 0))
        assertEquals(listOf(true, true, false, false, true, false), listOf(at(23, 23, 6), at(5, 23, 6), at(6, 23, 6), at(12, 0, 0), at(1, 0, 6), at(6, 0, 6)))
    }

    @Test fun `places are found without their ending`() = runTest(dispatcher) {
        fun place(name: String, area: String, lat: Double) = """{"name":"$name","admin1":"$area","country_code":"JP","latitude":$lat,"longitude":139.0}"""
        val known = mapOf(
            "東京都" to place("東京都", "東京都", 35.69), "横浜" to place("横浜", "青森県", 41.08),
            "横浜市" to place("横浜市", "神奈川県", 35.43) + "," + place("横浜市児童遊園地", "神奈川県", 35.44),
            "名古屋" to place("名古屋市", "愛知県", 35.18), "名古屋市" to place("名古屋市", "愛知県", 35.18),
        )
        val asked = mutableListOf<String>()
        val places = WeatherRepository({ url ->
            val name = java.net.URLDecoder.decode(url.substringAfter("&name="), "UTF-8").also { asked += it }
            (known[name]?.let { """{"results":[$it]}""" } ?: "{}").encodeToByteArray()
        }, Store(folder.resolve("p")), clock)
        suspend fun labels(name: String) = places.search(name).map { it.label }
        assertEquals(listOf("東京都・東京都"), labels("東京"))
        assertEquals("the city comes first", listOf("横浜市・神奈川県", "横浜・青森県"), labels("横浜"))
        assertEquals("no doubles", listOf("名古屋市・愛知県"), labels("名古屋"))
        assertEquals(emptyList<String>(), labels("どこにもない"))
        asked.clear(); labels("Paris"); assertEquals("only Japanese names get endings", listOf("Paris"), asked)
    }

    @Test fun `settings are checked, saved and read again`() = runTest(dispatcher) {
        val vm = SettingsViewModel(settings, weather())
        vm.setUrls("ftp://x"); assertFalse(vm.save()); assertTrue(vm.draft.value.message.isNotEmpty())
        gate = CompletableDeferred(); vm.setCity("横浜"); vm.search(); pass(); assertTrue(vm.draft.value.searching)
        gate!!.complete(Unit); pass(); assertFalse(vm.draft.value.searching)
        vm.pick(vm.draft.value.hits.single()); assertEquals("横浜市・神奈川県 を選びました", vm.draft.value.message)
        vm.setUrls("webcal://calendar.example/a.ics\n$calendarUrl"); vm.toggleBurn(java.time.DayOfWeek.WEDNESDAY); assertTrue(vm.save())
        val read = SettingsRepository(Store(folder)).settings.value
        assertEquals(settings.settings.value, read)
        assertEquals("https://calendar.example/a.ics", read.calendarUrls[0]); assertEquals("横浜市", read.place.name); assertEquals(35.45, read.place.lat, 0.0)
        assertFalse("secret" in read.toString() || "secret" in vm.draft.value.toString())
    }
}
