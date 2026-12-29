package local.dashboard.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Space around and between the cards. */
val GAP = 12.dp
/** The line below the cards: when the data was updated, and the settings button. */
val NOTE_GAP = 8.dp
val NOTE_HEIGHT = 36.dp
private const val BACK_TO_TODAY_AFTER = 30_000L

@Composable
fun DashboardScreen(dashboard: DashboardViewModel, settings: SettingsViewModel) = DashboardTheme {
    val night by dashboard.night.collectAsStateWithLifecycle()
    val settingsOpen by dashboard.settingsOpen.collectAsStateWithLifecycle()
    val forecast = rememberLazyListState()
    val events = rememberLazyListState()
    var touches by remember { mutableIntStateOf(0) }
    ReturnToToday(touches, forecast, events)

    val watchTouches = Modifier.pointerInput(Unit) {
        awaitEachGesture { // sees every touch first and takes none
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touches++
            dashboard.onTouch()
        }
    }
    Box(Modifier.fillMaxSize().then(watchTouches)) {
        BoxWithConstraints(Modifier.fillMaxSize().alpha(if (night) .38f else 1f)) {
            val openSettings = { settings.reset(); dashboard.openSettings() }
            if (maxWidth > maxHeight) Row(Modifier.padding(GAP), Arrangement.spacedBy(GAP)) {
                NowPane(dashboard, forecast, portrait = false, Modifier.weight(55f).fillMaxHeight())
                PlanPane(dashboard, events, openSettings, Modifier.weight(45f).fillMaxHeight())
            } else Column(Modifier.padding(GAP), Arrangement.spacedBy(GAP)) {
                NowPane(dashboard, forecast, portrait = true, Modifier.fillMaxWidth())
                PlanPane(dashboard, events, openSettings, Modifier.weight(1f).fillMaxWidth())
            }
        }
        if (settingsOpen) SettingsPanel(settings, onClose = dashboard::closeSettings)
    }
}

/** After a while without a touch both lists return to today. */
@Composable
private fun ReturnToToday(touches: Int, vararg lists: LazyListState) {
    val backScope = rememberCoroutineScope() // outlives the effect, which restarts as soon as a list moves
    val moving = lists.any { it.isScrollInProgress }
    LaunchedEffect(touches, moving) {
        if (moving) return@LaunchedEffect
        delay(BACK_TO_TODAY_AFTER)
        lists.filter { it.canScrollBackward }.forEach { list -> backScope.launch { list.animateScrollToItem(0) } }
    }
}
