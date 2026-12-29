package local.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import local.dashboard.data.CalendarRepository
import local.dashboard.data.DogRepository
import local.dashboard.data.Forecast
import local.dashboard.data.SettingsRepository
import local.dashboard.data.WeatherRepository
import local.dashboard.data.attempt
import local.dashboard.data.shown
import local.dashboard.domain.Ics
import local.dashboard.domain.sky

private const val MINUTE = 60_000L
const val WEATHER_EVERY = 30 * MINUTE
const val CALENDAR_EVERY = 15 * MINUTE
const val DOG_EVERY = 30 * MINUTE
const val RETRY_AFTER = 2 * MINUTE
const val AWAKE_FOR = MINUTE / 2
private const val CURRENT_GOOD_FOR = 180 * MINUTE

class DashboardViewModel(
    private val settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val calendarRepository: CalendarRepository,
    private val dogRepository: DogRepository,
    private val clock: Clock,
    background: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val settings get() = settingsRepository.settings.value
    private fun time(): LocalDateTime = LocalDateTime.now(clock)

    private val _minute = MutableStateFlow(time().truncatedTo(ChronoUnit.MINUTES))
    val minute: StateFlow<LocalDateTime> = _minute.asStateFlow()

    private val _night = MutableStateFlow(false)
    val night: StateFlow<Boolean> = _night.asStateFlow()

    private val _weatherNote = MutableStateFlow(Note())
    val weatherNote: StateFlow<Note> = _weatherNote.asStateFlow()

    private val _calendarNote = MutableStateFlow(Note())
    val calendarNote: StateFlow<Note> = _calendarNote.asStateFlow()

    private val _dog = MutableStateFlow(DogState())
    val dog: StateFlow<DogState> = _dog.asStateFlow()

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    private val forecast = MutableStateFlow<Forecast?>(null)
    private val weatherFetch = MutableStateFlow(Fetch.LOADING)
    private val calendarFetch = MutableStateFlow(Fetch.LOADING)
    private val events = MutableStateFlow<List<Ics.Event>>(emptyList())

    val weather: StateFlow<WeatherState> = combine(forecast, _minute, settingsRepository.settings, weatherFetch) { forecast, now, settings, fetch ->
        if (forecast == null) return@combine WeatherState(fetch = fetch)
        val today = now.toLocalDate()
        WeatherState(
            current = if (clock.millis() - forecast.at < CURRENT_GOOD_FOR) CurrentWeather("${forecast.temperature}°", sky(forecast.code), settings.place.name) else null,
            days = forecast.days.filter { it.date >= today }.map { d ->
                DayWeather(d.date, d.date == today, d.date.label(), sky(d.code), "${d.max}° / ${d.min}°", "雨 ${d.rain ?: "–"}%")
            },
            fetch = fetch,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WeatherState())

    val plan: StateFlow<PlanState> = combine(events, _minute, settingsRepository.settings, calendarFetch) { events, now, settings, fetch ->
        val configured = settings.calendarUrls.isNotEmpty()
        PlanState(configured, planDays(if (configured) events else emptyList(), settings.trash, now, clock.zone, if (configured) 7 else 2), fetch)
    }.flowOn(background).stateIn(viewModelScope, SharingStarted.Eagerly, PlanState())

    private var nextWeather = 0L
    private var nextCalendar = 0L
    private var nextDog = 0L
    private var awakeUntil = 0L
    private var touchedAtNight = false
    private var weatherJob: Job? = null
    private var calendarJob: Job? = null
    private var dogJob: Job? = null

    /** What was saved last time is on the screen before the first download is done. */
    private val restored = viewModelScope.launch {
        forecast.value = weatherRepository.cached(settings.place)
        restoreCalendar()
        dogRepository.cached()?.let { saved ->
            _dog.value = DogState(saved, DogStatus.IDLE)
            if (clock.millis() - saved.at in 0 until DOG_EVERY) nextDog = saved.at + DOG_EVERY
        }
    }

    private suspend fun restoreCalendar() {
        val saved = calendarRepository.cached(settings.calendarUrls)
        events.value = saved.events
        calendarFetch.value = if (saved.complete) Fetch.READY else Fetch.LOADING
    }

    init {
        viewModelScope.launch { settingsRepository.settings.drop(1).collect { settingsChanged() } }
    }

    /** Runs for as long as the screen is visible. */
    suspend fun run() {
        restored.join()
        while (coroutineContext.isActive) {
            tick()
            delay(1000)
        }
    }

    private fun tick() {
        val time = time()
        val now = clock.millis()
        _minute.value = time.truncatedTo(ChronoUnit.MINUTES)
        _night.value = isNight(time.toLocalTime(), settings.nightStart, settings.nightEnd) && now > awakeUntil && !_settingsOpen.value
        if (now >= nextWeather) { nextWeather = now + WEATHER_EVERY; refreshWeather() }
        if (now >= nextCalendar) { nextCalendar = now + CALENDAR_EVERY; refreshCalendar() }
        if (now >= nextDog) { nextDog = now + DOG_EVERY; refreshDog(asked = false) }
    }

    private fun refreshWeather() {
        weatherJob?.cancel()
        weatherFetch.value = Fetch.LOADING
        weatherJob = viewModelScope.launch {
            attempt { weatherRepository.refresh(settings.place) }.onSuccess {
                forecast.value = it
                weatherFetch.value = Fetch.READY
                _weatherNote.value = Note("天気 ${hourMinute(it.at)} 更新・Open-Meteo")
            }.onFailure { e ->
                nextWeather = clock.millis() + RETRY_AFTER
                weatherFetch.value = Fetch.FAILED
                val old = forecast.value?.let { "（${hourMinute(it.at)} の情報）" }.orEmpty()
                _weatherNote.value = Note("天気を更新できません：${e.shown()}$old", bad = true)
            }
        }
    }

    private fun refreshCalendar() {
        calendarJob?.cancel()
        if (calendarFetch.value != Fetch.READY) calendarFetch.value = Fetch.LOADING
        calendarJob = viewModelScope.launch {
            val urls = settings.calendarUrls
            val result = calendarRepository.refresh(urls)
            events.value = result.events
            calendarFetch.value = if (result.complete) Fetch.READY else Fetch.FAILED
            if (result.error != null) nextCalendar = clock.millis() + RETRY_AFTER
            _calendarNote.value = when {
                urls.isEmpty() -> Note()
                result.error != null -> Note("予定を更新できません：${result.error}", bad = true)
                else -> Note("予定 ${hourMinute(clock.millis())} 更新")
            }
        }
    }

    /** One request at a time, however often the photo is tapped. */
    private fun refreshDog(asked: Boolean) {
        if (dogJob?.isActive == true) return
        dogJob = viewModelScope.launch {
            if (asked || _dog.value.dog == null) _dog.update { it.copy(status = DogStatus.LOADING) }
            val next = attempt { dogRepository.next() }.getOrNull()
            if (next != null) {
                _dog.value = DogState(next, DogStatus.IDLE)
                nextDog = clock.millis() + DOG_EVERY
            } else { // keep the previous photo until the next try
                nextDog = clock.millis() + RETRY_AFTER
                if (_dog.value.dog == null) _dog.update { it.copy(status = DogStatus.FAILED) } else if (asked) launchFailureMessage()
            }
        }
    }

    private fun launchFailureMessage() {
        _dog.update { it.copy(status = DogStatus.FAILED) }
        viewModelScope.launch {
            delay(3000)
            _dog.update { if (it.status == DogStatus.FAILED) it.copy(status = DogStatus.IDLE) else it }
        }
    }

    private suspend fun settingsChanged() {
        weatherJob?.cancel()
        calendarJob?.cancel()
        weatherFetch.value = Fetch.LOADING
        forecast.value = weatherRepository.cached(settings.place)
        restoreCalendar()
        nextWeather = 0
        nextCalendar = 0
    }

    /** Any touch brightens the screen for a while. */
    fun onTouch() {
        touchedAtNight = _night.value
        awakeUntil = clock.millis() + AWAKE_FOR
        _night.value = false
    }

    /** At night the first tap only brightens the screen. */
    fun onDogTap() {
        if (!touchedAtNight) refreshDog(asked = true)
    }

    fun openSettings() { _settingsOpen.value = true }

    fun closeSettings() {
        _settingsOpen.value = false
        awakeUntil = clock.millis() + AWAKE_FOR
    }

    private fun hourMinute(ms: Long) = Instant.ofEpochMilli(ms).atZone(clock.zone).run { "%d:%02d".format(hour, minute) }
}

/** The night may span midnight; equal times mean there is none. */
fun isNight(t: LocalTime, start: LocalTime, end: LocalTime): Boolean = when {
    start == end -> false
    start < end -> t >= start && t < end
    else -> t >= start || t < end
}
