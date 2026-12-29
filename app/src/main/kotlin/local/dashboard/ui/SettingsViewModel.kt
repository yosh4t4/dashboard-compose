package local.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import local.dashboard.data.Place
import local.dashboard.data.PlaceHit
import local.dashboard.data.Settings
import local.dashboard.data.SettingsRepository
import local.dashboard.data.WeatherRepository
import local.dashboard.data.attempt
import local.dashboard.data.shown
import local.dashboard.domain.TrashDays

/** What is typed in the settings, not saved yet. */
data class SettingsDraft(
    val city: String, val place: Place, val urls: String, val trash: TrashDays, val nightStart: LocalTime, val nightEnd: LocalTime,
    val hits: List<PlaceHit> = emptyList(), val message: String = "", val searching: Boolean = false,
) {
    /** Never prints the calendar addresses. */
    override fun toString() = "SettingsDraft"
}

private fun Settings.draft() = SettingsDraft(place.name, place, calendarUrls.joinToString("\n"), trash, nightStart, nightEnd)

class SettingsViewModel(private val settings: SettingsRepository, private val weather: WeatherRepository) : ViewModel() {
    private val _draft = MutableStateFlow(settings.settings.value.draft())
    val draft: StateFlow<SettingsDraft> = _draft.asStateFlow()
    private var search: Job? = null

    /** Forgets what was typed but not saved. */
    fun reset() { search?.cancel(); _draft.value = settings.settings.value.draft() }

    fun setCity(text: String) = _draft.update { it.copy(city = text) }
    fun setUrls(text: String) = _draft.update { it.copy(urls = text) }
    fun toggleBurn(day: DayOfWeek) = _draft.update { d -> d.copy(trash = d.trash.copy(burn = if (day in d.trash.burn) d.trash.burn - day else d.trash.burn + day)) }
    fun setNonBurnWeeks(weeks: Set<Int>) = _draft.update { it.copy(trash = it.trash.copy(nonBurnWeeks = weeks)) }
    fun setNonBurnDay(day: DayOfWeek) = _draft.update { it.copy(trash = it.trash.copy(nonBurnDay = day)) }
    fun setNightStart(time: LocalTime) = _draft.update { it.copy(nightStart = time) }
    fun setNightEnd(time: LocalTime) = _draft.update { it.copy(nightEnd = time) }

    fun search() {
        val name = _draft.value.city.trim()
        if (name.isEmpty()) return
        search?.cancel()
        _draft.update { it.copy(hits = emptyList(), message = "", searching = true) }
        search = viewModelScope.launch {
            attempt { weather.search(name) }.onSuccess { hits ->
                _draft.update { it.copy(hits = hits, searching = false, message = if (hits.isEmpty()) "見つかりません。「市」を付けるか、近くの大きな都市で試してください。" else "") }
            }.onFailure { e -> _draft.update { it.copy(searching = false, message = "検索できません：${e.shown()}") } }
        }
    }

    fun pick(hit: PlaceHit) = _draft.update { it.copy(place = hit.place, city = hit.place.name, hits = emptyList(), message = "${hit.label} を選びました") }

    /** False, with a message, when an address cannot be used. */
    fun save(): Boolean {
        val d = _draft.value
        val urls = d.urls.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { it.replace(Regex("^webcals?:", RegexOption.IGNORE_CASE), "https:") }
        if (urls.any { !it.startsWith("https://", ignoreCase = true) }) {
            _draft.update { it.copy(message = "カレンダーのURLは https:// で始めてください。") }
            return false
        }
        settings.save(Settings(d.place, urls, d.trash, d.nightStart, d.nightEnd))
        return true
    }
}
