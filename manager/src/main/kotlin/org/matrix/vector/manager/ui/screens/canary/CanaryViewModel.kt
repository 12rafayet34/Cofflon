package org.matrix.vector.manager.ui.screens.canary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.matrix.vector.manager.data.github.ClosedIssue
import org.matrix.vector.manager.data.github.CommunityFeed
import org.matrix.vector.manager.data.github.GitHubRepository
import org.matrix.vector.manager.data.repository.CanaryBoard
import org.matrix.vector.manager.data.repository.CanaryLayout
import org.matrix.vector.manager.data.repository.CatalogStatus
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.manager.logW

class CanaryViewModel : ViewModel() {

    private val daemon = ServiceLocator.daemon
    private val github = ServiceLocator.github
    private val updates = ServiceLocator.frameworkUpdates
    private val activityWindow = ServiceLocator.settings.activityWindowMonths

    private val feed = MutableStateFlow(CommunityFeed())
    private val closed = MutableStateFlow<List<ClosedIssue>?>(emptyList())
    private val attempted = MutableStateFlow(false)
    private val refreshRequest = MutableStateFlow(0)

    val board: StateFlow<CanaryBoard> =
        combine(feed, updates.state, closed, attempted, activityWindow) { commits, state, issues, asked, _ ->
                val since = github.activityWindowStart()
                CanaryLayout.build(commits, state, issues.orEmpty().filter { it.closedAtEpoch >= since }, asked)
                    .copy(
                        buildsUnavailable = state.catalogStatus == CatalogStatus.Unavailable,
                        historyUnavailable = commits.offline || issues == null,
                        refreshing = !asked,
                    )
            }
            // Off the main thread for the same reason the rail is: laying this out is a pass over
            // an archive that runs to thousands of commits, once per canary shown.
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CanaryBoard())

    init {
        viewModelScope.launch {
            combine(ServiceLocator.service, activityWindow, refreshRequest) { _, _, request -> request }
                .collectLatest { request ->
                    attempted.value = false
                    val freshness = if (request == 0) GitHubRepository.Freshness.Revalidate else GitHubRepository.Freshness.Force
                    coroutineScope {
                        launch { closed.value = github.closedIssues(freshness) }
                        launch { feed.value = github.load(freshness) }
                        launch {
                            val installed = daemon.getFrameworkVersionCode().getOrElse { e ->
                                logW("canary: framework version unavailable", e)
                                0L
                            }
                            updates.refresh(installed, daemon.getBuildStamp().getOrNull(), freshness)
                        }
                    }
                    attempted.value = true
                }
        }
    }

    fun retry() {
        refreshRequest.value += 1
    }
}
