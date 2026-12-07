package org.matrix.vector.manager.ui.screens.home

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import kotlinx.coroutines.launch
import org.matrix.vector.manager.BuildConfig
import org.matrix.vector.manager.R
import org.matrix.vector.manager.data.log.CrashRecorder
import org.matrix.vector.manager.data.log.CrashReport
import org.matrix.vector.ui.R as UiR
import org.matrix.vector.ui.SnackbarTone
import org.matrix.vector.ui.copyToClipboard
import org.matrix.vector.ui.logs.stackTraceItems
import org.matrix.vector.ui.show
import org.matrix.vector.ui.store.TonalCard

@Composable
fun CrashTraceScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val report = remember(context) { CrashRecorder.newest(context) }
    val raw = remember(context) { CrashRecorder.read(context) }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(UiR.string.copied)
    val frameCopied = stringResource(UiR.string.crash_frame_copied)
    val shareFailed = stringResource(R.string.crash_share_failed)

    DiagnosticPage(
        title = stringResource(R.string.crash_trace),
        onNavigateBack = onNavigateBack,
        snackbars = snackbars,
        actions = {
            DiagnosticAction(Icons.Rounded.ContentCopy, UiR.string.action_copy_all, enabled = raw != null) {
                if (raw != null) {
                    copyToClipboard(context, raw, BuildConfig.MANAGER_PACKAGE_NAME)
                    scope.launch { snackbars.show(copied, SnackbarTone.Success) }
                }
            }
            DiagnosticAction(Icons.Rounded.Share, UiR.string.logs_share, enabled = raw != null) {
                if (raw != null) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, raw)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure {
                        scope.launch { snackbars.show(shareFailed, SnackbarTone.Failure) }
                    }
                }
            }
        },
    ) {
        if (report == null || report.sections.isEmpty()) {
            item("unreadable") {
                Text(
                    text = stringResource(R.string.crash_unreadable),
                    kind = CouiTextKind.ItemSummary,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
            }
        } else {
            item("header") {
                TonalCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = crashWhen(report), kind = CouiTextKind.ItemTitle)
                        Text(text = report.build, kind = CouiTextKind.ItemSummary)
                    }
                }
            }
            stackTraceItems(report.sections) { frame ->
                copyToClipboard(context, frame.line, BuildConfig.MANAGER_PACKAGE_NAME)
                scope.launch { snackbars.show(frameCopied, SnackbarTone.Success) }
            }
        }
    }
}

@Composable
internal fun crashWhen(report: CrashReport): String =
    if (report.thread.isEmpty()) report.at
    else stringResource(R.string.crash_when_value, report.at, report.thread)
