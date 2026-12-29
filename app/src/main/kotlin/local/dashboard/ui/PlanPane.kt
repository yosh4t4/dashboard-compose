package local.dashboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The coming days, one card each, with the settings button below. */
@Composable
fun PlanPane(vm: DashboardViewModel, events: LazyListState, onSettings: () -> Unit, modifier: Modifier) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val note by vm.calendarNote.collectAsStateWithLifecycle()
    Column(modifier, Arrangement.spacedBy(NOTE_GAP)) {
        val fetch = if (plan.configured) plan.fetch else Fetch.READY
        Box(Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.medium)) {
            LazyColumn(Modifier.fillMaxSize(), events, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(plan.days) { i, day ->
                    val failure = if (plan.days.all { it.events.isEmpty() }) "予定を取得できません" else "取得できていない予定があります"
                    DayCard(day, today = i == 0, fetch, failure, empty = if (plan.configured) "予定はありません" else if (i == 0) UNSET else null)
                }
            }
            // One request fills all days, so one bar covers the whole list, without moving it.
            if (fetch == Fetch.LOADING) LoadingBar(Modifier.fillMaxWidth())
        }
        Row(Modifier.padding(start = 16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            NoteText(note, Modifier.weight(1f))
            FilledTonalButton(onSettings, Modifier.height(NOTE_HEIGHT), contentPadding = PaddingValues(horizontal = 20.dp)) { Text("設定") }
        }
    }
}

private const val UNSET = "カレンダーは未設定です。右下の「設定」からURLを登録すると、予定が表示されます。"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayCard(day: DayPlan, today: Boolean, fetch: Fetch, failure: String, empty: String?) {
    val scheme = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(if (today) scheme.surfaceContainerHigh else scheme.surfaceContainer)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        append(day.prefix + day.label.text)
                        withStyle(SpanStyle(if (day.label.off) scheme.dayOff else scheme.onSurfaceVariant)) { append(day.label.weekday) }
                    },
                    color = scheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false,
                )
                day.label.holiday?.let { HolidayBadge(it) }
                day.trash?.let { Badge(it, scheme.primaryContainer, scheme.onPrimaryContainer) }
            }
            if (day.events.isEmpty() && empty != null && fetch == Fetch.READY) Text(empty, Modifier.padding(top = 8.dp), scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            day.events.forEach { Event(it) }
            // Said once for all days; the others only leave out "no events".
            if (today && fetch == Fetch.FAILED) Text(failure, Modifier.padding(top = 8.dp), scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun HolidayBadge(name: String) = Badge(name, MaterialTheme.colorScheme.dayOffContainer, MaterialTheme.colorScheme.onDayOffContainer)

@Composable
private fun Badge(text: String, container: Color, content: Color) = Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
    Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1)
}

@Composable
private fun Event(e: EventItem) = Row(Modifier.fillMaxWidth().padding(top = 12.dp).alpha(if (e.past) .45f else 1f)) {
    val type = MaterialTheme.typography
    val scheme = MaterialTheme.colorScheme
    Text(
        e.time, Modifier.width(80.dp).padding(top = if (e.allDay) 2.dp else 0.dp), scheme.primary, maxLines = 1, softWrap = false,
        style = if (e.allDay) type.bodyLarge else type.titleLarge.evenDigits(),
    )
    Column {
        Text(e.title, style = type.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (e.place.isNotEmpty()) Text(e.place, color = scheme.onSurfaceVariant, style = type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
