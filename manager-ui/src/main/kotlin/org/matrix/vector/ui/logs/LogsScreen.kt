package org.matrix.vector.ui.logs

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogDefaults
import com.itos.coui.dialog.Dialog
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.rememberCouiImeInsets
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.sheet.CouiSheetButton
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.LargeTopAppBar
import com.itos.coui.topappbar.TopAppBarButton
import kotlinx.coroutines.launch
import org.matrix.vector.ui.LocalDialogLocalizer
import org.matrix.vector.ui.R
import org.matrix.vector.ui.components.CouiIconAction
import org.matrix.vector.ui.components.CouiSearchField
import org.matrix.vector.ui.copyToClipboard

/**
 * The diagnose surface: two log streams, read from the end.
 *
 * Everything expensive about this screen lives behind the [LogSource] reader — line offsets are
 * indexed and at most a couple of thousand rows are materialised at a time, so a log of any size
 * opens at the same speed and the pane never holds the file. What is left here is the part that
 * decides whether the screen is any good: a parsed line has a level, a tag and a time, so it can be
 * coloured, filtered and searched instead of dumped, and a tag chip turns "why is this log 4,700
 * lines of one tag" into one tap.
 *
 * Only the stream on screen is opened and indexed; the other one is not touched until it is asked
 * for. Capabilities the host lacks — configuring verbose logging, exporting, one kind of reset —
 * remove their own controls rather than offer a button that fails.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    source: LogSource,
    onOpenTrace: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
) {
    val viewModel: LogsViewModel =
        viewModel(
            factory =
                remember(source) {
                    object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            LogsViewModel(source) as T
                    }
                }
        )

    var currentTab by rememberSaveable { mutableStateOf(LogTab.MODULES) }
    // Read from the source rather than snapshotted in the view model: a host can gain or lose its
    // verbose stream while the screen is open (a backend granted, a service lost), and the control
    // has to follow. Losing it mid-read also has to move the reader back, or the pane would stay on
    // a stream the host no longer serves.
    val hasVerboseStream = source.hasVerboseStream
    LaunchedEffect(hasVerboseStream) {
        if (!hasVerboseStream && currentTab == LogTab.VERBOSE) currentTab = LogTab.MODULES
    }
    val currentState by viewModel.state(currentTab).collectAsStateWithLifecycle()
    val wordWrap by viewModel.wordWrap.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val settingsVisible = rememberSaveable { mutableStateOf(false) }
    val filterVisible = rememberSaveable { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var rawView by rememberSaveable { mutableStateOf(false) }
    var shareAfterSave by rememberSaveable { mutableStateOf(false) }
    var exportTab by rememberSaveable { mutableStateOf(LogTab.MODULES) }
    val listState = key(currentTab) { rememberLazyListState() }

    val saveLauncher =
        rememberLauncherForActivityResult(
            remember(viewModel.archiveMimeType) {
                ActivityResultContracts.CreateDocument(viewModel.archiveMimeType)
            }
        ) { uri: Uri? ->
            if (uri != null) viewModel.saveTo(uri, verbose = exportTab == LogTab.VERBOSE)
            else shareAfterSave = false
        }
    fun launchSave(share: Boolean) {
        if (saveState != LogSaveState.Idle) return
        shareAfterSave = share
        exportTab = currentTab
        saveLauncher.launch(viewModel.archiveName())
    }

    val savingLabel = stringResource(R.string.logs_saving)
    val savedLabel = stringResource(R.string.logs_saved)
    val shareLabel = stringResource(R.string.logs_share)
    LaunchedEffect(saveState) {
        when (val s = saveState) {
            is LogSaveState.Saving ->
                snackbars.showSnackbar(savingLabel, duration = SnackbarDuration.Indefinite)
            is LogSaveState.Saved -> {
                snackbars.currentSnackbarData?.dismiss()
                viewModel.consumeSaveState()
                if (shareAfterSave) {
                    shareAfterSave = false
                    shareFile(context, s.uri, viewModel.archiveMimeType)
                }
                scope.launch {
                    val result = snackbars.showSnackbar(savedLabel, actionLabel = shareLabel)
                    if (result == SnackbarResult.ActionPerformed) shareFile(context, s.uri, viewModel.archiveMimeType)
                }
            }
            is LogSaveState.Failed -> {
                shareAfterSave = false
                snackbars.currentSnackbarData?.dismiss()
                // Whatever words came back are shown rather than a generic "failed": the two ways
                // this arrives — the document could not be opened, or the transaction did not
                // complete — read very differently to someone trying to file a report.
                snackbars.showSnackbar(
                    if (s.message.isNullOrBlank()) context.getString(R.string.logs_save_failed)
                    else context.getString(R.string.logs_save_failed_reason, s.message)
                )
                viewModel.consumeSaveState()
            }
            LogSaveState.Idle -> Unit
        }
    }

    LaunchedEffect(currentTab) { viewModel.open(currentTab) }
    val resetKind = viewModel.resetKind
    val reset = resetKind?.let(::resetCopy)
    val canExport = saveState == LogSaveState.Idle
    val filtersActive = currentState.query.levels.isNotEmpty() || currentState.query.uids.isNotEmpty() ||
        currentState.query.tags.isNotEmpty()

    Scaffold(
        modifier = modifier.windowInsetsPadding(rememberCouiImeInsets()),
        topBar = {
            Column {
                LargeTopAppBar(
                    title = { BasicText(stringResource(R.string.logs_title), style = LocalCouiTextStyle.current) },
                    navigationIcon = {
                        if (onNavigateBack != null) {
                            LogToolbarButton(Icons.AutoMirrored.Rounded.ArrowBack, R.string.back, onClick = onNavigateBack)
                        }
                    },
                    windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    actions = {
                        LogToolbarButton(
                            Icons.Rounded.Tune,
                            R.string.logs_filter,
                            tint = if (filtersActive) CouiTheme.colorScheme.accentOnSurface else CouiTheme.colorScheme.onSurface,
                        ) {
                            filterVisible.value = true
                            viewModel.loadFacets(currentTab)
                        }
                        if (viewModel.canSaveArchive) {
                            LogToolbarButton(Icons.Rounded.IosShare, R.string.logs_share, enabled = canExport) { launchSave(share = true) }
                            LogToolbarButton(Icons.Rounded.SaveAlt, R.string.logs_save, enabled = canExport) { launchSave(share = false) }
                        }
                        LogActions(
                            state = currentState,
                            listState = listState,
                            tab = currentTab,
                            rawView = rawView,
                            resetLabel = reset?.label,
                            onRawView = { rawView = !rawView },
                            onTop = { viewModel.jumpToOldest(currentTab) },
                            onBottom = { viewModel.jumpToNewest(currentTab) },
                            onReset = { confirmReset = true },
                            onRefresh = { viewModel.refresh(currentTab) },
                            onCopy = { copyToClipboard(context, it) },
                            onSettings = { settingsVisible.value = true },
                        )
                    },
                )
                key(currentTab) {
                    CouiSearchField(
                        query = currentState.query.text,
                        onQueryChange = { viewModel.setQuery(currentTab, it) },
                        placeholder = stringResource(R.string.logs_search_hint),
                        showIdlePlaceholder = true,
                    )
                }
                if (hasVerboseStream) LogSourceToggle(currentTab) { currentTab = it }
            }
        },
        floatingActionButton = {
            SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter)) { data ->
                Row(
                    modifier = Modifier.padding(12.dp).background(CouiTheme.colorScheme.menuSurface, CouiShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(text = data.visuals.message, kind = CouiTextKind.ItemSummary, modifier = Modifier.weight(1f))
                    data.visuals.actionLabel?.let { label ->
                        Button(text = label, onClick = data::performAction, style = CouiButtonStyle.Transparent)
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WindowCounter(currentState) { viewModel.selectPart(currentTab, it) }
            LogPane(
                tab = currentTab,
                viewModel = viewModel,
                listState = listState,
                wordWrap = wordWrap,
                rawView = rawView,
                onOpenTrace = onOpenTrace,
            )
        }
    }

    LogFilterSheet(
        visible = filterVisible,
        state = currentState,
        onToggleLevel = { viewModel.toggleLevel(currentTab, it) },
        onToggleWriter = { viewModel.toggleWriter(currentTab, it) },
        writerLabel = { currentState.writerNames[it] ?: it.toString() },
        onToggleTag = { viewModel.toggleTag(currentTab, it) },
        onClear = { viewModel.clearFilter(currentTab) },
    )

    LogSettingsSheet(
        visible = settingsVisible,
        viewModel = viewModel,
        wordWrap = wordWrap,
        onSave = {
            settingsVisible.value = false
            launchSave(share = false)
        },
        onReset = {
            settingsVisible.value = false
            confirmReset = true
        },
    )

    if (reset != null) {
        val copy = reset
        val done = stringResource(copy.done)
        val failed = stringResource(copy.unreachable)
        val backdrop = rememberCouiWindowBackdrop()
        Dialog(
            visible = confirmReset,
            onDismissRequest = { confirmReset = false },
            title = stringResource(copy.title),
            message = stringResource(copy.body),
            confirmAction = CouiDialogAction(stringResource(copy.confirm), {
                confirmReset = false
                viewModel.reset(currentTab) { ok ->
                    scope.launch { snackbars.showSnackbar(if (ok) done else failed) }
                }
            }),
            dismissAction = CouiDialogAction(stringResource(R.string.logs_cancel), { confirmReset = false }),
            backdrop = backdrop,
            material = if (backdrop != null && CouiDialogDefaults.isMaterialSupported()) {
                CouiDialogDefaults.material(CouiTheme.isDark)
            } else null,
        )
    }
}

@Composable
private fun LogActions(
    state: LogPaneState,
    listState: LazyListState,
    tab: LogTab,
    rawView: Boolean,
    resetLabel: Int?,
    onRawView: () -> Unit,
    onTop: () -> Unit,
    onBottom: () -> Unit,
    onReset: () -> Unit,
    onRefresh: () -> Unit,
    onCopy: (String) -> Unit,
    onSettings: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val ready = state.status is LogStatus.Ready
    val canCopy = ready && listState.layoutInfo.visibleItemsInfo.any {
        val row = state.rows.getOrNull(it.index)
        row != null && row !is LogRow.DayBreak
    }
    val source = stringResource(if (tab == LogTab.VERBOSE) R.string.logs_source_full else R.string.logs_source_modules)
    val part = if (state.parts.isEmpty()) null else stringResource(R.string.logs_part, state.partIndex + 1, state.parts.size)
    val range = logWindowLabel(state)
    val secondaryActions = listOf(
        CouiMenuItem(R.string.logs_settings, stringResource(R.string.logs_settings)),
        CouiMenuItem(R.string.logs_refresh, stringResource(R.string.logs_refresh), enabled = !state.refreshing),
        CouiMenuItem(R.string.logs_copy, stringResource(R.string.logs_copy), enabled = canCopy),
        CouiMenuItem(R.string.logs_copy_diagnostics, stringResource(R.string.logs_copy_diagnostics), enabled = canCopy),
    )
    val items = buildList {
        add(CouiMenuItem(R.string.logs_raw_view, stringResource(R.string.logs_raw_view), selected = rawView))
        add(CouiMenuItem(R.string.logs_jump_oldest, stringResource(R.string.logs_jump_oldest), enabled = ready, dividerBefore = true))
        add(CouiMenuItem(R.string.logs_jump_newest, stringResource(R.string.logs_jump_newest), enabled = ready))
        if (resetLabel != null) add(CouiMenuItem(resetLabel, stringResource(resetLabel), dividerBefore = true))
        add(CouiMenuItem(R.string.logs_actions, stringResource(R.string.logs_other_actions), dividerBefore = true,
            children = secondaryActions))
    }
    Box {
        LogToolbarButton(Icons.Rounded.MoreHoriz, R.string.logs_actions) { expanded = true }
        Menu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = items,
            onItemClick = { item ->
                expanded = false
                when (item.value) {
                    R.string.logs_raw_view -> onRawView()
                    R.string.logs_jump_oldest -> onTop()
                    R.string.logs_jump_newest -> onBottom()
                    resetLabel -> onReset()
                    R.string.logs_refresh -> onRefresh()
                    R.string.logs_settings -> onSettings()
                    R.string.logs_copy, R.string.logs_copy_diagnostics -> {
                        val rows = listState.layoutInfo.visibleItemsInfo.mapNotNull { state.rows.getOrNull(it.index) }
                        val text = rows.toClipboardText()
                        if (text.isBlank()) return@Menu
                        val header = if (item.value == R.string.logs_copy_diagnostics) {
                            listOfNotNull(source, part, range).joinToString(" · ", postfix = "\n\n")
                        } else ""
                        onCopy(header + text)
                    }
                }
            },
            offset = DpOffset(0.dp, 4.dp),
        )
    }
}

@Composable
internal fun LogToolbarButton(
    icon: ImageVector,
    label: Int,
    enabled: Boolean = true,
    tint: Color = CouiTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    val description = stringResource(label)
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(onClick = onClick, enabled = enabled) {
            LogIcon(icon, description, tint = tint)
        }
    } else {
        CouiIconAction(icon, description, tint, enabled, onClick)
    }
}

@Composable
private fun LogIcon(
    icon: ImageVector,
    description: String?,
    modifier: Modifier = Modifier.size(24.dp),
    tint: Color = CouiTheme.colorScheme.onSurfaceVariant,
) {
    Image(icon, description, modifier, colorFilter = ColorFilter.tint(tint))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogPane(
    tab: LogTab,
    viewModel: LogsViewModel,
    listState: LazyListState,
    wordWrap: Boolean,
    rawView: Boolean,
    onOpenTrace: (String) -> Unit,
) {
    val inlineTraces by viewModel.tracesInline.collectAsStateWithLifecycle()
    val state by viewModel.state(tab).collectAsStateWithLifecycle()
    val pan = rememberLogPan()
    val context = LocalContext.current

    // The pan extent is a running maximum over the rows measured so far, so it is reset only when
    // the whole reading changes — not while paging, which would snap the offset back mid-scroll.
    LaunchedEffect(tab, wordWrap, rawView, state.query) { pan.reset() }

    LaunchedEffect(listState, state.scroll?.token) {
        val command = state.scroll ?: return@LaunchedEffect
        if (state.rows.isNotEmpty()) {
            val index = command.position.coerceIn(0, state.rows.lastIndex)
            listState.scrollToItem(index)
            if (command.position == state.rows.lastIndex) {
                val layout = listState.layoutInfo
                val row = layout.visibleItemsInfo.lastOrNull()
                if (row?.index == index) {
                    val overflow = row.offset + row.size + layout.afterContentPadding - layout.viewportEndOffset
                    if (overflow > 0) listState.scrollBy(overflow.toFloat())
                }
            }
        }
    }

    // Extending the window is driven by where the viewport actually is rather than by a scroll
    // callback, so a fling that overshoots several hundred rows still triggers exactly one step.
    LaunchedEffect(listState, tab) {
        snapshotFlow {
                Triple(
                    listState.firstVisibleItemIndex,
                    listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0,
                    listState.layoutInfo.totalItemsCount,
                )
            }
            .collect { (first, last, total) ->
                if (total > 0) viewModel.onVisibleRows(tab, first, last, total)
            }
    }

    // Live tail: while the reader is following the newest line of the live part, poll for new lines
    // on a timer so the log grows on screen without a manual pull — a continuously collected log is
    // only useful if the screen actually keeps up with it. Quiet (no refresh spinner) through
    // viewModel.tail, and it pauses the instant they scroll up to read history (atNewest goes false)
    // or step back to an older rotated part, so it never yanks the view out from under them.
    LaunchedEffect(tab) {
        while (true) {
            kotlinx.coroutines.delay(LIVE_TAIL_INTERVAL_MS)
            val s = viewModel.state(tab).value
            if (
                s.status is LogStatus.Ready &&
                    s.windowLast >= s.visibleLines &&
                    !listState.canScrollForward &&
                    !listState.isScrollInProgress &&
                    s.partIndex >= s.parts.lastIndex
            ) {
                viewModel.tail(tab)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        ActiveFilterRow(
            state = state,
            onClearTag = { viewModel.toggleTag(tab, it) },
            onClearLevel = { viewModel.toggleLevel(tab, it) },
            onClearWriter = { viewModel.toggleWriter(tab, it) },
            writerLabel = { state.writerNames[it] ?: it.toString() },
        )

        if (state.droppedLeading > 0) {
            Text(
                text = stringResource(R.string.logs_dropped, state.droppedLeading),
                kind = CouiTextKind.GroupFooter,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }

        val scanning = state.status as? LogStatus.Scanning
        if (scanning != null) {
            LinearProgressIndicator(
                progress = { scanning.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
            )
        }

        Box(Modifier.fillMaxSize()) {
            when (val status = state.status) {
                is LogStatus.DaemonUnavailable ->
                    LogEmptyState(
                        Icons.Rounded.CloudOff,
                        stringResource(R.string.logs_state_daemon_title),
                        stringResource(R.string.logs_state_daemon_body),
                    )
                is LogStatus.NoLogFile ->
                    LogEmptyState(
                        Icons.AutoMirrored.Rounded.Article,
                        stringResource(R.string.logs_state_nofile_title),
                        stringResource(R.string.logs_state_nofile_body),
                    )
                is LogStatus.Empty ->
                    LogEmptyState(
                        Icons.AutoMirrored.Rounded.Article,
                        stringResource(R.string.logs_state_empty_title),
                        stringResource(R.string.logs_state_empty_body),
                    )
                is LogStatus.NoMatches ->
                    LogEmptyState(
                        Icons.Rounded.SearchOff,
                        stringResource(R.string.logs_state_nomatches_title),
                        stringResource(R.string.logs_state_nomatches_body),
                    )
                is LogStatus.ReadFailed ->
                    LogEmptyState(
                        Icons.Rounded.WarningAmber,
                        stringResource(R.string.logs_state_failed_title),
                        stringResource(R.string.logs_state_failed_body, status.message ?: ""),
                    )
                is LogStatus.Loading ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                else ->
                    LogList(
                        tab = tab,
                        viewModel = viewModel,
                        state = state,
                        listState = listState,
                        pan = pan,
                        wordWrap = wordWrap,
                        rawView = rawView,
                        onCopy = { copyToClipboard(context, it) },
                        inlineTraces = inlineTraces,
                        onOpenTrace = onOpenTrace,
                    )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LogList(
    tab: LogTab,
    viewModel: LogsViewModel,
    state: LogPaneState,
    listState: LazyListState,
    pan: LogPan,
    wordWrap: Boolean,
    rawView: Boolean,
    onCopy: (String) -> Unit,
    inlineTraces: Boolean,
    onOpenTrace: (String) -> Unit,
) {
    // The horizontal gesture goes on the container, not on the list and not on the rows: the list
    // then owns vertical extent exclusively and each row's sideways extent depends only on its own
    // intrinsic width, so nothing is recomputed as the reader scrolls.
    val gesture = panGesture(pan)
    key(state.parts.getOrNull(state.partIndex)) {
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh(tab) },
            modifier = if (wordWrap) Modifier else gesture,
        ) {
            // Text here is selectable the way text anywhere else on the platform is: long press
            // and drag. The rows must therefore leave the long press alone — see LogRows, where
            // copying a whole line is the double tap.
            SelectionContainer {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Keyed by absolute line number. That is what lets the window be extended
                    // upwards without the viewport lurching: the list re-resolves its first visible
                    // item by key after rows are inserted above it.
                    items(state.rows, key = { it.key }) { row ->
                        LogRowItem(
                            row = row,
                            wordWrap = wordWrap,
                            rawView = rawView,
                            pan = pan,
                            query = state.query.text,
                            inlineTraces = inlineTraces,
                            onTagClick = { viewModel.toggleTag(tab, it) },
                            onCopy = onCopy,
                            onOpenTrace = onOpenTrace,
                        )
                    }
                }
            }
        }

    }
}

@Composable
private fun LogSourceToggle(tab: LogTab, onSelect: (LogTab) -> Unit) {
    val colors = CouiTheme.colorScheme
    val shape = CouiShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LogTab.entries.forEach { option ->
            val selected = option == tab
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(shape)
                    .then(if (selected) Modifier.background(CouiPageDefaults.themeColors().card)
                        else Modifier.border(1.dp, colors.outlineVariant, shape))
                    .selectable(selected, role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(if (option == LogTab.MODULES) R.string.logs_source_modules else R.string.logs_source_full),
                    kind = if (selected) CouiTextKind.GroupTitle else CouiTextKind.ItemSummary,
                    color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * What the log is currently narrowed to, as chips that undo themselves.
 *
 * A filter that is only visible inside the sheet that set it is a filter people forget they applied
 * and then read a log that is quietly missing most of its lines. Stating the tag here is also what
 * lets every row stop repeating it.
 */
@Composable
private fun ActiveFilterRow(
    state: LogPaneState,
    onClearTag: (String) -> Unit,
    onClearLevel: (LogLevel) -> Unit,
    onClearWriter: (Int) -> Unit,
    writerLabel: (Int) -> String,
) {
    if (state.query.tags.isEmpty() && state.query.levels.isEmpty() && state.query.uids.isEmpty()) return

    Row(
        modifier =
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.query.tags.sorted().forEach { tag ->
            ActiveFilterPill(tag, Icons.AutoMirrored.Rounded.Label, R.string.logs_filter_clear_tag) { onClearTag(tag) }
        }
        // Its own avatar, not the tag's: these chips sit side by side and say different things, so
        // wearing the same mark would leave the row reading as a list of tags, one of which is an
        // application.
        state.query.uids.sorted().forEach { uid ->
            ActiveFilterPill(writerLabel(uid), Icons.Rounded.Apps, R.string.logs_filter_clear_writer) { onClearWriter(uid) }
        }
        state.query.levels.sortedBy { it.ordinal }.forEach { level ->
            ActiveFilterPill(level.name, null, R.string.logs_filter_clear_level) { onClearLevel(level) }
        }
    }
}

@Composable
private fun ActiveFilterPill(label: String, icon: ImageVector?, clearLabel: Int, onClear: () -> Unit) {
    val colors = CouiTheme.colorScheme
    Row(
        modifier = Modifier.clip(CouiCapsuleShape).background(colors.container)
            .clickable(role = Role.Button, onClickLabel = stringResource(clearLabel), onClick = onClear)
            .heightIn(min = 48.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) LogIcon(icon, null, Modifier.size(16.dp), tint = colors.accentOnSurface)
        Text(text = label, kind = CouiTextKind.GroupTitle, color = colors.accentOnSurface, maxLines = 1)
        LogIcon(Icons.Rounded.Close, null, Modifier.size(16.dp), tint = colors.accentOnSurface)
    }
}

/**
 * Everything about the log that is a setting rather than a filter.
 *
 * Rows the host cannot back are simply absent.
 */
@Composable
private fun LogSettingsSheet(
    visible: MutableState<Boolean>,
    viewModel: LogsViewModel,
    wordWrap: Boolean,
    onSave: () -> Unit,
    onReset: () -> Unit,
) {
    val enabled by viewModel.verboseEnabled.collectAsStateWithLifecycle()
    val enforced by viewModel.verboseEnforced.collectAsStateWithLifecycle()
    val inlineTraces by viewModel.tracesInline.collectAsStateWithLifecycle()
    val resetKind = viewModel.resetKind

    BottomSheet(
        visible = visible,
        titleContent = { Text(text = stringResource(R.string.logs_settings), kind = CouiTextKind.SheetTitle) },
    ) {
        LocalDialogLocalizer.current {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                LogSetting(R.string.logs_word_wrap, wordWrap, viewModel::setWordWrap)
                LogSetting(R.string.logs_traces_inline, inlineTraces, viewModel::setTracesInline, R.string.logs_traces_inline_summary)
                if (viewModel.canConfigureVerbose) {
                    LogSetting(
                        R.string.logs_verbose_switch, enabled, viewModel::setVerbose, R.string.logs_verbose_summary,
                        warning = if (enforced) R.string.logs_verbose_enforced else null,
                    )
                }
                if (viewModel.canSaveArchive || resetKind != null) Divider()
                if (viewModel.canSaveArchive) {
                    Item(
                        onClick = onSave,
                        summary = { Text(text = stringResource(R.string.logs_save_summary), kind = CouiTextKind.ItemSummary) },
                        icon = { LogIcon(Icons.Rounded.Save, null) },
                    ) { Text(text = stringResource(R.string.logs_save), kind = CouiTextKind.ItemTitle) }
                }
                if (resetKind != null) {
                    val copy = resetCopy(resetKind)
                    Item(
                        onClick = onReset,
                        summary = { Text(text = stringResource(copy.summary), kind = CouiTextKind.ItemSummary) },
                        icon = { LogIcon(copy.icon, null) },
                    ) { Text(text = stringResource(copy.label), kind = CouiTextKind.ItemTitle) }
                }
            }
        }
    }
}

@Composable
private fun LogSetting(title: Int, checked: Boolean, onChange: (Boolean) -> Unit, summary: Int? = null, warning: Int? = null) {
    Item(
        modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
        summary = summary?.let {
            {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = stringResource(it), kind = CouiTextKind.ItemSummary)
                    if (warning != null) {
                        Text(text = stringResource(warning), kind = CouiTextKind.ItemSummary, color = CouiTheme.colorScheme.accentOnSurface)
                    }
                }
            }
        },
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    ) { Text(text = stringResource(title), kind = CouiTextKind.ItemTitle) }
}

/**
 * Drag the counter sideways to move between rotated parts.
 *
 * The chevrons beside the counter are the discoverable way to do it; this is the fast one, and it
 * goes on the header rather than on the log because nothing else in the header wants a horizontal
 * drag. Dragging leftwards moves to the newer part, the way a carousel does.
 */
@Composable
private fun Modifier.partSwipe(state: LogPaneState, onSelectPart: (Int) -> Unit): Modifier {
    if (state.parts.size < 2) return this
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    var travelled by remember(state.partIndex) { mutableFloatStateOf(0f) }
    // Dragging leftwards moves forward the way a carousel does — which in a right-to-left language
    // means dragging *rightwards*. The sign, not the thresholds, is what has to flip.
    val forward = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f

    val scroll = rememberScrollableState { delta ->
        travelled += delta * forward
        when {
            travelled <= -threshold && state.partIndex < state.parts.lastIndex -> {
                onSelectPart(state.partIndex + 1)
                travelled = 0f
            }
            travelled >= threshold && state.partIndex > 0 -> {
                onSelectPart(state.partIndex - 1)
                travelled = 0f
            }
        }
        delta
    }
    return this.scrollable(scroll, Orientation.Horizontal)
}

/**
 * Which lines are on screen, and which rotated part they come from.
 *
 * This line is the only place that says where you are in the file, so it is also where you move
 * between files. The chevrons carry that: they say how many parts there are and which one is up.
 *
 * The range follows the **viewport**, not the loaded window. "Which lines am I looking at" is what
 * a line counter is read to answer; the window's bounds answer a question about paging.
 */
@Composable
private fun logWindowLabel(state: LogPaneState): String? =
    when {
        state.status is LogStatus.Ready || state.status is LogStatus.Scanning ->
            if (state.filtered)
                pluralStringResource(
                    R.plurals.logs_matches,
                    state.visibleLines,
                    state.visibleLines,
                )
            else
                stringResource(
                    R.string.logs_window,
                    state.visibleFirst.coerceAtLeast(1),
                    state.visibleLast.coerceAtLeast(state.visibleFirst),
                    state.totalLines,
                )
        state.status is LogStatus.Loading -> stringResource(R.string.logs_loading)
        else -> null
    }

@Composable
private fun WindowCounter(state: LogPaneState, onSelectPart: (Int) -> Unit) {
    val text = logWindowLabel(state)
    val parts = state.parts.size
    if (text == null && parts < 2) return
    Row(
        modifier = Modifier.fillMaxWidth().partSwipe(state, onSelectPart),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (parts > 1) {
            // Older is to the left, the way earlier is to the left of later everywhere else.
            PartStep(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                descriptionRes = R.string.logs_part_older,
                enabled = state.partIndex > 0,
                onClick = { onSelectPart(state.partIndex - 1) },
            )
        }
        val part = if (parts > 1) stringResource(R.string.logs_part, state.partIndex + 1, parts) else null
        Text(
            modifier = Modifier.weight(1f),
            text = listOfNotNull(text, part).joinToString(" · "),
            kind = CouiTextKind.GroupFooter,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (parts > 1) {
            PartStep(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                descriptionRes = R.string.logs_part_newer,
                enabled = state.partIndex < parts - 1,
                onClick = { onSelectPart(state.partIndex + 1) },
            )
        }
    }
}

/** One step between parts. Dimmed rather than removed at an end, so the row never reflows. */
@Composable
private fun PartStep(
    icon: ImageVector,
    descriptionRes: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    CouiIconAction(
        icon, stringResource(descriptionRes),
        tint = if (enabled) CouiTheme.colorScheme.accentOnSurface else CouiTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
        enabled = enabled,
        onClick = onClick,
    )
}

/**
 * The nothing-to-show states — unreachable source, no log file, empty file, no matches, read
 * failure — each with its own icon and sentence.
 *
 * Rendered here rather than as a line pushed into the log list, so that "the source is down" cannot
 * arrive looking like a line the source wrote.
 */
@Composable
private fun LogEmptyState(icon: ImageVector, title: String, body: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LogIcon(icon, null)
        Spacer(Modifier.height(12.dp))
        Text(text = title, kind = CouiTextKind.ItemTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            kind = CouiTextKind.ItemSummary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LogFilterSheet(
    visible: MutableState<Boolean>,
    state: LogPaneState,
    onToggleLevel: (LogLevel) -> Unit,
    onToggleWriter: (Int) -> Unit,
    writerLabel: (Int) -> String,
    onToggleTag: (String) -> Unit,
    onClear: () -> Unit,
) {
    BottomSheet(
        visible = visible,
        titleContent = { Text(text = stringResource(R.string.logs_filter), kind = CouiTextKind.SheetTitle) },
        trailingButton = CouiSheetButton(onClick = onClear, label = stringResource(R.string.logs_filter_clear)),
        scrollableContent = false,
    ) {
        LocalDialogLocalizer.current {
            val facets = state.facets
            val writers = facets?.writers.orEmpty().filter { it.count > 0 || it.uid in state.query.uids }
            val tags = facets?.tags.orEmpty().filter { it.second > 0 || it.first in state.query.tags }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(text = stringResource(R.string.logs_filter_levels), kind = CouiTextKind.GroupTitle)
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LogLevel.selectable.forEach { level ->
                            val selected = level in state.query.levels
                            FacetPill(
                                label = level.char.toString(),
                                selected = selected,
                                enabled = facets == null || (facets.levels[level] ?: 0) > 0 || selected,
                                onToggle = { onToggleLevel(level) },
                            )
                        }
                    }
                }
                if (writers.isNotEmpty()) {
                    item {
                        Text(text = stringResource(R.string.logs_filter_writers), kind = CouiTextKind.GroupTitle)
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            writers.forEach { writer ->
                                FacetPill(
                                    label = writerLabel(writer.uid),
                                    count = writer.count,
                                    selected = writer.uid in state.query.uids,
                                    onToggle = { onToggleWriter(writer.uid) },
                                )
                            }
                        }
                    }
                }
                item {
                    Text(text = stringResource(R.string.logs_filter_tags), kind = CouiTextKind.GroupTitle)
                }
                if (tags.isEmpty()) {
                    item {
                        val message = when {
                            state.status is LogStatus.DaemonUnavailable -> R.string.logs_state_daemon_title
                            facets == null && (state.status is LogStatus.Ready || state.status is LogStatus.Loading || state.status is LogStatus.Scanning) -> R.string.logs_filter_scanning
                            else -> R.string.logs_filter_none
                        }
                        Text(text = stringResource(message), kind = CouiTextKind.ItemSummary)
                    }
                } else {
                    items(tags, key = { it.first }) { (tag, count) ->
                        FacetPill(
                            label = tag,
                            count = count,
                            selected = tag in state.query.tags,
                            onToggle = { onToggleTag(tag) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FacetPill(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    count: Int? = null,
    enabled: Boolean = true,
) {
    val colors = CouiTheme.colorScheme
    val textColor = when {
        selected -> colors.onAccent
        enabled -> colors.onSurface
        else -> colors.onSurfaceVariant.copy(alpha = 0.5f)
    }
    Row(
        modifier = Modifier.heightIn(min = 48.dp)
            .clip(CouiCapsuleShape)
            .background(if (selected) colors.accent else colors.container)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = label, kind = CouiTextKind.GroupTitle, color = textColor, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (count != null) Text(text = count.toString(), kind = CouiTextKind.GroupFooter, color = textColor)
    }
}

/** The copy and icon for a reset row/dialog, chosen by which reset the host offers. */
private class ResetCopy(
    val label: Int,
    val summary: Int,
    val title: Int,
    val body: Int,
    val confirm: Int,
    val done: Int,
    val unreachable: Int,
    val icon: ImageVector,
)

private fun resetCopy(kind: LogResetKind): ResetCopy =
    when (kind) {
        LogResetKind.ROTATE ->
            ResetCopy(
                label = R.string.logs_rotate,
                summary = R.string.logs_rotate_summary,
                title = R.string.logs_rotate_title,
                body = R.string.logs_rotate_body,
                confirm = R.string.logs_rotate_confirm,
                done = R.string.logs_rotate_done,
                unreachable = R.string.logs_rotate_unreachable,
                icon = Icons.Rounded.RestartAlt,
            )
        LogResetKind.CLEAR ->
            ResetCopy(
                label = R.string.logs_clear,
                summary = R.string.logs_clear_summary,
                title = R.string.logs_clear_title,
                body = R.string.logs_clear_body,
                confirm = R.string.logs_clear_confirm,
                done = R.string.logs_clear_done,
                unreachable = R.string.logs_clear_unreachable,
                icon = Icons.Rounded.DeleteSweep,
            )
    }

/** How often the live tail polls for new lines while the reader is following the end. */
private const val LIVE_TAIL_INTERVAL_MS = 2_000L

private fun shareFile(context: Context, uri: Uri, mimeType: String) {
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
