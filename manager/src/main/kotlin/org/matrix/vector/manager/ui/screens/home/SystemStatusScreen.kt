package org.matrix.vector.manager.ui.screens.home

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itos.coui.button.Button
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiColor
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar
import com.itos.coui.topappbar.TopAppBarButton
import java.util.Locale
import kotlinx.coroutines.launch
import org.matrix.vector.ipc.IManagerService
import org.matrix.vector.manager.BuildConfig
import org.matrix.vector.manager.R
import org.matrix.vector.manager.data.log.CrashRecorder
import org.matrix.vector.manager.data.log.CrashReport
import org.matrix.vector.manager.data.model.ManagerCopy
import org.matrix.vector.manager.data.model.XposedApi
import org.matrix.vector.manager.data.repository.ManagerInstallStep
import org.matrix.vector.ui.R as UiR
import org.matrix.vector.ui.SharedSnackbarHost
import org.matrix.vector.ui.SnackbarTone
import org.matrix.vector.ui.copyToClipboard
import org.matrix.vector.ui.show
import org.matrix.vector.ui.store.TonalCard

@Composable
fun SystemStatusScreen(
    onNavigateBack: () -> Unit,
    onOpenCrash: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val presence by viewModel.presence.collectAsStateWithLifecycle()
    val managerInstall by viewModel.managerInstall.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashRecorder.newest(context)) }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(UiR.string.copied)
    val shortcutRefused = stringResource(R.string.launcher_shortcut_refused)
    val installDone = stringResource(R.string.launcher_install_done)

    val sections = buildSections(status, viewModel.device, context)
    LaunchedEffect(managerInstall) {
        if (managerInstall is ManagerInstallStep.Done) {
            viewModel.acknowledgeManagerInstall()
            scope.launch { snackbars.show(installDone, SnackbarTone.Success) }
        }
    }

    DiagnosticPage(
        title = stringResource(R.string.system_status),
        onNavigateBack = onNavigateBack,
        snackbars = snackbars,
        actions = {
            DiagnosticAction(Icons.Rounded.Refresh, R.string.status_refresh) {
                viewModel.refreshDiagnostics()
                crash = CrashRecorder.newest(context)
            }
            DiagnosticAction(Icons.Rounded.ContentCopy, UiR.string.action_copy_all) {
                val english = context.createConfigurationContext(
                    Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) },
                )
                val text = buildSections(status, viewModel.device, english).joinToString("\n\n") { (title, rows) ->
                    title + rows.joinToString("") { "\n  ${it.label}: ${it.value}" }
                }
                copyToClipboard(context, text, BuildConfig.MANAGER_PACKAGE_NAME)
                scope.launch { snackbars.show(copied, SnackbarTone.Success) }
            }
        },
    ) {
        if (status.issues.isNotEmpty()) {
            item("issues") {
                TonalCard {
                    status.issues.forEachIndexed { index, issue ->
                        if (index > 0) Divider()
                        val (title, summary) = issue.stringResources()
                        Item(summary = { Text(text = stringResource(summary), kind = CouiTextKind.ItemSummary) }) {
                            Text(text = stringResource(title), kind = CouiTextKind.ItemTitle, color = diagnosticErrorColor())
                        }
                    }
                }
            }
        }
        crash?.let { report ->
            item("crash") {
                CrashCard(report, onOpenCrash) {
                    CrashRecorder.clear(context)
                    crash = CrashRecorder.newest(context)
                }
            }
        }
        sections.forEachIndexed { index, (title, rows) ->
            item("section:$index") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = title,
                        kind = CouiTextKind.GroupTitle,
                        color = CouiTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp).semantics { heading() },
                    )
                    TonalCard {
                        rows.forEachIndexed { rowIndex, row ->
                            if (rowIndex > 0) Divider()
                            StatusRow(row)
                        }
                    }
                }
            }
        }
        if (presence.parasitic) {
            item("launcher") {
                OpeningVectorCard(
                    presence = presence,
                    install = managerInstall,
                    status = status,
                    onCreateShortcut = {
                        if (!viewModel.requestShortcut()) {
                            scope.launch { snackbars.show(shortcutRefused, SnackbarTone.Failure) }
                        }
                    },
                    onInstall = viewModel::installManagerApp,
                    onRemoveConflicting = viewModel::removeConflictingManager,
                )
            }
        }
    }
}

@Composable
internal fun DiagnosticPage(
    title: String,
    onNavigateBack: () -> Unit,
    snackbars: SnackbarHostState? = null,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior {
        listState.canScrollBackward || listState.canScrollForward
    }
    val density = LocalDensity.current
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        floatingActionButton = {
            if (snackbars != null) SharedSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter))
        },
        bottomBar = bottomBar,
        topBar = {
            LargeTopAppBar(
                title = { BasicText(text = title, style = LocalCouiTextStyle.current) },
                navigationIcon = { DiagnosticAction(Icons.AutoMirrored.Rounded.ArrowBack, R.string.back, onClick = onNavigateBack) },
                actions = { actions() },
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            overscrollEffect = rememberCouiOverscrollEffect(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = remember(scrollBehavior.state, padding, density) {
                val base = scrollBehavior.state.contentPadding(padding, density)
                object : PaddingValues by base {
                    override fun calculateTopPadding() = base.calculateTopPadding() + 8.dp
                    override fun calculateBottomPadding() = base.calculateBottomPadding() + 16.dp
                    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = base.calculateLeftPadding(layoutDirection) + 12.dp
                    override fun calculateRightPadding(layoutDirection: LayoutDirection) = base.calculateRightPadding(layoutDirection) + 12.dp
                }
            },
            content = content,
        )
    }
}

@Composable
internal fun DiagnosticAction(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    val description = stringResource(label)
    val color = CouiTheme.colorScheme.onSurface
    val image: @Composable () -> Unit = {
        Image(icon, description, Modifier.size(24.dp), colorFilter = ColorFilter.tint(color.copy(alpha = if (enabled) 1f else 0.38f)))
    }
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(onClick = onClick, enabled = enabled) { image() }
    } else {
        Box(
            Modifier.size(48.dp).clip(CouiCapsuleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { image() }
    }
}

@Composable
private fun OpeningVectorCard(
    presence: ManagerPresence,
    install: ManagerInstallStep,
    status: FrameworkStatus,
    onCreateShortcut: () -> Unit,
    onInstall: () -> Unit,
    onRemoveConflicting: () -> Unit,
) {
    TonalCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.launcher_title), kind = CouiTextKind.ItemTitle)
            Text(text = stringResource(R.string.launcher_body), kind = CouiTextKind.ItemSummary)
        }
        RouteRow(
            label = R.string.launcher_shortcut,
            action = R.string.launcher_shortcut_create,
            done = presence.shortcutPinned,
            enabled = presence.shortcutSupported,
            summary = if (!presence.shortcutSupported && !presence.shortcutPinned) R.string.launcher_shortcut_unsupported else null,
            onClick = onCreateShortcut,
        )
        Divider()
        StatusRow(
            InfoItem(
                stringResource(R.string.status_notification),
                stringResource(when (status.notificationEnabled) {
                    true -> R.string.status_value_enabled
                    false -> R.string.status_value_disabled
                    null -> R.string.settings_unavailable
                }),
            ),
        )
        Divider()
        RouteRow(
            label = R.string.launcher_install,
            action = if (presence.manager == ManagerCopy.Diverged) R.string.launcher_install_reinstall else R.string.launcher_install_action,
            done = presence.manager == ManagerCopy.Present,
            enabled = status.daemonUsable,
            busy = install is ManagerInstallStep.Installing,
            summary = if (presence.manager == ManagerCopy.Diverged) R.string.launcher_install_diverged else null,
            onClick = onInstall,
        )
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (install is ManagerInstallStep.Failed) {
                Text(
                    text = stringResource(if (install.signatureConflict) R.string.launcher_install_conflict else R.string.launcher_install_failed),
                    kind = CouiTextKind.ItemSummary,
                    color = diagnosticErrorColor(),
                )
                if (install.signatureConflict) {
                    Button(
                        text = stringResource(R.string.launcher_install_remove),
                        onClick = onRemoveConflicting,
                        enabled = status.daemonUsable,
                    )
                }
            }
            Text(
                text = stringResource(R.string.launcher_note, SECRET_CODE, rootManagerName(status.rootImplementation)
                    ?: stringResource(R.string.launcher_root_generic)),
                kind = CouiTextKind.ItemSummary,
            )
        }
    }
}

@Composable
private fun RouteRow(
    label: Int,
    action: Int,
    done: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    busy: Boolean = false,
    summary: Int? = null,
) {
    Column {
        Item(
            summary = summary?.let { { Text(text = stringResource(it), kind = CouiTextKind.ItemSummary) } },
            trailing = {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = CouiTheme.colorScheme.accentOnSurface)
                } else if (done) {
                    Text(text = stringResource(R.string.launcher_route_available), kind = CouiTextKind.ItemSummary)
                }
            },
        ) { Text(text = stringResource(label), kind = CouiTextKind.ItemTitle) }
        if (!done && !busy) {
            Button(
                text = stringResource(action),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                enabled = enabled,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun CrashCard(report: CrashReport, onOpenTrace: () -> Unit, onClear: () -> Unit) {
    TonalCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.crash_recorded_title), kind = CouiTextKind.ItemTitle, color = diagnosticErrorColor())
            Text(text = stringResource(R.string.crash_recorded_summary), kind = CouiTextKind.ItemSummary)
        }
        report.root?.let { cause ->
            StatusRow(InfoItem(stringResource(R.string.crash_what), cause.simpleType, healthy = false))
            cause.message?.let { StatusRow(InfoItem(stringResource(R.string.crash_message), it)) }
        }
        StatusRow(InfoItem(stringResource(R.string.crash_where), report.ours?.shortMethod ?: stringResource(R.string.crash_where_unknown)))
        StatusRow(InfoItem(stringResource(R.string.crash_when), crashWhen(report)))
        FlowRow(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(text = stringResource(R.string.crash_open_trace), onClick = onOpenTrace)
            Button(text = stringResource(R.string.crash_recorded_clear), onClick = onClear)
        }
    }
}

@Composable
private fun StatusRow(row: InfoItem) {
    val tone = when (row.healthy) {
        true -> CouiTheme.colorScheme.accentOnSurface
        false -> diagnosticErrorColor()
        null -> CouiTheme.colorScheme.onSurfaceVariant
    }
    Item(summary = { Text(text = row.value, kind = CouiTextKind.ItemSummary, color = tone) }) {
        Text(text = row.label, kind = CouiTextKind.ItemTitle)
    }
}

@Composable
private fun diagnosticErrorColor() = if (CouiTheme.isDark) CouiColor.Night.RED else CouiColor.Day.RED

private data class InfoItem(val label: String, val value: String, val healthy: Boolean? = null)

private const val SECRET_CODE = "*#*#832867#*#*"

private fun rootManagerName(root: Int?) = when (root) {
    IManagerService.ROOT_MAGISK -> "Magisk"
    IManagerService.ROOT_KERNELSU -> "KernelSU"
    IManagerService.ROOT_APATCH -> "APatch"
    else -> null
}

private fun buildSections(status: FrameworkStatus, device: DeviceInfo, context: Context): List<Pair<String, List<InfoItem>>> {
    fun str(id: Int) = context.getString(id)
    val unavailable = str(R.string.settings_unavailable)
    fun health(label: Int, value: Boolean?, good: Int, bad: Int) = InfoItem(
        str(label), value?.let { str(if (it) good else bad) } ?: unavailable, healthy = value,
    )
    val root = rootManagerName(status.rootImplementation) ?: when (status.rootImplementation) {
        IManagerService.ROOT_MULTIPLE -> str(R.string.status_root_multiple)
        IManagerService.ROOT_NONE -> str(R.string.status_root_none)
        else -> unavailable
    }
    val frameworkVersion = status.versionLabel ?: status.versionCode.takeIf { it > 0 }?.toString() ?: unavailable
    val apiLabel = if (status.apiVersion?.let(XposedApi::isLibxposed) != false) R.string.info_api_version_libxposed else R.string.info_api_version
    return listOf(
        str(R.string.info_section_build) to listOf(
            InfoItem(str(R.string.info_framework_version), buildLabel(frameworkVersion, status.commit)),
            InfoItem(str(apiLabel), status.apiVersion?.toString() ?: unavailable),
            InfoItem(str(R.string.info_manager_version), buildLabel("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", BuildConfig.VERSION_HASH)),
            InfoItem(str(R.string.info_manager_package), context.packageName),
        ),
        str(R.string.info_section_health) to buildList {
            add(health(R.string.info_system_server, status.systemServerInjected, R.string.info_injected, R.string.info_not_injected))
            add(health(R.string.info_selinux, status.sepolicyLoaded, R.string.info_loaded, R.string.info_not_loaded))
            if (device.sdkInt >= Build.VERSION_CODES.Q) {
                val wrapper = status.dex2oatWrapperState
                add(InfoItem(str(R.string.info_dex2oat), wrapper?.let { dex2oatLabel(context, it) } ?: unavailable, wrapper?.let { it == IManagerService.DEX2OAT_OK }))
                val inliningDisabled = when {
                    wrapper == IManagerService.DEX2OAT_OK || status.dex2oatInliningFlag == true -> true
                    wrapper != null && status.dex2oatInliningFlag == false -> false
                    else -> null
                }
                add(health(R.string.status_dex2oat_inlining, inliningDisabled, R.string.status_value_disabled, R.string.status_value_enabled))
            }
            add(InfoItem(str(R.string.status_root), root))
        },
        str(R.string.info_section_device) to listOf(
            InfoItem(str(R.string.info_android), "${device.androidRelease} (API ${device.sdkInt})"),
            InfoItem(str(R.string.info_device), device.device),
            InfoItem(str(R.string.info_abi), device.abi.ifBlank { unavailable }),
        ),
    )
}

private fun buildLabel(number: String, stamp: String?): String =
    if (stamp.isNullOrBlank()) number else "$number  ·  $stamp"

internal fun dex2oatLabel(context: Context, state: Int): String = context.getString(
    when (state) {
        IManagerService.DEX2OAT_OK -> R.string.info_supported
        IManagerService.DEX2OAT_CRASHED -> R.string.info_dex2oat_crashed
        IManagerService.DEX2OAT_MOUNT_FAILED -> R.string.info_dex2oat_mount_failed
        IManagerService.DEX2OAT_SELINUX_PERMISSIVE -> R.string.info_dex2oat_selinux_permissive
        IManagerService.DEX2OAT_SEPOLICY_INCORRECT -> R.string.info_dex2oat_sepolicy_incorrect
        else -> R.string.info_unsupported
    },
)
