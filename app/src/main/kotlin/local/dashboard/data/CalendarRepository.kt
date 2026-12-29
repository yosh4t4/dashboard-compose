package local.dashboard.data

import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.dashboard.domain.Ics

/**
 * [error] tells why some calendar could not be updated; its events are then the last ones that were read.
 * [complete] is false while some calendar has never been read, so a day without events may still have some.
 */
class CalendarResult(val events: List<Ics.Event>, val complete: Boolean, val error: String? = null)

/** iCal calendars, kept on the device for the time without a network. */
class CalendarRepository(private val http: Http, private val store: Store) {
    /** File names are hashes, because the addresses are secret. */
    private fun file(url: String) = MessageDigest.getInstance("SHA-256").digest(url.encodeToByteArray()).joinToString("") { "%02x".format(it) } + ".ics"

    private fun read(url: String) = store.read(file(url))?.let { runCatching { Ics.parse(it.decodeToString(), url) }.getOrNull() }

    suspend fun cached(urls: List<String>): CalendarResult = withContext(Dispatchers.IO) {
        val read = urls.map(::read)
        CalendarResult(read.filterNotNull().flatten(), complete = null !in read)
    }

    suspend fun refresh(urls: List<String>): CalendarResult = withContext(Dispatchers.IO) {
        var error: String? = null
        var complete = true
        val events = urls.flatMap { url ->
            attempt {
                val text = http.text(url)
                val parsed = try { Ics.parse(text, url) } catch (e: IllegalArgumentException) { throw LoadException("カレンダー形式ではありません") }
                store.write(file(url), text.encodeToByteArray())
                parsed
            }.getOrElse { error = it.shown(); read(url) ?: emptyList<Ics.Event>().also { complete = false } }
        }
        store.keepOnly(urls.mapTo(HashSet(), ::file))
        CalendarResult(events, complete, error)
    }
}
