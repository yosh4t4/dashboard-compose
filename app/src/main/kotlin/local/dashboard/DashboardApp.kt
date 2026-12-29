package local.dashboard

import android.app.Application
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import local.dashboard.data.CalendarRepository
import local.dashboard.data.DogRepository
import local.dashboard.data.HttpsClient
import local.dashboard.data.SettingsRepository
import local.dashboard.data.Store
import local.dashboard.data.WeatherRepository

/** Follows a change of the device's time zone while the app keeps running. */
private object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}

/** Creates the repositories once and hands them to the view models. */
class DashboardApp : Application() {
    val clock: Clock = DeviceClock
    val settings by lazy { SettingsRepository(Store(filesDir)) }
    val weather by lazy { WeatherRepository(HttpsClient, Store(File(filesDir, "weather")), clock) }
    val calendar by lazy { CalendarRepository(HttpsClient, Store(File(filesDir, "calendar"))) }
    val dog by lazy { DogRepository(HttpsClient, Store(File(filesDir, "dog")), clock) }
}
