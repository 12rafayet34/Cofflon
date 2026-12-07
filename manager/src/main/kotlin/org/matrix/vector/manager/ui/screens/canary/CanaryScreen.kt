package org.matrix.vector.manager.ui.screens.canary

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import org.matrix.vector.ui.components.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Item
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import org.matrix.vector.manager.R
import org.matrix.vector.manager.data.github.GitHubRepository
import org.matrix.vector.manager.data.github.TimelineCommit
import org.matrix.vector.manager.data.repository.CanaryItem
import org.matrix.vector.manager.data.repository.CanaryOverview
import org.matrix.vector.manager.data.repository.CanarySpan
import org.matrix.vector.manager.ui.components.exactTime
import org.matrix.vector.manager.ui.screens.home.DiagnosticPage
import org.matrix.vector.ui.store.TonalCard

@Composable
fun CanaryScreen(
    onNavigateBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onInstall: (Long) -> Unit,
    onOpenUpdates: () -> Unit,
    viewModel: CanaryViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
) {
    val board by viewModel.board.collectAsStateWithLifecycle()

    DiagnosticPage(
        title = stringResource(R.string.settings_canary),
        onNavigateBack = onNavigateBack,
    ) {
        item("overview") { Preamble(board.overview) }
        item("actions") {
            TonalCard {
                CanaryAction(R.string.update_title, onOpenUpdates)
                Divider()
                CanaryAction(R.string.canary_open_actions) { onOpenUrl(GitHubRepository.CANARY_URL) }
            }
        }
        when {
            !board.loaded || (board.refreshing && board.items.isEmpty()) -> item("loading") {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            board.items.isEmpty() -> item("empty") {
                val message = if (board.buildsUnavailable) R.string.canary_builds_unavailable else R.string.canary_none
                CanaryCard(R.string.settings_canary, stringResource(message)) {
                    Button(text = stringResource(R.string.retry), onClick = viewModel::retry)
                }
            }
            else -> {
                if (!board.refreshing && board.historyUnavailable) {
                    item("history-unavailable") {
                        CanaryCard(R.string.settings_canary, stringResource(R.string.canary_history_unavailable)) {
                            Button(text = stringResource(R.string.retry), onClick = viewModel::retry)
                        }
                    }
                }
                items(board.items, key = { item ->
                    when (item) {
                        is CanaryItem.Build -> item.span.release.tag
                        is CanaryItem.Installed -> "installed"
                    }
                }) { item ->
                    when (item) {
                        is CanaryItem.Build -> BuildCard(item.span, onInstall, onOpenUrl)
                        is CanaryItem.Installed -> TonalCard {
                            Item(summary = {
                                Text(text = stringResource(R.string.home_your_build, item.versionCode), kind = CouiTextKind.ItemSummary)
                            }) {
                                val label = if (item.ahead) stringResource(R.string.home_custom_build)
                                else pluralStringResource(R.plurals.home_commits_ahead, item.commitsAhead, item.commitsAhead)
                                Text(text = label, kind = CouiTextKind.ItemTitle)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanaryAction(title: Int, onClick: () -> Unit) {
    Item(onClick = onClick, trailing = { CanaryArrow() }) {
        Text(text = stringResource(title), kind = CouiTextKind.ItemTitle)
    }
}

@Composable
private fun CanaryArrow() {
    Image(CouiIcons.Outlined.Next, null, Modifier.size(20.dp),
        colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurfaceVariant))
}

@Composable
private fun Preamble(overview: CanaryOverview) {
    CanaryCard(R.string.canary_what_title, stringResource(R.string.canary_what_body)) {
        val position = when {
            overview.installedVersionCode <= 0 -> null
            overview.ahead && !overview.onCanary -> stringResource(R.string.canary_after_release)
            overview.ahead -> stringResource(R.string.canary_ahead)
            overview.diverged -> stringResource(R.string.canary_diverged)
            !overview.behind -> stringResource(R.string.canary_current)
            else -> pluralStringResource(R.plurals.canary_since_commits, overview.commitsAhead, overview.commitsAhead)
        }
        position?.let { Text(text = it, kind = CouiTextKind.ItemSummary, color = CouiTheme.colorScheme.onSurfaceVariant) }
        if (overview.behind && overview.fixed.isNotEmpty()) {
            Text(
                text = pluralStringResource(R.plurals.canary_fixed_since, overview.fixed.size, overview.fixed.size),
                kind = CouiTextKind.ItemTitle,
            )
            overview.fixed.take(3).forEach { issue ->
                Text(text = "#${issue.number}  ${issue.title}", kind = CouiTextKind.ItemSummary)
            }
        }
        Text(text = stringResource(R.string.canary_keep_body, GitHubRepository.CANARY_KEEP), kind = CouiTextKind.ItemSummary)
    }
}

@Composable
private fun BuildCard(span: CanarySpan, onInstall: (Long) -> Unit, onOpenUrl: (String) -> Unit) {
    val release = span.release
    val status = when {
        span.diverged -> stringResource(R.string.update_same_number)
        span.installed -> stringResource(R.string.update_installed)
        else -> null
    }
    TonalCard {
        Item(
            onClick = { onInstall(release.versionCode) },
            summary = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = listOfNotNull(exactTime(release.epochSeconds), span.head?.let { credit(it) }).joinToString("  ·  "),
                        kind = CouiTextKind.ItemSummary)
                    span.subject?.let { Text(text = it, kind = CouiTextKind.ItemSummary) }
                }
            },
            trailing = {
                val number = span.head?.pullRequest
                if (number == null) CanaryArrow()
                else Button(text = "#$number", style = CouiButtonStyle.Transparent,
                    onClick = { onOpenUrl("${GitHubRepository.REPO_URL}/pull/$number") })
            },
        ) {
            Column {
                Text(text = stringResource(R.string.canary_build, release.versionCode), kind = CouiTextKind.ItemTitle)
                status?.let { Text(text = it, kind = CouiTextKind.ItemSummary, color = CouiTheme.colorScheme.accentOnSurface) }
            }
        }
    }
}

@Composable
private fun CanaryCard(title: Int, body: String, content: @Composable () -> Unit) {
    TonalCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(title), kind = CouiTextKind.ItemTitle)
            Text(text = body, kind = CouiTextKind.ItemSummary)
            content()
        }
    }
}

@Composable
private fun credit(commit: TimelineCommit): String = when (commit.coAuthors.size) {
    0 -> commit.authorLogin
    1 -> stringResource(R.string.home_with_coauthor, commit.authorLogin, commit.coAuthors.first().login)
    else -> stringResource(R.string.home_with_coauthors, commit.authorLogin, commit.coAuthors.size)
}
