package org.matrix.vector.ui.logs

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.layout.Divider
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.text.rememberCouiTextStyle
import com.itos.coui.theme.CouiColor
import com.itos.coui.theme.CouiTheme
import kotlin.math.roundToInt
import org.matrix.vector.ui.R
import org.matrix.vector.ui.store.TonalCard
import org.matrix.vector.ui.theme.LogLine

/**
 * Horizontal panning shared by every row of a log.
 *
 * Neither `Modifier.horizontalScroll` on the `LazyColumn` nor a shared `ScrollState` on the rows
 * will do, and for the same reason: both derive the pan extent from whatever is currently measured.
 * A lazy list only measures its visible window, and a `ScrollState` holds one `maxValue` that the
 * last row to measure wins — so scrolling vertically brings a longer line into the window, the
 * extent is recomputed, and the clamp on the current offset moves under the reader's finger.
 *
 * So the offset lives here, and the extent is the **running maximum** of every row width measured
 * so far. It only ever grows while a window is on screen, which is what makes it impossible for a
 * newly composed row to yank the content sideways. It restarts when the reading changes — see
 * [reportRow] for why that restart has to be lazy.
 */
@Stable
class LogPan {
    /** Read during placement only, so a pan re-places rows without recomposing them. */
    var offset by mutableFloatStateOf(0f)
        private set

    // Deliberately not snapshot state: these are written during measurement, and making them
    // observable would invalidate the very layout pass that produced them.
    private var contentWidth = 0
    private var viewportWidth = 0
    private var epoch = 0
    private var measuredEpoch = -1

    /**
     * The running maximum is restarted by [reset] *lazily*, on the next row measured, rather than
     * eagerly.
     *
     * [reset] must not zero the width itself. It is called from a `LaunchedEffect`, which can land
     * after the rows have measured for the frame, and nothing re-measures them afterwards — a
     * zeroed extent would then stay zero and the log could not be panned at all. Bumping an epoch
     * and restarting on the next measurement is correct whichever order the two land in.
     */
    fun reportRow(width: Int) {
        if (measuredEpoch != epoch) {
            measuredEpoch = epoch
            contentWidth = width
        } else if (width > contentWidth) {
            contentWidth = width
        }
    }

    fun reportViewport(width: Int) {
        viewportWidth = width
    }

    fun reset() {
        offset = 0f
        epoch++
    }

    /** Consumes a horizontal drag, returning how much of it was used. */
    fun consume(delta: Float): Float {
        val limit = (contentWidth - viewportWidth).coerceAtLeast(0).toFloat()
        val before = offset
        offset = (before - delta).coerceIn(0f, limit)
        return before - offset
    }
}

@Composable
fun rememberLogPan(): LogPan = remember { LogPan() }

/** The gesture side of [LogPan]; goes on whatever contains the list. */
@Composable
fun panGesture(pan: LogPan): Modifier {
    val state = rememberScrollableState { delta -> pan.consume(delta) }
    return Modifier.scrollable(state, Orientation.Horizontal)
}

/** The layout side: measure at intrinsic width, place at the shared offset, clip to the viewport. */
private fun Modifier.panContent(pan: LogPan): Modifier =
    clipToBounds().layout { measurable, constraints ->
        val placeable =
            measurable.measure(
                Constraints(
                    minWidth = 0,
                    maxWidth = Constraints.Infinity,
                    minHeight = constraints.minHeight,
                    maxHeight = constraints.maxHeight,
                )
            )
        pan.reportRow(placeable.width)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
        pan.reportViewport(width)
        layout(width, placeable.height) { placeable.place(-pan.offset.roundToInt(), 0) }
    }

@Composable
fun LogRowItem(
    row: LogRow,
    wordWrap: Boolean,
    rawView: Boolean,
    pan: LogPan,
    query: String,
    inlineTraces: Boolean,
    onTagClick: (String) -> Unit,
    onCopy: (String) -> Unit,
    onOpenTrace: (String) -> Unit,
) {
    when (row) {
        is LogRow.DayBreak -> if (!rawView) DayBreakRow(row)
        is LogRow.Marker -> MarkerRow(row, query)
        is LogRow.Entry -> if (rawView) {
            val text = remember(row) { rawText(row) }
            BasicText(
                highlighted(text, query),
                style = LogLine.copy(color = CouiTheme.colorScheme.onSurface),
                softWrap = wordWrap,
                modifier = if (wordWrap) Modifier.fillMaxWidth() else Modifier.panContent(pan),
            )
        } else {
            EntryRow(
                row,
                wordWrap,
                pan,
                query,
                inlineTraces,
                onTagClick,
                onCopy,
                onOpenTrace,
            )
        }
    }
}

@Composable
private fun EntryRow(
    entry: LogRow.Entry,
    wordWrap: Boolean,
    pan: LogPan,
    query: String,
    /** Whether a trace opens under the row or on a screen. */
    inlineTraces: Boolean,
    onTagClick: (String) -> Unit,
    onCopy: (String) -> Unit,
    onOpenTrace: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var framesOpen by remember { mutableStateOf(false) }
    val accent = levelColor(entry.level)
    val colors = CouiTheme.colorScheme
    val muted = colors.onSurfaceVariant
    val source = "${entry.tag} (${entry.pid}:${entry.tid})"
    val time = "${entry.date.takeLast(5)} ${entry.time.substringBefore('.')}"
    val badgeText = if (accent.luminance() > 0.179f) Color.Black else Color.White

    TonalCard(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), shape = CouiShape(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.sizeIn(minWidth = 16.dp, minHeight = 16.dp).background(accent, CouiShape(4.dp))
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(entry.level.char.toString(), style = LogLine.copy(color = badgeText))
            }
            Spacer(Modifier.width(4.dp))
            BasicText(
                highlighted(source, query),
                style = rememberCouiTextStyle(CouiTextKind.ItemSummary).copy(color = colors.onSurface),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable { onTagClick(entry.tag) },
            )
            Spacer(Modifier.width(8.dp))
            Text(text = time, kind = CouiTextKind.GroupFooter, color = muted, maxLines = 1)
        }
        BasicText(
            highlighted(entry.message, query),
            style = LogLine.copy(color = colors.onSurface, fontSize = 12.sp, lineHeight = 16.sp),
            softWrap = wordWrap,
            modifier =
                Modifier.padding(top = 4.dp).then(
                    if (wordWrap) Modifier.fillMaxWidth() else Modifier.panContent(pan)
                ).pointerInput(entry) {
                    detectTapGestures(
                        // No onLongPress: the long press belongs to the enclosing
                        // SelectionContainer, so copying the whole line — metadata included — is
                        // the double tap.
                        onDoubleTap = { onCopy(rawText(entry)) },
                        onTap = { expanded = !expanded },
                    )
                },
        )

        if (entry.truncated) {
            Text(
                text = stringResource(R.string.logs_line_truncated),
                kind = CouiTextKind.GroupFooter,
                color = levelColor(LogLevel.ERROR),
            )
        }

        if (expanded) {
            BasicText(
                stringResource(R.string.logs_row_detail, entry.uid, entry.pid, entry.tid),
                style = LogLine.copy(color = muted),
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        if (entry.continuation.isNotEmpty()) {
            // Parsed once per row, not per recomposition: the expander is tapped rarely and the
            // count on it has to be right whether or not anyone ever taps.
            //
            // The message is offered to the parser because it is often the trace's first line.
            // `XposedBridge.log(Throwable)` writes the whole trace as one message, so the header —
            // `java.lang.ClassNotFoundException: Didn't find class …` — is the entry's own text and
            // only the frames are continuations. Passing the frames alone left the trace headless
            // and the reader without the one line naming what was thrown. It is offered rather
            // than prepended: when the entry says something of its own, as `logE(msg, tr)` does,
            // the header is the first continuation line and the message is not part of the trace.
            //
            // Only the *type* is taken from it, not the message after the colon: the entry's line
            // is right above, already saying it in full. Passing the whole header printed the same
            // sentence twice, once in the log's face and once in the trace's.
            val sections =
                remember(entry.message, entry.continuation) {
                    val type = throwableTypeOf(entry.message)
                    val lines =
                        if (type == null) entry.continuation else listOf(type) + entry.continuation
                    parseStackTrace(lines)
                }
            val frameCount = remember(sections) { sections.sumOf { it.frames.size } }
            // Only a trace gets the trace treatment. Now that any unprefixed line is attached to
            // its entry, most of these blocks are not traces at all — a mount-argument report is a
            // page of plain text — and calling it "20 frames" would be a lie told by an expander
            // that then rendered nothing under it.
            val isTrace = frameCount > 0
            Text(
                text = if (isTrace) pluralStringResource(R.plurals.logs_frames, frameCount, frameCount)
                else
                    pluralStringResource(
                        R.plurals.logs_more_lines,
                        entry.continuation.size,
                        entry.continuation.size,
                    ),
                kind = CouiTextKind.GroupFooter,
                color = colors.accentOnSurface,
                modifier =
                    Modifier.padding(top = 4.dp)
                        .combinedClickable(
                            onClick = {
                                // The screen is a *stack trace* screen; sending a mount-argument
                                // dump to it would be sending it somewhere that cannot read it.
                                if (inlineTraces || !isTrace) framesOpen = !framesOpen
                                else onOpenTrace(traceText(entry))
                            }
                        ),
            )
            if (framesOpen && isTrace && inlineTraces) {
                // The full renderer, not a run of monospace lines. A trace in the log is the same
                // text as a trace on the crash screen and is read for the same reason, so the one
                // that reads better wins in both places. Indented to sit under the expander that
                // opened it, and given the row's own width rather than the panned one — a trace is
                // read as rows, and rows that slide sideways with the log lines above them would
                // be read a column at a time.
                StackTrace(
                    sections = sections,
                    onCopyFrame = { onCopy(it.line) },
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                )
            } else if (framesOpen) {
                // Plain text, kept as the writer set it out — the alignment in a mount-argument
                // report or a table of properties is the whole of its legibility. So it pans
                // sideways with the log lines above it rather than wrapping, under the same
                // switch, and joins the shared pan extent so the columns stay lined up with them.
                BasicText(
                    entry.continuation.joinToString("\n"),
                    style = LogLine.copy(color = muted),
                    softWrap = wordWrap,
                    modifier =
                        Modifier.padding(start = 8.dp, top = 2.dp, bottom = 2.dp)
                            .then(
                                if (wordWrap) Modifier.fillMaxWidth()
                                else Modifier.panContent(pan)
                            ),
                )
            }
        }
    }
}

/**
 * A rotation banner, a watchdog line, or a line the scanner could not read.
 *
 * Worth rendering as its own thing rather than as text: `----part 7 start----` is a writer telling
 * you exactly where it restarted, which is often the answer to "why does the log stop".
 */
@Composable
private fun MarkerRow(marker: LogRow.Marker, query: String) {
    BasicText(
        highlighted(marker.text, query),
        style = LogLine.copy(color = CouiTheme.colorScheme.onSurfaceVariant),
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun DayBreakRow(day: LogRow.DayBreak) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = day.date,
            kind = CouiTextKind.GroupTitle,
            color = CouiTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Divider(modifier = Modifier.weight(1f), startIndent = 0.dp, endIndent = 0.dp)
    }
}

@Composable
internal fun levelColor(level: LogLevel): Color {
    val dark = CouiTheme.isDark
    return when (level) {
        LogLevel.ERROR,
        LogLevel.FATAL -> if (dark) CouiColor.Night.RED else CouiColor.Day.RED
        LogLevel.WARN -> if (dark) CouiColor.Night.YELLOW else CouiColor.Day.YELLOW
        LogLevel.INFO -> if (dark) CouiColor.Night.BLUE else CouiColor.Day.BLUE
        LogLevel.DEBUG -> if (dark) CouiColor.Night.GREEN else CouiColor.Day.GREEN
        else -> CouiTheme.colorScheme.onSurfaceVariant
    }
}

/**
 * The throwable type an entry's message names, or null if it does not name one.
 *
 * `XposedBridge.log(Throwable)` writes a whole trace as one message, so the header is the entry's
 * own line and only the frames arrive as continuations. This recovers the type from it so the trace
 * below can be headed by the thing that was thrown. A `Caused by:` line is refused: it is never the
 * first line of a trace, so a message shaped like one is not the header this is looking for.
 */
private fun throwableTypeOf(message: String): String? =
    message
        .takeIf { isThrowableHeader(it) && !it.startsWith("Caused by: ") }
        ?.substringBefore(": ")

/**
 * The entry's trace as `printStackTrace` would have written it.
 *
 * The whole header, message and all, unlike the inline expander's — a screen shows the trace with
 * no log line above it, so the sentence naming what failed has nowhere else to come from.
 */
private fun traceText(entry: LogRow.Entry): String =
    if (isThrowableHeader(entry.message))
        (listOf(entry.message) + entry.continuation).joinToString("\n")
    else entry.continuation.joinToString("\n")

/**
 * Rebuilds the entry as it was written, for the clipboard.
 *
 * One prefix, then the message and everything under it. Where the writer had to cut a long message
 * into several entries the second prefix does not come back, because what is being copied is the
 * message that was written rather than the transport that carried it — and a stack trace with a
 * timestamp wedged into the middle of it is one nobody can paste anywhere useful.
 */
private fun rawText(entry: LogRow.Entry): String = buildString {
    append("[ ")
    append(entry.date)
    append('T')
    append(entry.time)
    append(' ')
    append(entry.uid)
    append(':')
    append(entry.pid)
    append(':')
    append(entry.tid)
    append(' ')
    append(entry.level.char)
    append('/')
    append(entry.tag)
    append(" ] ")
    append(entry.message)
    entry.continuation.forEach {
        append('\n')
        append(it)
    }
}

internal fun List<LogRow>.toClipboardText(): String =
    mapNotNull { row ->
        when (row) {
            is LogRow.Entry -> rawText(row)
            is LogRow.Marker -> row.text
            is LogRow.DayBreak -> null
        }
    }.joinToString("\n")

/** Marks every occurrence of the active search text, so a hit is findable inside a long line. */
@Composable
private fun highlighted(text: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val background = CouiTheme.colorScheme.accent
    val foreground = CouiTheme.colorScheme.onAccent
    return remember(text, query, background, foreground) {
        buildAnnotatedString {
            var from = 0
            while (true) {
                val hit = text.indexOf(query, from, ignoreCase = true)
                if (hit < 0) {
                    append(text.substring(from))
                    return@buildAnnotatedString
                }
                append(text.substring(from, hit))
                withStyle(SpanStyle(background = background, color = foreground)) {
                    append(text.substring(hit, hit + query.length))
                }
                from = hit + query.length
            }
        }
    }
}
