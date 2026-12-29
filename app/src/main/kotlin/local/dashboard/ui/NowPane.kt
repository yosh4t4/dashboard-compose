package local.dashboard.ui

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDateTime

/** Time with the settings button, weather and dog. In portrait it is as high as its content. */
@Composable
fun NowPane(vm: DashboardViewModel, forecast: LazyListState, portrait: Boolean, onSettings: () -> Unit, modifier: Modifier) {
    val weather by vm.weather.collectAsStateWithLifecycle()
    val dog by vm.dog.collectAsStateWithLifecycle()
    val problem by vm.weatherProblem.collectAsStateWithLifecycle()
    val minute by vm.minute.collectAsStateWithLifecycle()
    Column(modifier, Arrangement.spacedBy(GAP)) {
        Box(Modifier.fillMaxWidth()) {
            ClockBlock(minute, if (portrait) 168 else 174, Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
            FilledTonalIconButton(onSettings, Modifier.align(Alignment.TopEnd)) { Icon(GEAR, "設定") }
        }
        Row(if (portrait) Modifier.height(256.dp) else Modifier.weight(1f), Arrangement.spacedBy(GAP)) {
            Panel(Modifier.weight(1f).fillMaxHeight()) { CurrentCard(weather, portrait) }
            DogCard(dog, vm::onDogTap, Modifier.weight(2f).fillMaxHeight())
        }
        Panel(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 72.dp), Alignment.Center) {
                if (weather.days.isEmpty()) Missing(weather.fetch, "週間天気を取得できません") else Forecast(weather.days, forecast)
            }
        }
        Problem(problem)
    }
}

@Composable
fun Panel(modifier: Modifier, content: @Composable () -> Unit) =
    Card(modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) { content() }

@Composable
private fun ClockBlock(now: LocalDateTime, size: Int, modifier: Modifier) {
    val label = remember(now.toLocalDate()) { now.toLocalDate().label() }
    val time = "%d:%02d".format(now.hour, now.minute)
    val light = remember { Typeface.create("sans-serif-light", Typeface.NORMAL) }
    val scheme = MaterialTheme.colorScheme
    // Digits carry different blank space on their left, so line up the visible edges of the date and the time.
    val shift = remember(time.first(), label.text.first(), size) {
        blank(time.first(), size.toFloat(), light, CLOCK_SPACING) - blank(label.text.first(), 25f, Typeface.DEFAULT, 0f)
    }
    Column(modifier) {
        Row(Modifier.offset(x = (CLOCK_LEFT + shift).dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    append(label.text)
                    withStyle(SpanStyle(if (label.off) scheme.dayOff else scheme.onSurface)) { append(label.weekday) }
                    withStyle(SpanStyle(scheme.onSurfaceVariant)) { append(" ${now.year}") }
                },
                style = MaterialTheme.typography.headlineMedium, maxLines = 1, softWrap = false,
            )
            label.holiday?.let { HolidayBadge(it) }
        }
        Text(
            time, Modifier.offset(x = CLOCK_LEFT.dp).padding(top = 8.dp).lineBox((size * 1.02f).dp), maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.displayLarge.evenDigits().copy(fontSize = size.sp, lineHeight = (size * 1.05f).sp, letterSpacing = CLOCK_SPACING.em, fontFamily = remember { FontFamily(light) }),
        )
    }
}

private const val CLOCK_LEFT = -8f
private const val CLOCK_SPACING = -.045f

/** Gives big digits less height than the font asks for; it reserves room for accents they do not have. */
private fun Modifier.lineBox(height: Dp) = height(height).wrapContentHeight(Alignment.CenterVertically, unbounded = true)

/** Empty space left of the character's ink. */
private fun blank(c: Char, size: Float, face: Typeface, spacing: Float): Float {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size * 10; typeface = face; letterSpacing = spacing; fontFeatureSettings = EVEN_DIGITS }
    return Rect().also { paint.getTextBounds(c.toString(), 0, 1, it) }.left / 10f
}

@Composable
private fun CurrentCard(weather: WeatherState, portrait: Boolean) = Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.weight(1f), Alignment.Center) { weather.current?.let { Current(it, portrait) } ?: Missing(weather.fetch, "天気を\n取得できません") }
    // The licence of the data asks for its source where it is shown. Level with the name of the dog.
    if (weather.days.isNotEmpty()) Text(
        "Open-Meteo.com", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Current(now: CurrentWeather, portrait: Boolean) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val type = MaterialTheme.typography
    SkyImage(now.sky.icon, Modifier.size(if (portrait) 84.dp else 64.dp))
    Text(now.temperature, Modifier.lineBox(if (portrait) 64.dp else 52.dp), maxLines = 1, softWrap = false, style = (if (portrait) type.displayLarge else type.displayMedium).evenDigits())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.Bottom) {
        Text(now.sky.text, style = if (portrait) type.titleMedium else type.bodyLarge)
        Text(now.place, color = MaterialTheme.colorScheme.onSurfaceVariant, style = type.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DogPlaceholder(status: DogStatus, onTap: () -> Unit, modifier: Modifier) =
    Card(onTap, modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Box(Modifier.fillMaxSize(), Alignment.Center) { Missing(if (status == DogStatus.FAILED) Fetch.FAILED else Fetch.LOADING, "写真を取得できません\nタップで再試行") }
    }

/** A tap anywhere on the card fetches another photo. */
@Composable
private fun DogCard(state: DogState, onTap: () -> Unit, modifier: Modifier) {
    val dog = state.dog ?: return DogPlaceholder(state.status, onTap, modifier)
    val alpha by animateFloatAsState(if (state.status == DogStatus.LOADING) .4f else 1f, label = "photo")
    Card(onTap, modifier.semantics { onClick("別の写真にする", null) }, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            dog.image?.let { image ->
                Image(remember(image) { image.asImageBitmap() }, "犬の写真", Modifier.fillMaxSize(), BiasAlignment(0f, -.6f), ContentScale.Crop, alpha)
            }
            if (dog.breed.isNotEmpty()) Caption(dog.breed, Modifier.align(Alignment.BottomStart))
            if (state.status == DogStatus.LOADING) Loading()
            if (state.status == DogStatus.FAILED) Surface(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp), MaterialTheme.shapes.small, MaterialTheme.colorScheme.inverseSurface, MaterialTheme.colorScheme.inverseOnSurface,
            ) { Text("写真を取得できません", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium) }
        }
    }
}

/** Lies on the photo. The shade behind it keeps the text readable on a white dog, and fades out above. */
@Composable
private fun Caption(text: String, modifier: Modifier) {
    val shade = MaterialTheme.colorScheme.scrim
    Text(
        text, modifier.fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, .5f to shade.copy(alpha = .6f), 1f to shade.copy(alpha = .75f)))
            .padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 4.dp),
        MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

/** Four days are visible; the edge of the fifth shows that the rest is reached by scrolling sideways. */
@Composable
private fun Forecast(days: List<DayWeather>, state: LazyListState) = LazyRow(Modifier.fillMaxWidth(), state, PaddingValues(horizontal = 16.dp), flingBehavior = rememberSnapFlingBehavior(state)) {
    items(days, key = { it.date.toEpochDay() }) { day ->
        val scheme = MaterialTheme.colorScheme
        val type = MaterialTheme.typography
        Column(Modifier.fillParentMaxWidth(.24f).semantics(mergeDescendants = true) {}) {
            Text(
                buildAnnotatedString {
                    if (day.today) append("今日") else {
                        append("${day.date.dayOfMonth}日")
                        withStyle(SpanStyle(if (day.label.off) scheme.dayOff else scheme.onSurfaceVariant)) { append(day.label.weekday) }
                    }
                },
                color = scheme.onSurfaceVariant, style = type.titleSmall, maxLines = 1, softWrap = false,
            )
            Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                SkyImage(day.sky.icon, Modifier.size(32.dp).semantics { contentDescription = day.sky.text; role = Role.Image })
                Column {
                    Text(
                        day.temperatures, Modifier.padding(end = 4.dp), style = type.titleMedium.evenDigits(), maxLines = 1, softWrap = false,
                        autoSize = TextAutoSize.StepBased(12.sp, type.titleMedium.fontSize, .5.sp), // long ones, such as -10° / -12°
                    )
                    Text(day.rain, color = scheme.tertiary, style = type.bodyMedium, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Why the cards above are out of date. Takes no space while all is well. */
@Composable
fun Problem(text: String) {
    if (text.isNotEmpty()) Text(text, Modifier.padding(horizontal = 16.dp), MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}
