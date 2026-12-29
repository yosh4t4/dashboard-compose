package local.dashboard.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Stands where content is still missing: an indicator while it is loading, otherwise what went wrong. */
@Composable
fun Missing(fetch: Fetch, failure: String) {
    if (fetch == Fetch.FAILED) Text(failure, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    else Loading()
}

@Composable
fun Loading(description: String = "読み込み中", size: Dp = 40.dp) = AfterAMoment {
    CircularProgressIndicator(Modifier.size(size).semantics { contentDescription = description }, strokeWidth = size / 10)
}

/** For a whole list that is filled at once. */
@Composable
fun LoadingBar(modifier: Modifier) = AfterAMoment { LinearProgressIndicator(modifier.semantics { contentDescription = "読み込み中" }) }

/** Content that is there almost at once does not make the screen flicker. */
@Composable
private fun AfterAMoment(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(300); visible = true }
    if (visible) content()
}
