package local.dashboard.data

import java.net.URLEncoder
import java.time.Clock
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class DayForecast(val date: LocalDate, val code: Int, val max: Int, val min: Int, val rain: Int?)

/** [at] is when it was fetched. */
data class Forecast(val at: Long, val temperature: Int, val code: Int, val days: List<DayForecast>)

data class PlaceHit(val label: String, val place: Place)

/** Open-Meteo forecast, kept on the device for the time without a network. */
class WeatherRepository(private val http: Http, private val store: Store, private val clock: Clock) {
    private val Place.key get() = "$lat,$lon"

    /** The last forecast, if it is for this place. */
    suspend fun cached(place: Place): Forecast? = withContext(Dispatchers.IO) {
        runCatching {
            JSONObject(store.read(FILE)!!.decodeToString()).takeIf { it.getString("key") == place.key }?.let { parse(it.getJSONObject("data"), it.getLong("at")) }
        }.getOrNull()
    }

    suspend fun refresh(place: Place): Forecast {
        val text = http.text(
            "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}&current=temperature_2m,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=7",
        )
        return withContext(Dispatchers.IO) {
            val data = JSONObject(text)
            val now = clock.millis()
            parse(data, now).also { store.write(FILE, JSONObject().put("key", place.key).put("at", now).put("data", data).toString().encodeToByteArray()) }
        }
    }

    /**
     * The service finds "大阪市" but not "大阪", and for "横浜" only small places of that name elsewhere.
     * So Japanese names are also tried with each ending, and exact matches come first.
     */
    suspend fun search(name: String): List<PlaceHit> = coroutineScope {
        val endings = if (JAPANESE.containsMatchIn(name)) "都市区町村".toList() else emptyList()
        val typed = async { find(name) }
        val completed = endings.map { ending -> async { find(name + ending).filter { it.place.name == name + ending } } }
        (completed.awaitAll().flatten() + typed.await()).distinct().take(MAX_HITS)
    }

    private suspend fun find(name: String): List<PlaceHit> {
        val text = http.text("https://geocoding-api.open-meteo.com/v1/search?count=$MAX_HITS&language=ja&name=" + URLEncoder.encode(name, "UTF-8"))
        val hits = JSONObject(text).optJSONArray("results") ?: return emptyList()
        return List(hits.length()) { i ->
            hits.getJSONObject(i).run {
                val country = optString("country").takeIf { optString("country_code") != "JP" }
                PlaceHit(
                    listOfNotNull(getString("name"), optString("admin1"), country).filter { it.isNotEmpty() }.joinToString("・"),
                    Place(getString("name"), getDouble("latitude").short(), getDouble("longitude").short()),
                )
            }
        }
    }

    private fun Double.short() = (this * 100).roundToInt() / 100.0

    private fun parse(data: JSONObject, at: Long): Forecast {
        val now = data.getJSONObject("current")
        val daily = data.getJSONObject("daily")
        fun number(key: String, i: Int) = daily.getJSONArray(key).optDouble(i).takeUnless { it.isNaN() }?.roundToInt()
        val dates = daily.getJSONArray("time")
        return Forecast(at, now.getDouble("temperature_2m").roundToInt(), now.getInt("weather_code"), (0 until dates.length()).mapNotNull { i ->
            DayForecast(
                LocalDate.parse(dates.getString(i)), number("weather_code", i) ?: return@mapNotNull null,
                number("temperature_2m_max", i) ?: return@mapNotNull null, number("temperature_2m_min", i) ?: return@mapNotNull null,
                number("precipitation_probability_max", i),
            )
        })
    }

    private companion object {
        const val FILE = "weather.json"
        const val MAX_HITS = 6
        val JAPANESE = Regex("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}]")
    }
}
