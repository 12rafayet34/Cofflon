package org.matrix.vector.manager.ui.screens.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.unit.DpOffset
import com.itos.coui.checkbox.Checkbox as CouiCheckbox
import com.itos.coui.button.Button as CouiButton
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold as CouiScaffold
import com.itos.coui.layout.rememberCouiImeInsets
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.shape.CouiShape
import com.itos.coui.switch.Switch as CouiSwitch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text as CouiText
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.LargeTopAppBar
import androidx.compose.ui.draw.clip
import org.matrix.vector.manager.ui.screens.modules.ScopeViewModel.Companion.SYSTEM_FRAMEWORK_PACKAGE
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import org.matrix.vector.ui.contextClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.matrix.vector.ui.SharedAlertDialog
import org.matrix.vector.manager.R
import org.matrix.vector.manager.data.model.AppInfo
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.ui.AppIcon
import org.matrix.vector.ui.SnackbarTone
import org.matrix.vector.ui.SharedSnackbarHost
import org.matrix.vector.ui.show
import org.matrix.vector.manager.ui.components.PackageActionResult
import org.matrix.vector.manager.ui.components.PackageActionSheet

class ScopeViewModelFactory(private val packageName: String, private val userId: Int) :
    ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ScopeViewModel(
            modulePackageName = packageName,
            userId = userId,
            daemonClient = ServiceLocator.daemon,
            appRepository = ServiceLocator.apps,
            moduleRepository = ServiceLocator.modules,
            packageManager = ServiceLocator.context.packageManager,
        )
            as T
}

/**
 * Which apps a module may hook.
 *
 * The screen's shape follows from one fact: **a scope is written whole, never incrementally.** The
 * daemon deletes every scope row of the module, writes the new set and rebuilds its configuration,
 * so sending that on each tap would mean ten rewrites to tick ten apps. Edits are therefore a
 * draft the user builds up, and applying is a deliberate act with its size stated — *3 to add, 1
 * to remove*.
 */
@Composable
fun ScopeScreen(
    packageName: String,
    userId: Int,
    onNavigateBack: () -> Unit,
    viewModel: ScopeViewModel = viewModel(factory = ScopeViewModelFactory(packageName, userId)),
) {
    val apps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pending by viewModel.pendingChanges.collectAsStateWithLifecycle()
    val applying by viewModel.applying.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val showSystem by viewModel.showSystemApps.collectAsStateWithLifecycle()
    val showGames by viewModel.showGames.collectAsStateWithLifecycle()
    val recommendedOnly by viewModel.showRecommendedOnly.collectAsStateWithLifecycle()
    val showModules by viewModel.showModules.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.reverseSort.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val hasCompanion by viewModel.hasCompanion.collectAsStateWithLifecycle()
    val daemon by ServiceLocator.service.collectAsStateWithLifecycle()

    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val scopeSaved = stringResource(R.string.scope_backup_done)
    val scopeFailed = stringResource(R.string.scope_backup_failed)

    fun report(result: PackageActionResult) {
        val text =
            result.argument?.let { context.getString(result.messageRes, it) }
                ?: context.getString(result.messageRes)
        scope.launch { snackbars.show(text, result.tone) }
    }

    val scopeBackupLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                viewModel.backupScopeTo(uri) { ok ->
                    scope.launch {
                        if (ok) snackbars.show(scopeSaved, SnackbarTone.Success)
                        else snackbars.show(scopeFailed, SnackbarTone.Failure)
                    }
                }
            }
        }

    val scopeRestoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.restoreScopeFrom(uri) { ok ->
                    if (!ok) scope.launch { snackbars.show(scopeFailed, SnackbarTone.Failure) }
                }
            }
        }
    val haptics = LocalHapticFeedback.current
    var confirmStranded by remember { mutableStateOf(false) }
    // Whether the stranding question has already been put this visit, and answered by neither
    // button. Two slots cannot hold three answers, so when the module has asked for something the
    // buttons are "give it that" and "switch it off" and there is none that says "leave it exactly
    // as it is" — cancelling the dialog is the only way to say that, and a warning that comes
    // straight back on the next back press turns cancelling into a wall the reader cannot get
    // past. Asked once, then believed.
    var strandWarned by remember { mutableStateOf(false) }
    val frameworkRestartNeeded by viewModel.frameworkRestartNeeded.collectAsStateWithLifecycle()

    val staticScopeNotice = stringResource(R.string.scope_static)
    val applied = stringResource(R.string.scope_applied)
    val applyFailed = stringResource(R.string.scope_apply_failed)
    val toggleFailed = stringResource(R.string.scope_toggle_failed)
    val nothingToOpen = stringResource(R.string.action_no_launcher)

    LaunchedEffect(message) {
        val text =
            when (message) {
                ScopeMessage.Applied -> applied
                ScopeMessage.ApplyFailed -> applyFailed
                ScopeMessage.ToggleFailed,
                ScopeMessage.IncludeNewAppsFailed -> toggleFailed
                ScopeMessage.NothingToOpen -> nothingToOpen
                null -> null
            }
        if (text != null) {
            haptics.performHapticFeedback(
                if (message == ScopeMessage.Applied) HapticFeedbackType.Confirm
                else HapticFeedbackType.Reject
            )
            snackbars.show(
                text,
                if (message == ScopeMessage.Applied) SnackbarTone.Success else SnackbarTone.Failure,
            )
            viewModel.consumeMessage()
        }
    }

    // The view model is scoped to the navigation entry, so it survives leaving the app entirely,
    // and nothing else re-reads the scope after `init`. Without this the screen would go on showing
    // what the table held when it opened. See `refreshSavedScope` for who else writes it.
    LifecycleResumeEffect(packageName, userId) {
        viewModel.refreshSavedScope()
        onPauseOrDispose {}
    }

    // Leaving a module enabled with nothing to hook does nothing at all but looks like it works.
    fun attemptBack() {
        if (!strandWarned && viewModel.wouldStrandModule()) confirmStranded = true
        else onNavigateBack()
    }

    // The gesture leaves this screen exactly as the arrow does, so it asks the same question
    // first. Declared here it wins over the navigator's own back handling.
    BackHandler { attemptBack() }

    CouiScaffold(
        modifier = Modifier.windowInsetsPadding(rememberCouiImeInsets()),
        topBar = {
          Column {
            LargeTopAppBar(
                title = {
                    BasicText(state.moduleName.ifBlank { packageName }, style = LocalCouiTextStyle.current,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    ModuleToolbarButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), ::attemptBack)
                },
                actions = {
                    ScopeSortPopup(sortOrder, reversed, viewModel::setSort, viewModel::toggleReverse)
                    ScopeFilterPopup(
                        showSystem = showSystem,
                        showGames = showGames,
                        showModules = showModules,
                        hasRecommended = !state.recommended.isEmpty,
                        recommendedOnly = recommendedOnly,
                        onToggleRecommendedOnly = { viewModel.setRecommendedOnly(!recommendedOnly) },
                        locked = state.recommended.staticScope,
                        onLockedClick = { scope.launch { snackbars.show(staticScopeNotice) } },
                        onToggleSystem = { viewModel.showSystemApps.value = !showSystem },
                        onToggleGames = { viewModel.showGames.value = !showGames },
                        onToggleModules = { viewModel.setShowModules(!showModules) },
                    )
                    ScopeActionsPopup(
                        hasRecommended = !state.recommended.isEmpty,
                        includeNewApps = state.includeNewApps,
                        hasCompanion = hasCompanion == true,
                        actionsEnabled = daemon != null && !applying && !state.loading,
                        onOpenCompanion = viewModel::openModule,
                        onUseRecommended = viewModel::useRecommended,
                        onSelectAll = viewModel::selectAllVisible,
                        onSelectNone = viewModel::clearAllVisible,
                        onIncludeNewApps = viewModel::setIncludeNewApps,
                        onBackup = { scopeBackupLauncher.launch("$packageName-scope.json") },
                        onRestore = { scopeRestoreLauncher.launch(arrayOf("*/*")) },
                    )
                },
                windowInsets = moduleBarInsets,
            )
            Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                val canToggle = daemon != null && !state.loading && !applying
                ModuleTonalCard(Modifier.toggleable(
                    value = state.isEnabled,
                    enabled = canToggle,
                    role = Role.Switch,
                    onValueChange = { enable ->
                        haptics.performHapticFeedback(if (enable) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                        viewModel.setModuleEnabled(enable)
                    },
                )) {
                    Item(trailing = { CouiSwitch(checked = state.isEnabled, onCheckedChange = null, enabled = canToggle) }) {
                        CouiText(text = stringResource(R.string.scope_enable_module), kind = CouiTextKind.ItemTitle)
                    }
                }
            }
            ModuleSearch(query, { viewModel.searchQuery.value = it }, stringResource(R.string.scope_search_hint),
                Modifier.padding(vertical = 8.dp))
          }
        },
        floatingActionButton = { SharedSnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter)) },
        bottomBar = {
            // Appears only when the draft differs from what the daemon holds, so the count is
            // stated exactly when there is one.
            AnimatedVisibility(
                visible = pending.any,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                ApplyBar(
                    added = pending.added,
                    removed = pending.removed,
                    applying = applying,
                    onDiscard = viewModel::discard,
                    onApply = viewModel::apply,
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {

            // Every installed package, with its label and its icon, read through the package
            // manager: on a phone with a few hundred of them that is a visible wait, and without
            // this there is no way to tell a slow load from a filter that has matched nothing.
            //
            // Held until the load *finishes*, not merely until there is something to draw. The app
            // list is published early and the saved scope arrives after it, so a list drawn in
            // between is in the wrong order, and the re-sort that follows inserts the scope's own
            // rows above whatever LazyColumn had anchored — the screen opens part-way down, with
            // the module's targets scrolled off the top, which reads as though they are not there.
            if (state.loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@Column
            }

            if (daemon == null) {
                ScopeEmptyState(R.string.scope_no_daemon)
                return@Column
            }

            if (apps.isEmpty()) {
                ScopeEmptyState()
                return@Column
            }

            // Pinned to the top until the reader scrolls, rather than scrolled to the top once.
            //
            // The list is computed on a background dispatcher and lags the loading flag, so the
            // first thing drawn is the previous emission — the one built before the saved scope
            // arrived, without the scope's own rows at its head. When the real list lands it
            // prepends them, and `items` being keyed means LazyColumn holds the row it had
            // anchored and lets the new ones appear above it: the screen opens exactly one
            // scope's-worth of rows down. Scrolling once on arrival cannot fix that, because on
            // arrival there is nothing yet to scroll past.
            //
            // So every change to the head of the list re-pins, until a drag says the reader has
            // taken over. A drag rather than any scroll, because the pin itself is a scroll.
            var readerHasScrolled by remember(packageName, userId) { mutableStateOf(false) }
            LaunchedEffect(listState) {
                listState.interactionSource.interactions.collect { interaction ->
                    if (interaction is DragInteraction.Start) readerHasScrolled = true
                }
            }
            val headKey = apps.firstOrNull()?.let { "${it.packageName}:${it.userId}" }
            LaunchedEffect(headKey) { if (!readerHasScrolled) listState.scrollToItem(0) }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(apps, key = { "${it.packageName}:${it.userId}" }) { app ->
                    AppRow(
                        app = app,
                        // A static scope fixes *which apps may be listed*, not which of them the
                        // user wants. "Users should not apply the module on apps outside the scope
                        // list" is the whole of what module.prop claims, the list above is already
                        // narrowed to that set, and the daemon refuses only targets beyond it — a
                        // subset is accepted. Disabling every row here went further than any of
                        // that and made the declared scope all or nothing: a module naming three
                        // apps could be given all three from the selection menu or none, and one
                        // of them never, with no way to drop one afterwards either.
                        enabled = !app.isImplicitInScope && !applying,
                        // The framework's note only on a device that has more than one user:
                        // someone editing a work profile module's scope has no other way to know
                        // that this target is not scoped to their profile, but on a single-user
                        // phone it is a sentence about a distinction that does not exist.
                        note =
                            when {
                                app.isImplicitInScope -> R.string.scope_self_hook
                                app.packageName == SYSTEM_FRAMEWORK_PACKAGE &&
                                    state.multipleUsers -> R.string.scope_framework_shared
                                else -> null
                            },
                        onToggle = { checked ->
                            haptics.performHapticFeedback(
                                if (checked) HapticFeedbackType.ToggleOn
                                else HapticFeedbackType.ToggleOff
                            )
                            viewModel.toggle(app, checked)
                        },
                        onAction = ::report,
                    )
                }
            }
        }
    }

    // Asked after the apply has already succeeded, so it is not a confirmation — the scope is
    // stored either way. It exists because system_server is the one target that cannot pick a
    // scope up by itself.
    if (frameworkRestartNeeded) {
        SharedAlertDialog(
            onDismissRequest = { viewModel.dismissFrameworkRestart() },
            icon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
            title = { Text(stringResource(R.string.scope_framework_restart_title)) },
            text = { Text(stringResource(R.string.scope_framework_restart_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.softRebootForFramework() }) {
                    Text(
                        stringResource(R.string.action_soft_reboot),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissFrameworkRestart() }) {
                    Text(stringResource(R.string.scope_framework_restart_later))
                }
            },
        )
    }

    if (confirmStranded) {
        // Three things the reader might mean and two slots to say them in — `SharedAlertDialog`
        // wraps Material's `AlertDialog`, which has a confirm button and a dismiss button and
        // nothing else. Which two are offered depends on whether the module asked for anything,
        // and the third is always reachable by cancelling the dialog.
        //
        // A module with a recommendation is the interesting case: the useful answer there is not
        // "switch it off" but "give it what it asked for", which is what the pre-Compose manager
        // offered as its positive button whenever a recommendation existed, keeping disable for
        // the negative one. Offering to disable a module that has told us exactly which apps it
        // wants is offering to throw away the answer while holding it.
        val hasRecommended = !state.recommended.isEmpty
        // Written once and dropped into whichever slot is free: the same act — turn the module off
        // and leave — is the positive answer when there is nothing better to offer and the
        // negative one when there is.
        val disableAndLeave: @Composable () -> Unit = {
            TextButton(
                onClick = {
                    viewModel.setModuleEnabled(false)
                    confirmStranded = false
                    onNavigateBack()
                }
            ) {
                Text(stringResource(R.string.scope_empty_disable))
            }
        }
        SharedAlertDialog(
            // Tapping outside, or the system back the dialog handles itself, is a cancel and not
            // an answer — so it goes back to the list being edited rather than off the screen.
            // It is also the only way to say "leave it exactly as it is" when the buttons are
            // taken, which is why it records that the question has now been asked; see
            // [strandWarned].
            onDismissRequest = {
                strandWarned = true
                confirmStranded = false
            },
            title = { Text(stringResource(R.string.scope_empty_title)) },
            text = { Text(stringResource(R.string.scope_empty_message)) },
            confirmButton = {
                if (hasRecommended) {
                    // Ticks the recommendation and returns the reader to the list, deliberately
                    // without leaving: this is an edit like every other on this screen and still
                    // has to be applied, and navigating away from it would drop the draft on the
                    // floor a moment after offering it.
                    TextButton(
                        onClick = {
                            viewModel.useRecommended()
                            confirmStranded = false
                        }
                    ) {
                        Text(stringResource(R.string.scope_use_recommended))
                    }
                } else {
                    disableAndLeave()
                }
            },
            dismissButton = {
                if (hasRecommended) {
                    disableAndLeave()
                } else {
                    // Leaves, which the label has always promised and the button never did:
                    // dismissing the dialog alone put the reader back on the page they were trying
                    // to leave, where pressing back asked them the same question again.
                    TextButton(
                        onClick = {
                            confirmStranded = false
                            onNavigateBack()
                        }
                    ) {
                        Text(stringResource(R.string.scope_empty_keep))
                    }
                }
            },
        )
    }
}

@Composable
private fun ScopeEmptyState(message: Int = R.string.scope_no_match) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(12.dp))
            CouiText(
                text = stringResource(message),
                kind = CouiTextKind.ItemSummary,
                color = CouiTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AppRow(
    app: AppInfo,
    enabled: Boolean,
    /**
     * A sentence under the package name, for a row whose behaviour a label cannot carry.
     *
     * One slot rather than one flag per case: the two rows that have something to explain — the
     * framework, and a legacy module's own app — are never the same row, and a boolean apiece
     * would grow with every one that follows.
     */
    note: Int?,
    onToggle: (Boolean) -> Unit,
    onAction: (PackageActionResult) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    ModuleTonalCard(
        Modifier.contextClickable(
                    onClick = { if (enabled) onToggle(!app.isSelectedInScope) },
                    onLongClick = {
                        // The long press is where re-optimize lives, and re-optimize is the fix
                        // for a hook that silently never fires because ART inlined its target.
                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                        menuOpen = true
                    },
                )
            .semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(app.isSelectedInScope)
            },
    ) {
        val secondary = CouiTheme.colorScheme.onSurfaceVariant
        Item(
            icon = { AppIcon(app.applicationInfo, null, Modifier.clip(CouiShape(12.dp)), 48.dp) },
            iconSize = 48.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            summary = {
                CouiText(text = ScopeViewModel.displayPackageName(app.packageName), kind = CouiTextKind.ItemSummary,
                    color = secondary, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                if (note != null) {
                    CouiText(text = stringResource(note), kind = CouiTextKind.GroupFooter, color = secondary)
                }
            },
            trailing = {
                Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (app.isRecommended) ModulePill(stringResource(R.string.scope_recommended_app))
                    CouiCheckbox(
                        checked = app.isSelectedInScope,
                        enabled = enabled,
                        shape = CircleShape,
                        borderShape = CircleShape,
                    )
                }
            },
        ) {
            CouiText(text = app.appName, kind = CouiTextKind.ItemTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (menuOpen) {
        PackageActionSheet(
            packageName = app.packageName,
            userId = app.userId,
            appName = app.appName,
            applicationInfo = app.applicationInfo,
            isModule = false,
            onDismiss = { menuOpen = false },
            onResult = onAction,
        )
    }
}

/** States how much applying will change — so many to add, so many to remove — before it does it. */
@Composable
private fun ApplyBar(
    added: Int,
    removed: Int,
    applying: Boolean,
    onDiscard: () -> Unit,
    onApply: () -> Unit,
) {
    ModuleTonalCard {
        Row(
            // The bar is the last child of the window, and this screen is a detail screen: the
            // navigation container is hidden here, so nothing above has reserved the system bars
            // and Scaffold hands its bottom slot the whole window. Without this the buttons sit
            // under three-button navigation, where what is left of them is a few pixels tall.
            //
            // Inside the Surface rather than on it, so the tonal fill still runs to the bottom
            // edge and the bar reads as one surface rather than as a strip floating above the
            // system's own. Insets already consumed count for nothing here, so the same call is
            // correct in the arrangements where a container below has taken them.
            modifier =
                Modifier.fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                CouiText(
                    text = stringResource(R.string.scope_pending, added, removed),
                    kind = CouiTextKind.ItemTitle,
                )
                CouiText(
                    text = stringResource(R.string.scope_apply_effect),
                    kind = CouiTextKind.GroupFooter,
                    color = CouiTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            CouiButton(text = stringResource(R.string.scope_discard), onClick = onDiscard, enabled = !applying,
                style = CouiButtonStyle.Transparent)
            CouiButton(text = stringResource(R.string.scope_apply), onClick = onApply, enabled = !applying,
                style = CouiButtonStyle.Primary)
        }
    }
}

private fun ScopeSort.labelRes(): Int =
    when (this) {
        ScopeSort.Relevance -> R.string.scope_sort_relevance
        ScopeSort.Name -> R.string.scope_sort_name
        ScopeSort.PackageName -> R.string.scope_sort_package
        ScopeSort.InstallTime -> R.string.scope_sort_installed
        ScopeSort.UpdateTime -> R.string.scope_sort_updated
    }

@Composable
private fun ScopeSortPopup(sort: ScopeSort, reversed: Boolean, onSort: (ScopeSort) -> Unit, onReverse: () -> Unit) {
    val items = listOf(ScopeSort.Name, ScopeSort.PackageName, ScopeSort.InstallTime, ScopeSort.UpdateTime, ScopeSort.Relevance)
        .map { option -> CouiMenuItem<ScopeSort?>(option, stringResource(option.labelRes()), selected = sort == option) } +
        CouiMenuItem<ScopeSort?>(null, stringResource(R.string.scope_sort_reverse), selected = reversed, dividerBefore = true)
    ScopeToolbarMenu(Icons.AutoMirrored.Rounded.Sort, R.string.scope_sort, items) { option ->
        if (option == null) onReverse() else onSort(option)
    }
}

@Composable
private fun ScopeFilterPopup(
    showSystem: Boolean,
    showGames: Boolean,
    showModules: Boolean,
    hasRecommended: Boolean,
    recommendedOnly: Boolean,
    onToggleRecommendedOnly: () -> Unit,
    locked: Boolean,
    onLockedClick: () -> Unit,
    onToggleSystem: () -> Unit,
    onToggleGames: () -> Unit,
    onToggleModules: () -> Unit,
) {
    val items = listOf(
        CouiMenuItem(onToggleSystem, stringResource(R.string.scope_system_apps), selected = showSystem, enabled = !recommendedOnly),
        CouiMenuItem(onToggleModules, stringResource(R.string.scope_modules), selected = showModules, enabled = !recommendedOnly),
        CouiMenuItem(onToggleGames, stringResource(R.string.scope_games), selected = showGames, enabled = !recommendedOnly),
    ) + if (hasRecommended) listOf(
        CouiMenuItem(onToggleRecommendedOnly, stringResource(R.string.scope_recommended_only), selected = recommendedOnly,
            dividerBefore = true),
    ) else emptyList()
    if (locked) ModuleToolbarButton(Icons.Rounded.Tune, stringResource(R.string.modules_filter), onLockedClick)
    else ScopeToolbarMenu(Icons.Rounded.Tune, R.string.modules_filter, items, dismissOnClick = false) { it() }
}

@Composable
private fun ScopeActionsPopup(
    hasRecommended: Boolean,
    includeNewApps: Boolean,
    hasCompanion: Boolean,
    actionsEnabled: Boolean,
    onOpenCompanion: () -> Unit,
    onUseRecommended: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onIncludeNewApps: (Boolean) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    val items = buildList {
        if (hasRecommended) add(CouiMenuItem(onUseRecommended, stringResource(R.string.scope_use_recommended), enabled = actionsEnabled))
        add(CouiMenuItem(onSelectNone, stringResource(R.string.scope_clear_visible), enabled = actionsEnabled))
        add(CouiMenuItem(onBackup, stringResource(R.string.scope_backup), dividerBefore = true, enabled = actionsEnabled))
        add(CouiMenuItem(onRestore, stringResource(R.string.scope_restore), enabled = actionsEnabled))
        add(CouiMenuItem(onSelectAll, stringResource(R.string.scope_select_visible), dividerBefore = true, enabled = actionsEnabled))
        add(CouiMenuItem({ onIncludeNewApps(!includeNewApps) }, stringResource(R.string.scope_include_new_apps),
            selected = includeNewApps, enabled = actionsEnabled))
        if (hasCompanion) add(CouiMenuItem(onOpenCompanion, stringResource(R.string.action_open_companion)))
    }
    ScopeToolbarMenu(Icons.Rounded.MoreVert, R.string.scope_more_actions, items) { it() }
}

@Composable
private fun <T> ScopeToolbarMenu(
    icon: ImageVector,
    label: Int,
    items: List<CouiMenuItem<T>>,
    dismissOnClick: Boolean = true,
    onItemClick: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        ModuleToolbarButton(icon, stringResource(label)) { open = true }
        Menu(
            expanded = open,
            onDismissRequest = { open = false },
            items = items,
            onItemClick = {
                if (dismissOnClick) open = false
                onItemClick(it.value)
            },
            showSelectionCheckmark = true,
            offset = DpOffset(0.dp, 4.dp),
        )
    }
}
