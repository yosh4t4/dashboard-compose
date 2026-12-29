package local.dashboard.data

import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import local.dashboard.domain.TrashDays
import org.json.JSONArray
import org.json.JSONObject

data class Place(val name: String, val lat: Double, val lon: Double)

data class Settings(
    val place: Place = Place("東京", 35.69, 139.69),
    val calendarUrls: List<String> = emptyList(),
    val trash: TrashDays = TrashDays(),
    val nightStart: LocalTime = LocalTime.of(23, 0),
    val nightEnd: LocalTime = LocalTime.of(6, 0),
) {
    /** Never prints the calendar addresses, so they cannot end up in a log. */
    override fun toString() = "Settings(${calendarUrls.size} calendars)"
}

class SettingsRepository(private val store: Store) {
    private val state = MutableStateFlow(store.read(FILE)?.let { runCatching { decode(it.decodeToString()) }.getOrNull() } ?: Settings())
    val settings: StateFlow<Settings> = state.asStateFlow()

    fun save(settings: Settings) {
        store.write(FILE, encode(settings).encodeToByteArray())
        state.value = settings
    }

    private companion object {
        const val FILE = "settings.json"

        fun encode(s: Settings): String = JSONObject()
            .put("place", JSONObject().put("name", s.place.name).put("lat", s.place.lat).put("lon", s.place.lon))
            .put("urls", JSONArray(s.calendarUrls))
            .put("burn", JSONArray(s.trash.burn.map { it.value }))
            .put("nonBurnWeeks", JSONArray(s.trash.nonBurnWeeks.toList()))
            .put("nonBurnDay", s.trash.nonBurnDay.value)
            .put("nightStart", s.nightStart.toString()).put("nightEnd", s.nightEnd.toString()).toString()

        fun decode(text: String): Settings = JSONObject(text).run {
            fun ints(key: String) = getJSONArray(key).let { a -> List(a.length(), a::getInt) }
            Settings(
                place = getJSONObject("place").run { Place(getString("name"), getDouble("lat"), getDouble("lon")) },
                calendarUrls = getJSONArray("urls").let { a -> List(a.length(), a::getString) },
                trash = TrashDays(ints("burn").map(DayOfWeek::of).toSet(), ints("nonBurnWeeks").toSet(), DayOfWeek.of(getInt("nonBurnDay"))),
                nightStart = LocalTime.parse(getString("nightStart")), nightEnd = LocalTime.parse(getString("nightEnd")),
            )
        }
    }
}
