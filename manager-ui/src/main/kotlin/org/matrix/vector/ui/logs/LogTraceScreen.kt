package org.matrix.vector.ui.logs

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import org.matrix.vector.ui.SharedSnackbarHost
import org.matrix.vector.ui.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.Scaffold
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.LargeTopAppBar
import kotlinx.coroutines.launch
import org.matrix.vector.ui.R
import org.matrix.vector.ui.copyToClipboard
import org.matrix.vector.ui.theme.LogLine

/**
 * A trace from the log, given the room the log itself does not have.
 *
 * The same rows as the inline expander, from the same parser: a trace is `printStackTrace` output
 * whoever wrote it, so there is one way to read it. Reached only when the reader has turned the
 * "open traces in place" setting off, preferring a screen to the inline expander.
 *
 * Self-contained so any host that shows the shared logs screen can navigate to it without owning a
 * trace screen of its own — it carries its own scaffold, snackbar and clipboard rather than the
 * host's. Copy takes the raw text, exactly as the log holds it, because that is what goes into a
 * report.
 */
@Composable
fun LogTraceScreen(text: String, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val sections = remember(text) { parseStackTrace(text) }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.copied)
    val frameCopied = stringResource(R.string.crash_frame_copied)

    Scaffold(
        floatingActionButton = { SharedSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter)) },
        topBar = {
            LargeTopAppBar(
                title = { BasicText(stringResource(R.string.logs_trace_title), style = LocalCouiTextStyle.current) },
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                navigationIcon = {
                    LogToolbarButton(Icons.AutoMirrored.Rounded.ArrowBack, R.string.back, onClick = onNavigateBack)
                },
                actions = {
                    LogToolbarButton(Icons.Rounded.ContentCopy, R.string.action_copy_all) {
                        copyToClipboard(context, text)
                        scope.launch { snackbars.showSnackbar(copied) }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        ) {
            if (sections.isEmpty()) {
                item { BasicText(text, style = LogLine.copy(color = CouiTheme.colorScheme.onSurfaceVariant)) }
            } else {
                stackTraceItems(sections) { frame ->
                    copyToClipboard(context, frame.line)
                    scope.launch { snackbars.showSnackbar(frameCopied) }
                }
            }
        }
    }
}
