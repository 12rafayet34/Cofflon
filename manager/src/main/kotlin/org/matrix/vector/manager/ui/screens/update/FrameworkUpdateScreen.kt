package org.matrix.vector.manager.ui.screens.update

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import org.matrix.vector.ui.components.CircularProgressIndicator
import org.matrix.vector.ui.components.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonDefaults
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.sheet.BottomSheet
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.LargeTopAppBar
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import org.matrix.vector.ipc.IFrameworkInstallReceiver
import org.matrix.vector.manager.R
import org.matrix.vector.manager.data.github.CanaryArtifact
import org.matrix.vector.manager.data.github.FrameworkRelease
import org.matrix.vector.manager.data.github.GitHubRepository
import org.matrix.vector.manager.data.github.ZipVariant
import org.matrix.vector.manager.data.repository.CatalogStatus
import org.matrix.vector.manager.data.repository.FlashStep
import org.matrix.vector.manager.data.repository.FrameworkUpdateState
import org.matrix.vector.manager.data.repository.ReleaseDirection
import org.matrix.vector.manager.data.repository.divergesFrom
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.manager.ui.screens.home.DiagnosticAction
import org.matrix.vector.manager.ui.screens.web.fetchStoreSubresource
import org.matrix.vector.manager.ui.screens.web.forWebView
import org.matrix.vector.ui.R as UiR
import org.matrix.vector.ui.locale.currentLocale
import org.matrix.vector.ui.store.StoreHtmlPane
import org.matrix.vector.ui.store.TonalCard
import org.matrix.vector.ui.store.releaseMarkdownToHtml
import org.matrix.vector.ui.theme.LogLine
import org.matrix.vector.ui.update.formatSize

@Composable
fun FrameworkUpdateScreen(
    openOnVersionCode: Long? = null,
    onNavigateBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    viewModel: FrameworkUpdateViewModel = viewModel(),
) {
    LaunchedEffect(openOnVersionCode) { openOnVersionCode?.let(viewModel::select) }
    val update by viewModel.update.collectAsStateWithLifecycle()
    val flash by viewModel.flash.collectAsStateWithLifecycle()
    val lines by viewModel.lines.collectAsStateWithLifecycle()
    val chosenZip by viewModel.chosenZip.collectAsStateWithLifecycle()
    val root by viewModel.root.collectAsStateWithLifecycle()
    val release by viewModel.selected.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val installedVersion by viewModel.installedVersion.collectAsStateWithLifecycle()
    val installedStamp by viewModel.installedStamp.collectAsStateWithLifecycle()
    val retrying by viewModel.retrying.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val versionsOpen = remember { mutableStateOf(false) }
    val showLog = flash !is FlashStep.Idle && (flash !is FlashStep.Downloading || lines.isNotEmpty())

    VersionsSheet(history, update, release, versionsOpen, viewModel::select)
    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { BasicText(stringResource(R.string.update_title), style = LocalCouiTextStyle.current) },
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                navigationIcon = {
                    DiagnosticAction(Icons.AutoMirrored.Rounded.ArrowBack, R.string.back, onClick = onNavigateBack)
                },
                actions = {
                    DiagnosticAction(Icons.Rounded.History, R.string.update_versions, enabled = history.isNotEmpty()) {
                        versionsOpen.value = true
                    }
                    release?.htmlUrl?.let { url ->
                        DiagnosticAction(Icons.AutoMirrored.Rounded.OpenInNew, UiR.string.store_open_release) { onOpenUrl(url) }
                    }
                },
            )
        },
        bottomBar = {
            if (flash !is FlashStep.Idle || chosenZip != null || !root.canFlash) {
                TonalCard(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    UpdateControls(
                        zips = release?.zips.orEmpty(),
                        chosen = chosenZip,
                        onChoose = viewModel::chooseVariant,
                        direction = direction,
                        diverged = update.divergesFrom(release),
                        canFlash = chosenZip?.downloadUrl != null && root.canFlash && update.installedVersionCode > 0,
                        root = root,
                        flash = flash,
                        onFlash = viewModel::flash,
                        onCancelDownload = viewModel::cancelDownload,
                        onReboot = { scope.launch { viewModel.reboot() } },
                        onDismiss = viewModel::acknowledge,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).padding(horizontal = 12.dp).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TonalCard {
                val unavailable = stringResource(R.string.settings_unavailable)
                ValueRow(stringResource(R.string.info_framework_version), installedVersion ?: unavailable)
                Divider()
                ValueRow(stringResource(R.string.update_build_stamp), installedStamp?.takeIf { it.isNotBlank() } ?: unavailable)
                Divider()
                ValueRow(
                    stringResource(UiR.string.store_group_channel),
                    release?.let { channelLabel(it) } ?: unavailable,
                    titleDetail = release?.let { it.title.ifBlank { it.tag } },
                )
            }
            if (showLog) {
                TonalCard(Modifier.weight(1f)) { InstallLog(lines, flash is FlashStep.Done || flash is FlashStep.Failed) }
            } else {
                val notes = release?.notesMarkdown
                val html = remember(notes) { notes?.takeIf { it.isNotBlank() }?.let { releaseMarkdownToHtml(it, GitHubRepository.REPO_URL) } }
                val hasNotes = !retrying && update.catalogStatus != CatalogStatus.Pending && html != null
                TonalCard(if (hasNotes) Modifier.weight(1f) else Modifier) {
                    if (retrying || update.catalogStatus == CatalogStatus.Pending) {
                        CircularProgressIndicator(modifier = Modifier.padding(16.dp))
                    } else if (html != null) {
                        val http = ServiceLocator.http
                        Text(
                            text = stringResource(UiR.string.store_release_notes),
                            kind = CouiTextKind.ItemTitle,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                        )
                        StoreHtmlPane(
                            html = html,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            onOpenUrl = onOpenUrl,
                            fetchSubresource = remember(http) { { fetchStoreSubresource(http, it) } },
                            contextForWebView = { context, dark -> context.forWebView(dark) },
                        )
                    } else {
                        val message = when {
                            release != null -> R.string.update_no_notes
                            update.catalogStatus == CatalogStatus.Unavailable || openOnVersionCode != null -> R.string.update_catalog_unavailable
                            else -> R.string.update_none
                        }
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(text = stringResource(message), kind = CouiTextKind.ItemSummary)
                            if (release == null) {
                                Button(text = stringResource(R.string.retry), onClick = viewModel::retry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ValueRow(title: String, value: String, titleDetail: String? = null) {
    Item(summary = {
        val detail = if (titleDetail == null) value else "$titleDetail · $value"
        Text(text = detail, kind = CouiTextKind.ItemSummary, color = CouiTheme.colorScheme.onSurfaceVariant)
    }) {
        Text(text = title, kind = CouiTextKind.ItemTitle)
    }
}

@Composable
private fun InstallLog(lines: List<String>, terminal: Boolean) {
    val state = rememberLazyListState()
    LaunchedEffect(lines.size) {
        val lastVisible = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (lines.isNotEmpty() && lastVisible >= lines.size - 2) state.animateScrollToItem(lines.lastIndex)
    }
    if (lines.isEmpty() && terminal) {
        Text(text = stringResource(R.string.update_no_output), modifier = Modifier.padding(16.dp), kind = CouiTextKind.ItemSummary)
    } else {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            items(lines) { line ->
                BasicText(line, modifier = Modifier.horizontalScroll(rememberScrollState()),
                    style = LogLine.copy(color = CouiTheme.colorScheme.onSurface), maxLines = 1)
            }
        }
    }
}

@Composable
private fun UpdateControls(
    zips: List<CanaryArtifact>,
    chosen: CanaryArtifact?,
    onChoose: (ZipVariant) -> Unit,
    direction: ReleaseDirection,
    diverged: Boolean,
    canFlash: Boolean,
    root: RootState,
    flash: FlashStep,
    onFlash: () -> Unit,
    onCancelDownload: () -> Unit,
    onReboot: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (flash) {
            is FlashStep.Downloading -> {
                Text(text = stringResource(R.string.update_downloading, formatSize(flash.bytes), formatSize(flash.total)), kind = CouiTextKind.ItemTitle)
                if (flash.total > 0) {
                    LinearProgressIndicator(progress = { flash.bytes.toFloat() / flash.total }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Button(text = stringResource(R.string.update_cancel_download), onClick = onCancelDownload)
            }
            FlashStep.Flashing -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(text = stringResource(R.string.update_flashing), kind = CouiTextKind.ItemTitle)
            }
            FlashStep.Done -> {
                Column(Modifier.fillMaxWidth().clickable(onClick = onDismiss)) {
                    Text(text = stringResource(R.string.update_done), kind = CouiTextKind.ItemTitle)
                    Text(text = stringResource(R.string.update_reboot_why), kind = CouiTextKind.ItemSummary)
                }
                Button(text = stringResource(R.string.update_reboot), enabled = root.connected, onClick = onReboot)
            }
            is FlashStep.Failed -> {
                Text(text = failureText(flash.code), modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss), kind = CouiTextKind.ItemTitle)
                Button(text = stringResource(R.string.retry), enabled = canFlash, onClick = onFlash)
            }
            FlashStep.Idle -> {
                if (chosen != null) {
                    VariantRow(zips, chosen, onChoose)
                    val reason = when (chosen.variant) {
                        ZipVariant.Release -> UiR.string.update_variant_release_why
                        ZipVariant.Debug -> UiR.string.update_variant_debug_why
                        else -> null
                    }
                    reason?.let { Text(text = stringResource(it), kind = CouiTextKind.ItemSummary) }
                }
                if (diverged) Text(text = stringResource(R.string.update_diverged), kind = CouiTextKind.ItemSummary)
                if (direction == ReleaseDirection.Older) {
                    Text(text = stringResource(R.string.update_rollback_warning), kind = CouiTextKind.ItemSummary)
                }
                if (chosen != null) {
                    val label = when (direction) {
                        ReleaseDirection.Newer -> R.string.update_install
                        ReleaseDirection.Installed -> if (root.connected) R.string.update_reinstall else R.string.update_install
                        ReleaseDirection.Older -> R.string.update_rollback
                    }
                    Button(
                        modifier = Modifier.align(Alignment.End),
                        text = stringResource(label),
                        style = CouiButtonStyle.Primary,
                        enabled = canFlash,
                        colors = CouiButtonDefaults.primaryColors().copy(
                            disabledContent = CouiTheme.colorScheme.onSurfaceVariant,
                        ),
                        onClick = onFlash,
                    )
                }
                root.label()?.let { Text(text = it, kind = CouiTextKind.ItemSummary) }
            }
        }
    }
}

@Composable
private fun VariantRow(zips: List<CanaryArtifact>, chosen: CanaryArtifact, onChoose: (ZipVariant) -> Unit) {
    val anchor = rememberCouiMenuAnchor()
    var expanded by remember { mutableStateOf(false) }
    val hasChoices = zips.size > 1
    Item(
        modifier = Modifier.couiMenuAnchor(anchor),
        onClick = if (hasChoices) ({ anchor.open { expanded = true } }) else null,
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = formatSize(chosen.sizeInBytes), kind = CouiTextKind.ItemSummary)
                if (hasChoices) Image(CouiIcons.Outlined.Next, null, Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurfaceVariant))
            }
        },
    ) { Text(text = variantLabel(chosen), kind = CouiTextKind.ItemTitle) }
    if (hasChoices) {
        Menu(
            anchor = anchor,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = zips.sortedBy { it.variant.ordinal }.map { zip ->
                CouiMenuItem(zip.variant, "${variantLabel(zip)} · ${formatSize(zip.sizeInBytes)}", selected = zip == chosen)
            },
            onItemClick = { expanded = false; onChoose(it.value) },
        )
    }
}

@Composable
private fun variantLabel(zip: CanaryArtifact): String = when (zip.variant) {
    ZipVariant.Release -> stringResource(UiR.string.update_variant_release)
    ZipVariant.Debug -> stringResource(UiR.string.update_variant_debug)
    ZipVariant.Other -> zip.name
}

@Composable
private fun failureText(code: Int): String = when (code) {
    IFrameworkInstallReceiver.INSTALL_NO_ROOT -> stringResource(R.string.update_no_root)
    IFrameworkInstallReceiver.INSTALL_NOT_EXECUTED -> stringResource(R.string.update_failed_start)
    IFrameworkInstallReceiver.INSTALL_NO_SUCH_FILE -> stringResource(R.string.update_failed_download)
    else -> stringResource(R.string.update_failed_exit, code)
}

@Composable
private fun VersionsSheet(
    history: List<FrameworkRelease>,
    update: FrameworkUpdateState,
    selected: FrameworkRelease?,
    visible: MutableState<Boolean>,
    onSelect: (FrameworkRelease) -> Unit,
) {
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, currentLocale())
    BottomSheet(
        visible = visible,
        titleContent = { Text(text = stringResource(R.string.update_versions), kind = CouiTextKind.SheetTitle) },
    ) {
        Column(Modifier.padding(12.dp)) {
            TonalCard {
                history.forEachIndexed { index, release ->
                    if (index > 0) Divider()
                    val status = when {
                        update.divergesFrom(release) -> stringResource(R.string.update_same_number)
                        release.versionCode == update.installedVersionCode -> stringResource(R.string.update_installed)
                        release.versionCode < update.installedVersionCode -> stringResource(R.string.update_older)
                        else -> null
                    }
                    val detail = listOfNotNull(dateFormat.format(Date(release.epochSeconds * 1000)), channelLabel(release), status)
                        .joinToString("  ·  ")
                    Item(
                        onClick = { onSelect(release); visible.value = false },
                        trailing = {
                            if (release.tag == selected?.tag) {
                                Image(Icons.Rounded.Check, null, Modifier.size(20.dp),
                                    colorFilter = ColorFilter.tint(CouiTheme.colorScheme.accentOnSurface))
                            }
                        },
                        summary = { Text(text = detail, kind = CouiTextKind.ItemSummary) },
                    ) { Text(text = release.title.ifBlank { release.tag }, kind = CouiTextKind.ItemTitle) }
                }
            }
        }
    }
}

@Composable
private fun channelLabel(release: FrameworkRelease): String =
    stringResource(if (release.isCanary) R.string.update_channel_canary else R.string.update_channel_release)
