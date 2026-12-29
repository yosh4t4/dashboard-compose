package local.dashboard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.LocalTime

private val WEEKS = listOf(emptySet<Int>() to "なし", setOf(1) to "毎月 第1", setOf(2) to "毎月 第2", setOf(3) to "毎月 第3", setOf(4) to "毎月 第4", setOf(1, 3) to "毎月 第1・第3", setOf(2, 4) to "毎月 第2・第4")
private val DayOfWeek.kanji get() = "月火水木金土日"[value - 1].toString()
private val CHECK = ImageVector.Builder("Check", 18.dp, 18.dp, 24f, 24f).path(stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round) { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) }.build()

/** Drawn inside the dashboard's own window, so the system bars stay hidden. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPanel(vm: SettingsViewModel, onClose: () -> Unit) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    BackHandler(onBack = onClose)
    // The scrim takes every touch, so nothing behind it reacts.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = .6f)).clickable(null, null) {}.imePadding(), Alignment.Center) {
        Surface(Modifier.padding(12.dp).widthIn(max = 640.dp).fillMaxWidth(), MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(12.dp)) {
                Text("設定", style = MaterialTheme.typography.headlineSmall)
                Line {
                    OutlinedTextField(
                        draft.city, vm::setCity, Modifier.weight(1f), label = { Text("天気の場所") }, placeholder = { Text("例: 横浜") }, singleLine = true,
                        trailingIcon = if (draft.searching) { { Loading("検索中", 24.dp) } } else null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vm.search() }),
                    )
                    FilledTonalButton(vm::search, Modifier.padding(top = 8.dp)) { Text("検索") }
                }
                if (draft.message.isNotEmpty()) Text(draft.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                if (draft.hits.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { draft.hits.forEach { hit -> SuggestionChip({ vm.pick(hit) }, { Text(hit.label) }) } }
                OutlinedTextField(
                    draft.urls, vm::setUrls, Modifier.fillMaxWidth(), label = { Text("カレンダーのURL（iCal形式、1行に1つ）") }, placeholder = { Text("https://…/basic.ics") },
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri), minLines = 2, maxLines = 2,
                )
                // On a narrow screen the days move below the label together.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Label("燃えるゴミ")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { DayOfWeek.entries.forEach { day -> DayChip(day, day in draft.trash.burn) { vm.toggleBurn(day) } } }
                }
                Line {
                    Label("燃えないゴミ")
                    Choice("週", WEEKS, draft.trash.nonBurnWeeks, vm::setNonBurnWeeks, Modifier.width(208.dp))
                    Choice("曜日", DayOfWeek.entries.map { it to "${it.kanji}曜日" }, draft.trash.nonBurnDay, vm::setNonBurnDay, Modifier.width(152.dp))
                }
                Line {
                    Label("夜は暗くする")
                    TimeButton("暗くする時刻", draft.nightStart, vm::setNightStart); Text("から")
                    TimeButton("明るくする時刻", draft.nightEnd, vm::setNightEnd); Text("まで")
                }
                Line {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClose) { Text("キャンセル") }
                    Button({ if (vm.save()) onClose() }) { Text("保存") }
                }
            }
        }
    }
}

@Composable
private fun Line(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically, content)

@Composable
private fun Label(text: String) = Text(text, Modifier.width(96.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun DayChip(day: DayOfWeek, on: Boolean, onToggle: () -> Unit) = FilterChip(
    on, onToggle, { Text(day.kanji) }, Modifier.semantics { contentDescription = "${day.kanji}曜日" },
    leadingIcon = if (on) { { Icon(CHECK, null, Modifier.size(FilterChipDefaults.IconSize)) } } else null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Choice(name: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(open, { open = it }, modifier) {
        OutlinedTextField(
            options.firstOrNull { it.first == selected }?.second.orEmpty(), {}, Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable), readOnly = true, singleLine = true,
            label = { Text(name) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
        )
        ExposedDropdownMenu(open, { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHighest) {
            options.forEach { (value, text) -> DropdownMenuItem({ Text(text) }, { onSelect(value); open = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(name: String, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = true }, Modifier.semantics { contentDescription = "$name ${time.hour}時${time.minute}分" }) { Text("%d:%02d".format(time.hour, time.minute)) }
    if (open) {
        val state = rememberTimePickerState(time.hour, time.minute, is24Hour = true)
        TimePickerDialog(
            onDismissRequest = { open = false }, title = { Text(name, Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.labelLarge) },
            confirmButton = { TextButton({ onChange(LocalTime.of(state.hour, state.minute)); open = false }) { Text("OK") } },
            dismissButton = { TextButton({ open = false }) { Text("キャンセル") } },
        ) { TimePicker(state) }
    }
}
