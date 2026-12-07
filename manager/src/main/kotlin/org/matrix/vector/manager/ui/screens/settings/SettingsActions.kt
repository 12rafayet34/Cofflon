package org.matrix.vector.manager.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.matrix.vector.ipc.IManagerService
import org.matrix.vector.manager.R
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.ui.SnackbarTone
import org.matrix.vector.ui.show

@Composable
internal fun DaemonSettingSwitch(
    service: IManagerService?,
    title: Int,
    summary: Int,
    snackbars: SnackbarHostState,
    read: suspend () -> Result<Boolean>,
    write: suspend (Boolean) -> Result<Unit>,
) {
    var checked by remember(service) { mutableStateOf<Boolean?>(null) }
    var saving by remember(service) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.settings_change_failed)
    LaunchedEffect(service) {
        if (service != null) checked = read().getOrNull()
    }
    SettingSwitch(
        title = title,
        checked = checked == true,
        summary = if (checked == null) stringResource(R.string.settings_unavailable) else stringResource(summary),
        enabled = checked != null && !saving,
        onChange = { value ->
            if (!saving) {
                saving = true
                scope.launch {
                    val actual = write(value).fold({ read() }, { Result.failure(it) }).getOrNull()
                    if (actual != null) checked = actual
                    saving = false
                    if (actual != value) snackbars.show(failed, SnackbarTone.Failure)
                }
            }
        },
    )
}

internal data class SettingsBackupActions(val backup: () -> Unit, val restore: () -> Unit, val busy: Boolean)

@Composable
internal fun rememberSettingsBackupActions(snackbars: SnackbarHostState): SettingsBackupActions {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val backedUp = stringResource(R.string.modules_backup_done)
    val backupFailed = stringResource(R.string.modules_backup_failed)
    val restored = stringResource(R.string.modules_restore_done)
    val restoreFailed = stringResource(R.string.modules_restore_failed)

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gzip")) { uri ->
        if (uri != null) {
            busy = true
            val backup = ServiceLocator.appScope.async { ServiceLocator.backup.backupTo(uri).getOrNull() }
            scope.launch {
                val count = backup.await()
                busy = false
                if (count != null) snackbars.show(String.format(backedUp, count), SnackbarTone.Success)
                else snackbars.show(backupFailed, SnackbarTone.Failure)
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            val restore = ServiceLocator.appScope.async {
                ServiceLocator.backup.restoreFrom(uri).getOrNull().also {
                    ServiceLocator.modules.refresh()
                    ServiceLocator.modules.noteScopeChanged()
                }
            }
            scope.launch {
                val outcome = restore.await()
                busy = false
                if (outcome != null) {
                    snackbars.show(String.format(restored, outcome.restored, outcome.skipped), SnackbarTone.Success)
                } else snackbars.show(restoreFailed, SnackbarTone.Failure)
            }
        }
    }
    return SettingsBackupActions(
        backup = { backupLauncher.launch("vector-modules.bak") },
        restore = { restoreLauncher.launch(arrayOf("*/*")) },
        busy = busy,
    )
}
