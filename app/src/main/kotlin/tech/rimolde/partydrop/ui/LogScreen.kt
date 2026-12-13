package tech.rimolde.partydrop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tech.rimolde.partydrop.Constants
import tech.rimolde.partydrop.core.AnsiSpan
import tech.rimolde.partydrop.core.AnsiText
import tech.rimolde.partydrop.core.LogHighlights
import tech.rimolde.partydrop.storage.LogFile

/**
 * A live readout of this run's log: the app's own lines plus copyparty's and
 * cloudflared's output. Follows the newest line unless you've scrolled up.
 */
@Composable
fun LogScreen(log: LogFile, copyText: (String) -> Unit, share: (String) -> Unit) {
    var lines by remember { mutableStateOf(emptyList<String>()) }
    var styled by remember { mutableStateOf(emptyList<List<AnsiSpan>>()) }
    val colors = LogColors.forTheme()
    val list = rememberLazyListState()

    LaunchedEffect(log) {
        while (true) {
            val fresh = withContext(Dispatchers.IO) { log.tail(Constants.LOG_LINES_SHOWN) }
            if (fresh != lines) {
                val atBottom = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= lines.size - 2 } ?: true
                styled = withContext(Dispatchers.Default) { LogHighlights.spans(fresh) }
                lines = fresh
                if (atBottom && fresh.isNotEmpty()) list.scrollToItem(fresh.lastIndex)
            }
            delay(1000)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            // Plain text out: colour codes mean nothing in a paste.
            FilledTonalButton(onClick = { copyText(AnsiText.strip(log.readAll())) }) { Text("Copy all") }
            FilledTonalButton(onClick = { share(AnsiText.strip(log.readAll())) }) { Text("Share") }
        }
        if (lines.isEmpty()) {
            Text("Nothing yet. The log fills in when the server starts.", style = MaterialTheme.typography.bodyMedium)
            return@Column
        }
        SelectionContainer(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(state = list) {
                itemsIndexed(styled) { _, spans ->
                    val text = remember(spans, colors) { colors.line(spans) }
                    Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp)
                }
            }
        }
    }
}
