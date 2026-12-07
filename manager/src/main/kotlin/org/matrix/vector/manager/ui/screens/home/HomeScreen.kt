package org.matrix.vector.manager.ui.screens.home

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import org.matrix.vector.ui.navigation.LocalPanelNavigationHeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itos.coui.button.Button
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.Dialog
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Group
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
import org.matrix.vector.manager.BuildConfig
import org.matrix.vector.manager.R
import org.matrix.vector.manager.ui.components.FrameworkState
import org.matrix.vector.manager.ui.components.statusWordRes
import org.matrix.vector.ui.R as UiR

// The COUI large title's blur extends below the measured top bar.
private val LargeTopBarContentSpacing = 8.dp

@Composable
fun HomeScreen(
    onOpenLogs: () -> Unit,
    onOpenUpdate: (Long) -> Unit,
    onOpenStatus: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val updates by viewModel.frameworkUpdate.collectAsStateWithLifecycle()
    val update = updates.available?.takeIf {
        status.versionCode > 0 && updates.installedVersionCode == status.versionCode &&
            updates.installedCommit == status.commit
    }
    val listState = rememberLazyListState()
    val scrollBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior {
        listState.canScrollBackward || listState.canScrollForward
    }
    val density = LocalDensity.current
    val barHeight = LocalPanelNavigationHeight.current
    val windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { BasicText(text = stringResource(R.string.app_name), style = LocalCouiTextStyle.current) },
                actions = { HomeLogsAction(onOpenLogs) },
                windowInsets = windowInsets,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            overscrollEffect = rememberCouiOverscrollEffect(),
            contentPadding = remember(scrollBehavior.state, padding, density, barHeight) {
                val base = scrollBehavior.state.contentPadding(padding, density)
                object : PaddingValues by base {
                    override fun calculateTopPadding() = base.calculateTopPadding() + LargeTopBarContentSpacing
                    override fun calculateBottomPadding() = base.calculateBottomPadding() + 16.dp + barHeight
                }
            },
        ) {
            item(key = "status") { HomeStatusCard(status, onOpenStatus) }
            if (status.issues.isNotEmpty()) {
                item(key = "warning") { HomeWarningCard(status.issues) }
            }
            if (update != null) {
                item(key = "update") {
                    val colors = CouiTheme.colorScheme
                    Group(colors = CouiPageDefaults.themeColors().copy(card = colors.accent.copy(alpha = 0.12f))) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(text = stringResource(R.string.update_title), kind = CouiTextKind.ItemTitle)
                            Text(
                                text = stringResource(R.string.action_update_to, update.title.ifBlank { update.tag }),
                                kind = CouiTextKind.ItemSummary,
                            )
                            Button(
                                modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
                                text = stringResource(R.string.update_install),
                                onClick = { onOpenUpdate(update.versionCode) },
                            )
                        }
                    }
                }
            }
            item(key = "info") { HomeInfoCard(status, viewModel.device) { onOpenUpdate(0) } }
            item(key = "entries") { HomeEntries(onOpenLogs) }
        }
    }
}

@Composable
private fun HomeStatusCard(status: FrameworkStatus, onOpenStatus: () -> Unit) {
    val colors = CouiTheme.colorScheme
    val active = status.state == FrameworkState.Active
    val foreground = if (active) colors.onAccent else colors.onSurface
    val title = stringResource(
        if (status.state == FrameworkState.Degraded) R.string.home_status_partial
        else status.state.statusWordRes(),
    )
    val summary = status.versionLabel ?: if (status.state == FrameworkState.Inactive) {
        stringResource(R.string.home_status_disconnected)
    } else null

    Group(colors = CouiPageDefaults.themeColors().copy(card = if (active) colors.accent else colors.card)) {
        Item(
            modifier = Modifier.clickable(
                interactionSource = null,
                indication = null,
                onClickLabel = stringResource(R.string.system_status),
                role = Role.Button,
                onClick = onOpenStatus,
            ),
            contentPadding = PaddingValues(16.dp),
            icon = {
                Image(
                    imageVector = if (active) CouiIcons.Filled.ShieldCheck else CouiIcons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(foreground),
                )
            },
            title = { Text(text = title, kind = CouiTextKind.ItemTitle, color = foreground) },
            summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary, color = foreground) } },
        )
    }
}

@Composable
private fun HomeWarningCard(issues: List<HealthIssue>) {
    val warning = if (CouiTheme.isDark) CouiColor.Night.RED else CouiColor.Day.RED
    Group(colors = CouiPageDefaults.themeColors().copy(card = warning.copy(alpha = 0.12f))) {
        Column(Modifier.padding(16.dp)) {
            issues.forEachIndexed { index, issue ->
                val (title, summary) = issue.stringResources()
                Text(
                    modifier = Modifier.padding(top = if (index == 0) 0.dp else 12.dp),
                    text = stringResource(title),
                    kind = CouiTextKind.ItemTitle,
                )
                Text(text = stringResource(summary), kind = CouiTextKind.ItemSummary)
            }
        }
    }
}

@Composable
private fun HomeInfoCard(status: FrameworkStatus, device: DeviceInfo, onOpenUpdate: () -> Unit) {
    val context = LocalContext.current
    val unknown = stringResource(R.string.home_info_unavailable)
    val rows = listOf(
        R.string.info_api_version to (status.apiVersion?.toString() ?: unknown),
        R.string.info_dex2oat to (status.dex2oatWrapperState?.let { dex2oatLabel(context, it) } ?: unknown),
        R.string.info_framework_version to (status.versionLabel ?: unknown),
        R.string.info_manager_package to context.packageName,
        R.string.info_android to "${device.androidRelease} (API ${device.sdkInt})",
        R.string.info_device to device.device,
        R.string.info_abi to device.abi.ifBlank { unknown },
    )

    Group {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            rows.forEach { (label, value) ->
                val versionRow = label == R.string.info_framework_version
                Row(
                    modifier = if (versionRow) Modifier.fillMaxWidth().clickable(
                        onClickLabel = stringResource(R.string.update_title), role = Role.Button, onClick = onOpenUpdate,
                    ) else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.padding(vertical = 6.dp).then(if (versionRow) Modifier.weight(1f) else Modifier)) {
                        Text(text = stringResource(label), kind = CouiTextKind.ItemSummary, color = CouiTheme.colorScheme.onSurfaceVariant)
                        Text(text = value, kind = CouiTextKind.ItemTitle)
                    }
                    if (versionRow) {
                        Image(CouiIcons.Outlined.Next, null, Modifier.size(20.dp),
                            colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurfaceVariant))
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLogsAction(onClick: () -> Unit) {
    val icon = CouiIcons.Outlined.ListFilter
    val description = stringResource(UiR.string.nav_logs)
    val tint = ColorFilter.tint(CouiTheme.colorScheme.onSurface)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val renderer = remember { runCatching { CouiFloatingRenderer.standalone() }.getOrNull() }
        if (renderer != null) {
            TopAppBarButton(onClick = onClick, renderer = renderer) {
                Image(icon, description, Modifier.size(22.dp), colorFilter = tint)
            }
            return
        }
    }
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(48.dp).clip(CouiCapsuleShape)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = true)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(icon, description, Modifier.size(22.dp), colorFilter = tint)
    }
}

@Composable
private fun HomeEntries(onOpenLogs: () -> Unit) {
    var showAbout by remember { mutableStateOf(false) }
    val chevron = @Composable {
        Image(
            imageVector = CouiIcons.Outlined.Next,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurfaceVariant),
        )
    }

    Group {
        Item(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            title = { Text(text = stringResource(R.string.nav_logs), kind = CouiTextKind.ItemTitle) },
            onClick = onOpenLogs,
            trailing = chevron,
        )
        Divider()
        Item(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            title = { Text(text = stringResource(R.string.about_title), kind = CouiTextKind.ItemTitle) },
            onClick = { showAbout = true },
            trailing = chevron,
        )
    }

    if (showAbout) {
        val context = LocalContext.current
        Dialog(
            onDismissRequest = { showAbout = false },
            title = stringResource(R.string.about_title),
            message = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                "${BuildConfig.BUILD_TYPE}\n${context.packageName}",
            confirmAction = CouiDialogAction(stringResource(android.R.string.ok), { showAbout = false }),
        )
    }
}
