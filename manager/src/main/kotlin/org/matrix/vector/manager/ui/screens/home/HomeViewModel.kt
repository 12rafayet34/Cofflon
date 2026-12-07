package org.matrix.vector.manager.ui.screens.home
import kotlinx.coroutines.CancellationException
import org.matrix.vector.manager.data.repository.FrameworkUpdateState
import org.matrix.vector.manager.data.repository.LaunchShortcut
import org.matrix.vector.manager.data.repository.ManagerInstallStep
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.matrix.vector.ipc.IManagerService
import org.matrix.vector.manager.R
import org.matrix.vector.manager.data.model.ManagerCopy
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.manager.ipc.DaemonClient
import org.matrix.vector.manager.logW
import org.matrix.vector.manager.ui.components.FrameworkState

/** A specific reason the framework is degraded, so the UI never has to say merely "something". */
enum class HealthIssue {
    SepolicyNotLoaded,
    SystemServerNotInjected,
    Dex2oatWrapperBroken,
}

internal fun HealthIssue.stringResources() = when (this) {
    HealthIssue.SepolicyNotLoaded -> R.string.issue_sepolicy_title to R.string.issue_sepolicy_summary
    HealthIssue.SystemServerNotInjected -> R.string.issue_system_server_title to R.string.issue_system_server_summary
    HealthIssue.Dex2oatWrapperBroken -> R.string.issue_dex2oat_title to R.string.issue_dex2oat_summary
}

data class FrameworkStatus(
    val state: FrameworkState = FrameworkState.Checking,
    val versionName: String? = null,
    val versionCode: Long = 0,
    val apiVersion: Int? = null,
    val issues: List<HealthIssue> = emptyList(),
    val dex2oatWrapperState: Int? = null,
    val sepolicyLoaded: Boolean? = null,
    val systemServerInjected: Boolean? = null,
    val dex2oatInliningFlag: Boolean? = null,
    val rootImplementation: Int? = null,
    val notificationEnabled: Boolean? = null,
    /**
     * Which build the running framework is: what commit it came from and where it was built.
     *
     * The version code is a commit count, so it cannot tell a branch build from the official build
     * of the same depth — and the framework and the manager are flashed separately, so they are
     * not always the same build. Naming both is the difference between a bug report that can be
     * placed and one that cannot. The commit leads: a CI build reads `93d66473-JingMatrix-Vector`,
     * a clean local one the bare hash, and a local build from a modified tree marks the machine
     * that made it with a `+`. Taken apart by `buildStamp`; nothing compares it as a string.
     */
    val commit: String? = null,
) {
    val versionLabel: String?
        get() = versionName?.let { if (versionCode > 0) "$it ($versionCode)" else it }

    /**
     * Whether there is a daemon this manager can actually ask anything.
     *
     * Not `state != Inactive`, which is what the two callers used to test and which
     * [FrameworkState.Mismatched] would answer wrongly: there a framework is plainly running and
     * simply speaking a generation of the interface this build does not, so every transaction
     * fails. Anything gated on being able to *use* the daemon belongs here rather than on a
     * comparison a later state can slip past.
     */
    val daemonUsable: Boolean
        get() = state == FrameworkState.Active || state == FrameworkState.Degraded
}

data class ManagerPresence(
    val parasitic: Boolean = true,
    val shortcutSupported: Boolean = false,
    val shortcutPinned: Boolean = false,
    val manager: ManagerCopy = ManagerCopy.Absent,
)

data class DeviceInfo(
    val androidRelease: String = Build.VERSION.RELEASE ?: "",
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val device: String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
    val abi: String = Build.SUPPORTED_ABIS.firstOrNull() ?: "",
)

class HomeViewModel(
    private val daemon: DaemonClient,
) : ViewModel() {

    private val _status = MutableStateFlow(FrameworkStatus())
    private val diagnosticsRefresh = MutableStateFlow(0)
    val status: StateFlow<FrameworkStatus> = _status.asStateFlow()

    val device = DeviceInfo()

    private val _presence = MutableStateFlow(ManagerPresence())

    /**
     * How this manager can be opened, and how it currently is.
     *
     * Read from the launcher and the package manager rather than remembered, because both can
     * change while the app is not running: a shortcut can be dragged off the home screen, and the
     * manager can be installed or uninstalled from anywhere.
     */
    val presence: StateFlow<ManagerPresence> = _presence.asStateFlow()

    val managerInstall: StateFlow<ManagerInstallStep> = ServiceLocator.managerInstaller.state

    fun refreshDiagnostics() {
        refreshPresence()
        diagnosticsRefresh.update { it + 1 }
    }

    private fun refreshPresence() {
        val context = ServiceLocator.context
        _presence.update {
            it.copy(
                parasitic = LaunchShortcut.isParasitic(context),
                shortcutSupported = LaunchShortcut.isSupported(context),
                shortcutPinned = LaunchShortcut.isPinnedHere(context),
                manager = ServiceLocator.managerInstaller.installedManager(),
            )
        }
        viewModelScope.launch {
            val manager = ServiceLocator.managerInstaller.refreshInstalledManager()
            _presence.update { it.copy(manager = manager) }
        }
    }

    /** Removes the copy of the manager whose signature is refusing the install. */
    fun removeConflictingManager() {
        viewModelScope.launch {
            ServiceLocator.managerInstaller.removeConflicting()
            refreshPresence()
        }
    }

    /**
     * Asks the launcher to pin a Vector icon.
     *
     * Returns whether the request was accepted, not whether an icon appeared: the launcher puts its
     * own confirmation in front of the user, and may never come back. When it does,
     * [refreshPresence] runs and the row that offered this reports that it is done.
     */
    fun requestShortcut(): Boolean =
        LaunchShortcut.request(ServiceLocator.context) { refreshPresence() }

    fun installManagerApp() {
        viewModelScope.launch {
            ServiceLocator.managerInstaller.install()
            refreshPresence()
        }
    }

    fun acknowledgeManagerInstall() = ServiceLocator.managerInstaller.acknowledge()

    init {
        refreshPresence()
        // The binder may arrive after this ViewModel exists — injection order is not ours to
        // control — so status is re-derived whenever it changes rather than read once in init.
        viewModelScope.launch {
            // Both flows, because a refused binder leaves `service` null and only moves
            // `peerDescriptor`. Collecting `service` alone would see no change at all — it was
            // already null — and the header would sit on "not activated" for a framework that is
            // running and simply out of step with this build.
            combine(ServiceLocator.service, ServiceLocator.peerMismatch, diagnosticsRefresh) { service, _, _ -> service }
                .collectLatest { service ->
                    refreshStatus(service)
                }
        }
    }

    private suspend fun refreshStatus(service: IManagerService?) {
        if (service == null || !daemon.isAlive) {
            // A binder did arrive and was refused for speaking a different generation of the
            // interface, which is not the same thing as there being no framework — and saying "not
            // activated" for it sends the reader to reinstall something that is already running.
            val mismatch = ServiceLocator.peerMismatch.value
            _status.value =
                FrameworkStatus(
                    state =
                        if (mismatch != null) FrameworkState.Mismatched else FrameworkState.Inactive
                )
            return
        }

        val versionName = daemon.getFrameworkVersionName().getOrNull()
        val commit = daemon.getBuildStamp().getOrNull()
        val versionCode =
            daemon
                .getFrameworkVersionCode()
                .onFailure { e ->
                    logW("status: framework version code unavailable, update check skipped", e)
                }
                .getOrDefault(0L)
        val api = daemon.getLibxposedApiVersion().getOrNull()

        val sepolicyResult = daemon.isSepolicyLoaded()
        val systemServerResult = daemon.isSystemServerAttached()
        val healthFailure = sepolicyResult.exceptionOrNull() ?: systemServerResult.exceptionOrNull()
        if (healthFailure != null && healthFailure !is CancellationException) {
            logW(
                "status: framework health read failed",
                healthFailure,
            )
        }
        val sepolicy = sepolicyResult.getOrNull()
        val systemServer = systemServerResult.getOrNull()
        val dex2oat = daemon.getDex2OatWrapperState().getOrNull()
        val inliningFlag = daemon.isDex2OatInliningDisabled().getOrNull()
        val root = daemon.getRootImplementation().getOrNull()
        val notification = daemon.isStatusNotificationEnabled().getOrNull()

        val issues = buildList {
            if (sepolicy == false) add(HealthIssue.SepolicyNotLoaded)
            if (systemServer == false) add(HealthIssue.SystemServerNotInjected)
            // The wrapper and the property are two routes to one end, not a pair: the daemon
            // deletes `dalvik.vm.dex2oat-flags` when it mounts the wrapper over dex2oat and sets
            // it when it unmounts, so either route suppresses the inlining. A wrapper that is not
            // OK therefore only costs anything when the property is not carrying the flag either.
            if (dex2oat != null && dex2oat != IManagerService.DEX2OAT_OK && inliningFlag == false) {
                add(HealthIssue.Dex2oatWrapperBroken)
            }
        }

        _status.value =
            FrameworkStatus(
                state = if (issues.isEmpty() && sepolicy == true && systemServer == true) {
                    FrameworkState.Active
                } else {
                    FrameworkState.Degraded
                },
                commit = commit,
                versionName = versionName,
                versionCode = versionCode,
                apiVersion = api,
                issues = issues,
                dex2oatWrapperState = dex2oat,
                sepolicyLoaded = sepolicy,
                systemServerInjected = systemServer,
                dex2oatInliningFlag = inliningFlag,
                rootImplementation = root,
                notificationEnabled = notification,
            )

        if (versionCode > 0) {
            viewModelScope.launch { ServiceLocator.frameworkUpdates.refresh(versionCode, commit) }
        }
    }

    /**
     * Whether a newer framework build exists, on the channel this device is actually on.
     *
     * Refreshed off the back of the status read rather than on its own timer: the version code it
     * compares against comes from the same daemon call, and asking GitHub before we know what we
     * are running would compare against zero.
     */
    val frameworkUpdate: StateFlow<FrameworkUpdateState> = ServiceLocator.frameworkUpdates.state

    companion object {
        val Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HomeViewModel(
                        ServiceLocator.daemon,
                    )
                        as T
            }
    }
}
