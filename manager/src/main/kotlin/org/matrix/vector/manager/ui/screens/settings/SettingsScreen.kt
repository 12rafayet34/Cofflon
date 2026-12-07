package org.matrix.vector.manager.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiSingleChoiceItem
import com.itos.coui.dialog.Dialog
import com.itos.coui.dialog.SingleChoiceDialog
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.scroll.rememberCouiOverscrollEffect
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.LargeTopAppBar
import java.util.Locale
import org.matrix.vector.manager.BuildConfig
import org.matrix.vector.manager.R
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.manager.ui.theme.VectorLocaleController
import org.matrix.vector.manager.ui.theme.availableLocales
import org.matrix.vector.ui.ColorWheel
import org.matrix.vector.ui.SharedSnackbarHost
import org.matrix.vector.ui.locale.nativeName
import org.matrix.vector.ui.net.DohStatus
import org.matrix.vector.ui.store.StoreChannel
import org.matrix.vector.ui.store.TonalCard
import org.matrix.vector.ui.theme.SeedScheme
import org.matrix.vector.ui.theme.ThemeMode
import org.matrix.vector.ui.R as UiR

@Composable
fun SettingsScreen(
    onRearrangePanels: () -> Unit,
    onOpenCanary: () -> Unit,
) {
    val listState = rememberLazyListState()
    val snackbars = remember { SnackbarHostState() }
    val backupActions = rememberSettingsBackupActions(snackbars)
    val service by ServiceLocator.service.collectAsStateWithLifecycle()
    val daemon = ServiceLocator.daemon
    val canBackUp = service != null && daemon.isAlive && !backupActions.busy
    val scrollBehavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior {
        listState.canScrollBackward || listState.canScrollForward
    }
    val density = LocalDensity.current
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        floatingActionButton = { SharedSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter)) },
        topBar = {
            LargeTopAppBar(
                title = { BasicText(stringResource(R.string.settings_title), style = LocalCouiTextStyle.current) },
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
                    override fun calculateLeftPadding(layoutDirection: LayoutDirection) =
                        base.calculateLeftPadding(layoutDirection) + 12.dp
                    override fun calculateRightPadding(layoutDirection: LayoutDirection) =
                        base.calculateRightPadding(layoutDirection) + 12.dp
                }
            },
        ) {
            item("version") {
                Text(
                    text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    kind = CouiTextKind.ItemSummary,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
            }
            item("network") { SettingsGroup(UiR.string.settings_network) { NetworkSettings() } }
            item("language") { SettingsGroup(R.string.language_title) { LanguageSetting() } }
            item("appearance") { SettingsGroup(R.string.appearance_title) { AppearanceSettings() } }
            item("framework") {
                SettingsGroup(R.string.settings_framework) {
                    DaemonSettingSwitch(
                        service, UiR.string.logs_verbose_switch, UiR.string.logs_verbose_summary, snackbars,
                        daemon::isVerboseLogEnabled, daemon::setVerboseLogEnabled,
                    )
                    Divider()
                    DaemonSettingSwitch(
                        service, R.string.status_notification, R.string.status_notification_summary, snackbars,
                        daemon::isStatusNotificationEnabled, daemon::setStatusNotificationEnabled,
                    )
                }
            }
            item("store") {
                SettingsGroup(UiR.string.nav_store) {
                    UpdateChannelSetting()
                    Divider()
                    ActivityWindowSetting()
                }
            }
            item("backup") {
                SettingsGroup(R.string.settings_backup_restore) {
                    SettingAction(R.string.modules_backup, backupActions.backup, enabled = canBackUp)
                    Divider()
                    SettingAction(R.string.modules_restore, backupActions.restore, enabled = canBackUp)
                }
            }
            item("system") {
                SettingsGroup(R.string.settings_system) {
                    DaemonSettingSwitch(
                        service, R.string.force_launcher_icons, R.string.force_launcher_icons_summary, snackbars,
                        daemon::isForcedLauncherIcons, daemon::setForcedLauncherIcons,
                    )
                }
            }
            item("navigation") {
                SettingsGroup(R.string.settings_navigation) { NavigationSettings(onRearrangePanels) }
            }
            item("help") {
                SettingsGroup(R.string.settings_help) {
                    SettingAction(R.string.settings_canary, onOpenCanary)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(title),
            kind = CouiTextKind.GroupTitle,
            color = CouiTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        TonalCard(content = content)
    }
}

@Composable
private fun AppearanceSettings() {
    val settings = ServiceLocator.settings
    val mode by settings.themeMode.collectAsStateWithLifecycle()
    val amoled by settings.amoledBlack.collectAsStateWithLifecycle()
    val selected = ThemeMode.from(mode)
    SettingMenu(
        title = stringResource(R.string.appearance_theme),
        current = themeLabel(selected),
        items = ThemeMode.entries.map { CouiMenuItem(it, themeLabel(it), selected = it == selected) },
        onSelect = { settings.setThemeMode(it.key) },
    )
    Divider()
    ColorSetting()
    Divider()
    SettingSwitch(R.string.appearance_amoled, amoled, settings::setAmoledBlack,
        stringResource(R.string.appearance_amoled_summary))
}

@Composable
private fun themeLabel(mode: ThemeMode): String = stringResource(when (mode) {
    ThemeMode.System -> R.string.appearance_theme_system
    ThemeMode.Light -> R.string.appearance_theme_light
    ThemeMode.Dark -> R.string.appearance_theme_dark
})

@Composable
private fun ColorSetting() {
    val settings = ServiceLocator.settings
    val dynamic by settings.dynamicColor.collectAsStateWithLifecycle()
    val seed by settings.seedColor.collectAsStateWithLifecycle()
    val dark = CouiTheme.isDark
    val wallpaperLabel = stringResource(R.string.appearance_dynamic_color)
    val customLabel = stringResource(R.string.appearance_custom_color)
    val custom = !dynamic && seed !in SeedScheme.PRESETS
    var picking by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(seed) }
    val presets = remember(dark) {
        SeedScheme.PRESETS.map { preset ->
            CouiMenuItem<Int?>(preset, with(SeedScheme) { Color(preset).toHex() },
                icon = Icons.Rounded.Circle, iconTint = SeedScheme.of(preset, dark).primary)
        }
    }
    SettingMenu<Int?>(
        title = stringResource(R.string.appearance_color),
        current = if (dynamic) wallpaperLabel else with(SeedScheme) { Color(seed).toHex() },
        items = listOf(CouiMenuItem<Int?>(null, wallpaperLabel, selected = dynamic)) +
            presets.map { it.copy(selected = !dynamic && seed == it.value) } +
            CouiMenuItem(0, customLabel, selected = custom),
        onSelect = { value ->
            when (value) {
                null -> settings.setDynamicColor(true)
                0 -> {
                    draft = seed
                    picking = true
                }
                else -> {
                    settings.setSeedColor(value)
                    settings.setDynamicColor(false)
                }
            }
        },
    )
    val (chroma, hue) = remember(draft) { with(SeedScheme) { Color(draft).toWheel() } }
    Dialog(
        visible = picking,
        onDismissRequest = { picking = false },
        title = customLabel,
        confirmAction = CouiDialogAction(stringResource(android.R.string.ok), {
            settings.setSeedColor(draft)
            settings.setDynamicColor(false)
            picking = false
        }),
        dismissAction = CouiDialogAction(stringResource(android.R.string.cancel), { picking = false }),
        content = {
            ColorWheel(hue, chroma, dark, { h, c -> draft = SeedScheme.wheelColor(h, c).toArgb() })
        },
    )
}

@Composable
private fun LanguageSetting() {
    val controller = VectorLocaleController
    val current by controller.appLocale.collectAsStateWithLifecycle()
    val title = stringResource(R.string.language_title)
    val system = stringResource(R.string.language_system)
    val locales = remember { availableLocales().map { CouiSingleChoiceItem(it.toLanguageTag(), it.nativeName()) } }
    val selected = Locale.forLanguageTag(current).toLanguageTag().takeIf { current.isNotBlank() }.orEmpty()
    var visible by remember { mutableStateOf(false) }
    SettingValue(title, locales.firstOrNull { it.value == selected }?.text ?: system, onClick = { visible = true })
    SingleChoiceDialog(
        visible = visible,
        onDismissRequest = { visible = false },
        title = title,
        items = listOf(CouiSingleChoiceItem("", system)) + locales,
        selectedValue = selected,
        onItemSelected = {
            visible = false
            controller.setAppLocale(it)
        },
    )
}

@Composable
private fun NavigationSettings(onRearrangePanels: () -> Unit) {
    val settings = ServiceLocator.settings
    val floating by settings.floatingNav.collectAsStateWithLifecycle()
    SettingSwitch(R.string.settings_floating_nav, floating, settings::setFloatingNav,
        stringResource(R.string.settings_floating_nav_summary))
    Divider()
    SettingAction(UiR.string.settings_rearrange_panels, onRearrangePanels,
        summary = stringResource(UiR.string.settings_rearrange_panels_summary))
}

@Composable
private fun NetworkSettings() {
    val settings = ServiceLocator.settings
    val dns = ServiceLocator.dns
    val enabled by settings.dohEnabled.collectAsStateWithLifecycle()
    val status by dns.status.collectAsStateWithLifecycle()
    val state = status
    val note = if (enabled) when (state) {
        DohStatus.Untested, DohStatus.Disabled -> stringResource(UiR.string.settings_doh_untested)
        DohStatus.Bypassed -> stringResource(UiR.string.settings_doh_bypassed)
        is DohStatus.Working -> stringResource(UiR.string.settings_doh_working, state.host)
        is DohStatus.FellBack -> stringResource(UiR.string.settings_doh_fell_back, state.reason)
    } else null
    val summary = stringResource(UiR.string.settings_doh_summary)
    SettingSwitch(UiR.string.settings_doh, enabled, settings::setDohEnabled,
        if (note == null) summary else "$summary\n$note")
    if (enabled && state is DohStatus.FellBack) {
        Divider()
        SettingAction(UiR.string.settings_doh_retry, dns::retry)
    }
}

@Composable
private fun UpdateChannelSetting() {
    val settings = ServiceLocator.settings
    val preference by settings.updateChannel.collectAsStateWithLifecycle()
    val selected = StoreChannel.of(preference)
    val stable = stringResource(UiR.string.store_channel_stable)
    val prerelease = stringResource(UiR.string.store_channel_prerelease)
    SettingMenu(
        title = stringResource(R.string.settings_module_update_channel),
        current = if (selected == StoreChannel.Stable) stable else prerelease,
        items = listOf(
            CouiMenuItem(StoreChannel.Stable, stable, selected = selected == StoreChannel.Stable),
            CouiMenuItem(StoreChannel.Prerelease, prerelease, selected = selected == StoreChannel.Prerelease),
        ),
        onSelect = { settings.setUpdateChannel(it.preference) },
    )
}

@Composable
private fun ActivityWindowSetting() {
    val settings = ServiceLocator.settings
    val months by settings.activityWindowMonths.collectAsStateWithLifecycle()
    SettingMenu(
        title = stringResource(R.string.settings_activity),
        current = windowLabel(months),
        items = listOf(1, 3, 6, 12, 0).map { CouiMenuItem(it, windowLabel(it), selected = it == months) },
        onSelect = settings::setActivityWindowMonths,
    )
}

@Composable
private fun windowLabel(months: Int): String = if (months == 0) stringResource(R.string.settings_window_all)
else pluralStringResource(R.plurals.settings_window_months, months, months)

@Composable
internal fun SettingSwitch(
    title: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    Item(
        modifier = Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        enabled = enabled,
        summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
        trailing = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    ) { Text(text = stringResource(title), kind = CouiTextKind.ItemTitle) }
}

@Composable
private fun SettingAction(title: Int, onClick: () -> Unit, summary: String? = null, enabled: Boolean = true) {
    Item(
        onClick = onClick,
        enabled = enabled,
        summary = summary?.let { { Text(text = it, kind = CouiTextKind.ItemSummary) } },
        trailing = {
            Image(CouiIcons.Outlined.Next, null, Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurfaceVariant))
        },
    ) { Text(text = stringResource(title), kind = CouiTextKind.ItemTitle) }
}

@Composable
private fun <T> SettingMenu(title: String, current: String, items: List<CouiMenuItem<T>>, onSelect: (T) -> Unit) {
    val anchor = rememberCouiMenuAnchor()
    var expanded by remember { mutableStateOf(false) }
    SettingValue(title, current, Modifier.couiMenuAnchor(anchor)) { anchor.open { expanded = true } }
    Menu(
        anchor = anchor,
        expanded = expanded,
        onDismissRequest = { expanded = false },
        items = items,
        onItemClick = {
            expanded = false
            onSelect(it.value)
        },
    )
}

@Composable
private fun SettingValue(title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Item(
        modifier = modifier,
        onClick = onClick,
        trailing = { Text(text = value, kind = CouiTextKind.ItemSummary) },
    ) { Text(text = title, kind = CouiTextKind.ItemTitle) }
}
