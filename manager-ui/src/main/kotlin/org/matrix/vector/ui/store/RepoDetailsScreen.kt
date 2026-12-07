package org.matrix.vector.ui.store

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Share
import org.matrix.vector.ui.components.CircularProgressIndicator
import org.matrix.vector.ui.components.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.segmentbutton.SegmentedControl
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.text.rememberCouiTextStyle
import com.itos.coui.theme.CouiTheme
import com.itos.coui.theme.LocalCouiTextStyle
import com.itos.coui.topappbar.LargeTopAppBar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.matrix.vector.ui.R
import org.matrix.vector.ui.components.CouiIconAction

@Composable
fun RepoDetailsScreen(
    packageName: String,
    onNavigateBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    dataSource: StoreDataSource,
    settings: StoreSettings,
    host: StoreInstallHost? = null,
    fetchSubresource: ((WebResourceRequest) -> WebResourceResponse?)? = null,
    contextForWebView: ((Context, Boolean) -> Context)? = null,
) {
    val backgroundScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    val viewModel: RepoDetailsViewModel = viewModel(
        key = packageName,
        factory = viewModelFactory {
            initializer { RepoDetailsViewModel(packageName, dataSource, settings, host, backgroundScope) }
        },
    )
    val state by viewModel.state.collectAsState()
    val install by viewModel.installState.collectAsState()
    val muted by viewModel.updatesMuted.collectAsState()
    var confirming by remember { mutableStateOf<Pair<Release, ReleaseAsset>?>(null) }
    var retryAsset by remember { mutableStateOf<Pair<Release, ReleaseAsset>?>(null) }
    val busy = install is InstallStep.Downloading || install is InstallStep.Installing || install is InstallStep.Confirming
    val installPackage = when (val step = install) {
        is InstallStep.Downloading -> step.packageName
        is InstallStep.Installing -> step.packageName
        is InstallStep.Confirming -> step.packageName
        is InstallStep.Failed -> step.packageName
        else -> null
    }
    val module = state.module
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val releasesScroll = rememberLazyListState()
    val informationScroll = rememberLazyListState()
    val reading by remember {
        derivedStateOf {
            when (pager.currentPage) {
                1 -> releasesScroll.isScrollInProgress
                2 -> informationScroll.isScrollInProgress
                else -> false
            }
        }
    }
    val onInstall: ((Release, ReleaseAsset) -> Unit)? = if (host != null) {
        { release, asset -> confirming = release to asset }
    } else null

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { BasicText(stringResource(R.string.store_details_title), style = LocalCouiTextStyle.current) },
                navigationIcon = {
                    StoreToolbarButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onNavigateBack)
                },
                actions = {
                    module?.repoUrl.webUrl()?.let { url ->
                        StoreToolbarButton(Icons.Rounded.Link, stringResource(R.string.store_open_module)) {
                            onOpenUrl(url)
                        }
                    }
                },
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
        },
        bottomBar = {
            if (host != null && installPackage == packageName) {
                InstallFeedback(install, onRetry = {
                    confirming = retryAsset
                    viewModel.acknowledgeInstall()
                }, canRetry = retryAsset != null, onDismiss = viewModel::acknowledgeInstall)
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).padding(top = 8.dp)) {
            if (module == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (state.fetch == DetailFetch.Loading) CircularProgressIndicator()
                    else RetryMessage(stringResource(R.string.store_unreachable), viewModel::fetchDetails)
                }
            } else {
                DetailHeader(state, module, Modifier.padding(horizontal = 12.dp))
                DetailTabs(pager.currentPage) { index -> scope.launch { pager.animateScrollToPage(index) } }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = !reading,
                    flingBehavior = PagerDefaults.flingBehavior(state = pager, snapPositionalThreshold = 0.65f),
                ) { page ->
                    when (page) {
                        0 -> ReadmeTab(module, state.fetch, viewModel::fetchDetails, onOpenUrl,
                            fetchSubresource, contextForWebView)
                        1 -> ReleasesTab(state, releasesScroll, onOpenUrl, viewModel::fetchDetails,
                            onInstall = onInstall,
                            installEnabled = !busy,
                        )
                        else -> InformationTab(module, informationScroll, muted, viewModel::setUpdatesMuted, onOpenUrl)
                    }
                }
            }
        }
    }

    if (host != null) {
        ConfirmInstall(
            module = module,
            packageName = packageName,
            asset = confirming?.second,
            visible = confirming != null,
            silent = host.silentInstall,
            onDismiss = { confirming = null },
            onConfirm = {
                confirming?.let { (release, asset) ->
                    retryAsset = release to asset
                    confirming = null
                    viewModel.acknowledgeInstall()
                    viewModel.install(asset, release.version)
                }
            },
        )
    }
}

@Composable
private fun DetailHeader(state: RepoDetailsState, module: OnlineModule, modifier: Modifier) {
    TonalCard(modifier) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = module.title, kind = CouiTextKind.ItemTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            StoreSummary(stringResource(R.string.store_package_name, module.name))
            if (state.installed != null) {
                Box(Modifier.padding(vertical = 6.dp)) { TonalCardDivider() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f, fill = false)) {
                        val version = state.installed.versionName
                        StorePill(text = if (version.isNotBlank()) stringResource(R.string.store_installed_version, version)
                            else stringResource(R.string.store_badge_installed), icon = Icons.Rounded.Check)
                    }
                    if (state.upgradable) {
                        StorePill(stringResource(if (state.sameVersion) R.string.store_reinstall else R.string.store_update_required), accented = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTabs(selected: Int, onSelected: (Int) -> Unit) {
    val labels = listOf(
        stringResource(R.string.store_tab_readme),
        stringResource(R.string.store_tab_releases),
        stringResource(R.string.store_tab_information),
    )
    val colors = CouiPageDefaults.themeColors()
    val modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)
    if (Build.VERSION.SDK_INT >= 34) {
        SegmentedControl(modifier, labels, selected, onSelected, indicatorColor = colors.card)
    } else {
        Row(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                val chosen = selected == index
                val surface = if (chosen) Modifier.background(colors.card)
                    else Modifier.border(1.dp, CouiTheme.colorScheme.outlineVariant, CouiCapsuleShape)
                Box(
                    Modifier.weight(1f).clip(CouiCapsuleShape)
                        .then(surface)
                        .selectable(chosen, role = Role.Tab, onClick = { onSelected(index) })
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = label, kind = CouiTextKind.ItemTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun ReadmeTab(
    module: OnlineModule,
    fetch: DetailFetch,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    fetchSubresource: ((WebResourceRequest) -> WebResourceResponse?)?,
    contextForWebView: ((Context, Boolean) -> Context)?,
) {
    val html = module.readmeHTML
    if (!html.isNullOrBlank()) {
        StoreHtmlPane(html, Modifier.fillMaxSize(), onOpenUrl, fetchSubresource, contextForWebView)
    } else {
        DetailStatus(fetch, R.string.store_readme_missing, onRetry)
    }
}

@Composable
private fun ReleasesTab(
    state: RepoDetailsState,
    listState: LazyListState,
    onOpenUrl: (String) -> Unit,
    onRetry: () -> Unit,
    onInstall: ((Release, ReleaseAsset) -> Unit)?,
    installEnabled: Boolean,
) {
    if (state.releases.isEmpty()) {
        DetailStatus(state.fetch, R.string.store_releases_none, onRetry)
        return
    }
    var older by rememberSaveable { mutableStateOf(false) }
    val releases = if (older) state.releases else state.releases.take(1)
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(releases, key = { index, release -> release.key(index) }) { _, release ->
            val installLabel = when {
                state.upgradable && release.version == state.latest ->
                    if (state.sameVersion) R.string.store_reinstall else R.string.store_install_update
                release.version?.sameVersionAs(state.installed) == true -> R.string.store_reinstall
                else -> R.string.store_install
            }
            ReleaseCard(release, onOpenUrl, onInstall, installEnabled, installLabel)
        }
        if (!older && state.releases.size > 1) {
            item(key = "older") {
                Button(Modifier.fillMaxWidth(), stringResource(R.string.store_show_older), onClick = { older = true })
            }
        }
        if (state.fetch == DetailFetch.Unavailable) {
            item(key = "partial") { RetryMessage(stringResource(R.string.store_detail_partial), onRetry) }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: Release,
    onOpenUrl: (String) -> Unit,
    onInstall: ((Release, ReleaseAsset) -> Unit)?,
    installEnabled: Boolean,
    installLabel: Int,
) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = CouiTheme.colorScheme
    val version = release.version?.versionName ?: release.tagName ?: release.name.orEmpty()
    val date = release.publishedAt.asRepositoryDate(locale)
    var showFullNotes by rememberSaveable { mutableStateOf(false) }
    var notesOverflow by remember { mutableStateOf(false) }
    TonalCard {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(modifier = Modifier.weight(1f), text = version, kind = CouiTextKind.ItemTitle,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (release.isPrerelease == true) StorePill(stringResource(R.string.store_badge_prerelease))
                if (date != null) StoreSummary(date, maxLines = 1)
            }
            release.tagName?.takeIf { it != version }?.let { StoreSummary(it, maxLines = 1) }
            TonalCardDivider()
            release.name?.takeIf { it.isNotBlank() && it != version }?.let {
                Text(text = it, kind = CouiTextKind.SheetTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            release.descriptionHTML?.takeIf { it.isNotBlank() }?.let { html ->
                val notes = remember(html, colors.accentOnSurface, colors.onSurface) {
                    releaseNotes(html, colors.accentOnSurface, colors.onSurface)
                }
                BasicText(
                    text = notes,
                    style = rememberCouiTextStyle(CouiTextKind.ItemTitle),
                    color = { colors.onSurfaceVariant },
                    maxLines = if (showFullNotes) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!showFullNotes) notesOverflow = it.hasVisualOverflow },
                )
                if (notesOverflow) {
                    Button(text = stringResource(if (showFullNotes) R.string.store_release_notes_hide else R.string.store_release_notes),
                        onClick = { showFullNotes = !showFullNotes }, style = CouiButtonStyle.Transparent)
                }
            }
            val assets = release.releaseAssets.orEmpty().filter { it.downloadUrl.webUrl() != null || !it.name.isNullOrBlank() }
            if (assets.isNotEmpty()) {
                TonalCardDivider()
                assets.forEach { asset -> AssetRow(release, asset, onOpenUrl, onInstall, installEnabled, installLabel) }
            }
            release.url.webUrl()?.let { url ->
                Button(text = stringResource(R.string.store_open_release), onClick = { onOpenUrl(url) },
                    style = CouiButtonStyle.Transparent)
            }
        }
    }
}

@Composable
private fun AssetRow(
    release: Release,
    asset: ReleaseAsset,
    onOpenUrl: (String) -> Unit,
    onInstall: ((Release, ReleaseAsset) -> Unit)?,
    installEnabled: Boolean,
    installLabel: Int,
) {
    val context = LocalContext.current
    val downloads = asset.downloadCount?.let { pluralStringResource(R.plurals.store_asset_downloads, it, it) }
    val size = Formatter.formatShortFileSize(context, asset.size)
    val shareLabel = stringResource(R.string.store_share_asset)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(text = asset.name.orEmpty(), kind = CouiTextKind.ItemTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            StoreSummary(listOfNotNull(size, downloads).joinToString(" / "))
        }
        asset.downloadUrl.webUrl()?.let { url ->
            CouiIconAction(Icons.Rounded.Share, shareLabel, CouiTheme.colorScheme.onSurface) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                context.startActivity(Intent.createChooser(send, shareLabel))
            }
            val apk = asset.isApk && onInstall != null
            Button(text = stringResource(if (apk) installLabel else R.string.store_attachment),
                enabled = !apk || installEnabled,
                onClick = {
                    if (apk) onInstall(release, asset)
                    else try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: ActivityNotFoundException) {
                        onOpenUrl(url)
                    }
                })
        }
    }
}

@Composable
private fun InformationTab(
    module: OnlineModule,
    listState: LazyListState,
    muted: Boolean,
    onMute: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val homepage = module.homepageUrl.webUrl()
    val people = module.collaborators.orEmpty().filter { !it.name.isNullOrBlank() || !it.login.isNullOrBlank() }
    val authors = module.additionalAuthors.orEmpty().filter { !it.name.isNullOrBlank() }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (homepage != null) {
            item { InfoCard(Icons.Rounded.Link, stringResource(R.string.store_info_homepage), homepage) { onOpenUrl(homepage) } }
        }
        if (people.isNotEmpty() || authors.isNotEmpty()) {
            item {
                Text(modifier = Modifier.padding(start = 12.dp, top = 6.dp),
                    text = stringResource(R.string.store_info_collaborators), kind = CouiTextKind.GroupTitle)
            }
            itemsIndexed(people) { _, person ->
                val login = person.login?.takeIf { it.isNotBlank() }
                val title = person.name?.takeIf { it.isNotBlank() } ?: login.orEmpty()
                val profile = login?.takeIf { it.matches(Regex("[A-Za-z0-9-]+")) }
                InfoCard(Icons.Rounded.PersonOutline, title, login?.takeIf { it != title },
                    onClick = profile?.let { { onOpenUrl("https://github.com/$it") } })
            }
            itemsIndexed(authors) { _, author ->
                val link = author.link.webUrl()
                InfoCard(Icons.Rounded.PersonOutline, author.name.orEmpty(), link,
                    onClick = link?.let { { onOpenUrl(it) } })
            }
        }
        if (homepage == null && people.isEmpty() && authors.isEmpty()) {
            item { StoreSummary(stringResource(R.string.store_information_missing), Modifier.padding(12.dp)) }
        }
        item {
            TonalCard {
                val label = stringResource(R.string.store_mute_updates)
                Item(
                    summary = { StoreSummary(stringResource(R.string.store_mute_updates_summary)) },
                    trailing = { Switch(checked = muted, onCheckedChange = onMute) },
                    title = { Text(text = label, kind = CouiTextKind.ItemTitle) },
                )
            }
        }
    }
}

private fun String?.webUrl(): String? = this?.takeIf {
    val uri = Uri.parse(it)
    (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
        !uri.host.isNullOrBlank()
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, summary: String?, onClick: (() -> Unit)? = null) {
    TonalCard {
        Item(
            icon = { Image(icon, null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurface)) },
            summary = summary?.let { { StoreSummary(it, maxLines = 2) } },
            onClick = onClick,
            trailing = {
                if (onClick != null) Image(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                    Modifier.size(20.dp), colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurfaceVariant))
            },
            title = { Text(text = title, kind = CouiTextKind.ItemTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
    }
}

@Composable
private fun DetailStatus(fetch: DetailFetch, emptyLabel: Int, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (fetch) {
            DetailFetch.Loading -> CircularProgressIndicator()
            DetailFetch.Unavailable -> RetryMessage(stringResource(R.string.store_detail_partial), onRetry)
            DetailFetch.Loaded -> StoreSummary(stringResource(emptyLabel), Modifier.padding(24.dp))
        }
    }
}

@Composable
private fun RetryMessage(message: String, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StoreSummary(message)
        Button(text = stringResource(R.string.retry), onClick = onRetry)
    }
}

@Composable
private fun InstallFeedback(install: InstallStep, canRetry: Boolean, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().background(CouiPageDefaults.themeColors().card).navigationBarsPadding().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (install) {
            is InstallStep.Downloading -> {
                val done = Formatter.formatShortFileSize(context, install.bytes)
                val total = Formatter.formatShortFileSize(context, install.total)
                Text(text = stringResource(R.string.store_downloading, done, total), kind = CouiTextKind.ItemTitle)
                if (install.total > 0) {
                    LinearProgressIndicator(progress = { install.bytes.toFloat() / install.total }, modifier = Modifier.fillMaxWidth())
                } else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            is InstallStep.Installing, is InstallStep.Confirming -> {
                val label = if (install is InstallStep.Confirming) R.string.store_confirming else R.string.store_installing
                Text(text = stringResource(label), kind = CouiTextKind.ItemTitle)
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            is InstallStep.Failed -> {
                val message = install.reason?.let { stringResource(R.string.store_install_failed_reason, install.packageName, it) }
                    ?: stringResource(R.string.store_install_failed, install.packageName)
                Text(text = message, kind = CouiTextKind.ItemTitle)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canRetry) Button(text = stringResource(R.string.retry), onClick = onRetry)
                    Button(text = stringResource(R.string.store_cancel), onClick = onDismiss)
                }
            }
            else -> Unit
        }
    }
}
