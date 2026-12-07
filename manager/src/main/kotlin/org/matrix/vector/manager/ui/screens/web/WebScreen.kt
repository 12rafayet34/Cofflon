package org.matrix.vector.manager.ui.screens.web

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import org.matrix.vector.ui.components.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.itos.coui.button.Button
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.CouiTopAppBarDefaults
import com.itos.coui.topappbar.TopAppBar
import org.matrix.vector.manager.R
import org.matrix.vector.manager.ui.screens.modules.ModuleIconButton
import kotlin.math.abs

/**
 * GitHub, inside Vector.
 *
 * Handing a link to an external browser is a jarring context switch, and doubly so parasitically:
 * the app the system knows about is the shell process, so the user leaves something that does not
 * look like an app and has no obvious way back. Keeping the page here means reviewing a pull
 * request or reading a discussion never costs them their place.
 *
 * Three things this has to get right, and the first is the one that is easy to get wrong:
 *
 * **The page must be in the app's theme, not the system's.** A `WebView` sets
 * `prefers-color-scheme` from the theme of the context it was constructed with, which resolves
 * through that context's configuration — so with the activity's own context, Vector in light mode
 * on a dark-themed phone renders a black GitHub page under a white app bar. The WebView is built
 * against a configuration context whose night bit is forced to match the Compose theme instead, and
 * algorithmic darkening is allowed so that sites with no dark mode of their own are darkened rather
 * than left glaring.
 *
 * **The seam must not show.** The bar, the screen container and the WebView's own background are
 * all the same surface colour, and the WebView's is set before the page paints — so there is no
 * white flash on load and no hard line between chrome and content.
 *
 * **It should get out of the way.** The bar retracts as the page scrolls down and returns on the
 * way up, which is what makes a full-screen reading surface feel immersive rather than framed.
 */
@Composable
fun WebScreen(url: String, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val dark = CouiTheme.isDark
    val colors = CouiTheme.colorScheme
    val surface = colors.surface
    val themedContext = remember(dark) { context.forWebView(dark) }

    var progress by remember(themedContext, url) { mutableIntStateOf(5) }
    var title by remember(themedContext, url) { mutableStateOf("") }
    var host by remember(themedContext, url) { mutableStateOf(Uri.parse(url).host.orEmpty()) }
    var secure by remember(themedContext, url) { mutableStateOf(url.startsWith("https")) }
    var barVisible by remember(themedContext, url) { mutableStateOf(true) }
    var canGoForward by remember(themedContext, url) { mutableStateOf(false) }
    var failed by remember(themedContext, url) { mutableStateOf(false) }
    var pageLoading by remember(themedContext, url) { mutableStateOf(true) }
    var contentReady by remember(themedContext, url) { mutableStateOf(false) }

    fun startLoading() {
        failed = false
        pageLoading = true
        progress = 5
        contentReady = false
        barVisible = true
    }

    val webView =
        remember(themedContext, url) {
            WebView(themedContext).apply {
                layoutParams =
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                // Painted before the page arrives, so loading never flashes white on a dark theme.
                setBackgroundColor(surface.toArgb())

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false

                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    // Only reaches content that defines no dark styles of its own; GitHub does, and
                    // keeps using them.
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
                }

                val touchSlop = ViewConfiguration.get(themedContext).scaledTouchSlop
                var touchY = 0f
                var dragDirection = 0
                var scrollAnchor = 0
                var loadId = 0L
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            touchY = event.rawY
                            dragDirection = 0
                            scrollAnchor = view.scrollY
                        }
                        MotionEvent.ACTION_MOVE -> if (event.pointerCount == 1) {
                            val distance = touchY - event.rawY
                            if (abs(distance) > touchSlop) {
                                val direction = if (distance > 0) 1 else -1
                                if (direction != dragDirection) scrollAnchor = view.scrollY
                                dragDirection = direction
                                touchY = event.rawY
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL,
                        MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> dragDirection = 0
                    }
                    false
                }
                setOnScrollChangeListener { view, _, scrollY, _, _ ->
                    if (scrollY <= 120) barVisible = true
                    else if (contentReady && !pageLoading && !failed && view.canScrollVertically(-1)) {
                        val delta = scrollY - scrollAnchor
                        if (dragDirection > 0 && delta > 12) barVisible = false
                        else if (dragDirection < 0 && delta < -12) barVisible = true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        if (pageLoading) progress = newProgress
                    }
                }
                webViewClient =
                    object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest,
                        ): Boolean {
                            val target = request.url ?: return false
                            val scheme = target.scheme?.lowercase()
                            // Anything that is not web traffic — intent://, market:// — has to
                            // leave, because a WebView cannot render it.
                            if (scheme != "http" && scheme != "https") {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, target)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                                return true
                            }
                            if (request.isForMainFrame) barVisible = true
                            return false
                        }

                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            loadId++
                            dragDirection = 0
                            startLoading()
                            title = ""
                            url?.let {
                                host = Uri.parse(it).host.orEmpty()
                                secure = it.startsWith("https")
                            }
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            if (url != view.url) return
                            progress = 100
                            pageLoading = false
                            canGoForward = view.canGoForward()
                            if (failed) return
                            title = view.title.orEmpty()
                            view.postVisualStateCallback(loadId, object : WebView.VisualStateCallback() {
                                override fun onComplete(requestId: Long) {
                                    if (requestId == loadId && !pageLoading && !failed) {
                                        contentReady = true
                                        dragDirection = 0
                                    }
                                }
                            })
                        }

                        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                            canGoForward = view.canGoForward()
                        }

                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (!request.isForMainFrame) return
                            failed = true
                            progress = 100
                            pageLoading = false
                            contentReady = false
                            barVisible = true
                            secure = false
                        }
                    }
                loadUrl(url)
            }
        }

    val reload = {
        startLoading()
        webView.reload()
    }
    val goBack = {
        barVisible = true
        if (webView.canGoBack()) webView.goBack() else onNavigateBack()
    }
    BackHandler(onBack = goBack)

    val toolbarBackdrop = rememberCouiBackdrop()
    Column(Modifier.fillMaxSize().background(surface).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val canAutoHide = contentReady && !pageLoading && !failed
        val toolbarVisibility = remember(canAutoHide) { MutableTransitionState(true) }
        toolbarVisibility.targetState = !canAutoHide || barVisible
        AnimatedVisibility(
            visibleState = toolbarVisibility,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Box {
                Box(Modifier.matchParentSize().couiBackdrop(toolbarBackdrop).background(surface))
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = title.ifBlank { host.ifBlank { url } },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                kind = CouiTextKind.TopBar,
                                color = colors.onSurface,
                            )
                            // The origin, stated plainly. A browser inside another app should
                            // never leave any doubt about whose page is being shown.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (secure) {
                                    Image(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp),
                                        colorFilter = ColorFilter.tint(colors.onSurfaceVariant),
                                    )
                                }
                                Text(
                                    text = host,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    kind = CouiTextKind.ItemSummary,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        ModuleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = goBack)
                    },
                    actions = {
                        ModuleIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            label = stringResource(R.string.web_forward),
                            onClick = {
                                barVisible = true
                                if (webView.canGoForward()) webView.goForward()
                            },
                            enabled = canGoForward,
                        )
                        ModuleIconButton(Icons.Rounded.Refresh, stringResource(R.string.status_refresh), onClick = reload)
                        ModuleIconButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = stringResource(R.string.web_open_external),
                            onClick = {
                                val current = webView.url ?: url
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(current))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    // Nothing registered for http on this device. The page is
                                    // already open here, so there is nothing to tell the user.
                                }
                            }
                        )
                    },
                    // Matches the page's own surface so chrome and content read as one plane
                    // rather than two stacked rectangles.
                    colors = CouiTopAppBarDefaults.colors(backgroundColor = surface),
                    backdrop = toolbarBackdrop,
                )
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth()) {
            // A hairline that only exists while loading; no permanent divider to break the plane.
            val shown by animateFloatAsState(
                targetValue = if (pageLoading) 1f else 0f,
                label = "webProgressAlpha",
            )
            if (shown > 0f) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp).alpha(shown),
                    color = colors.accent,
                    trackColor = colors.outlineVariant,
                )
            }
            Box(Modifier.fillMaxSize()) {
                key(webView) {
                    AndroidView(
                        factory = { webView },
                        modifier = Modifier.fillMaxSize(),
                        update = { it.visibility = if (failed) View.INVISIBLE else View.VISIBLE },
                        onRelease = { view ->
                            view.stopLoading()
                            view.destroy()
                        },
                    )
                }
                if (failed) {
                    Box(Modifier.fillMaxSize().background(surface), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(text = stringResource(R.string.web_load_failed), kind = CouiTextKind.ItemTitle, color = colors.onSurface)
                            Button(text = stringResource(R.string.retry), onClick = reload)
                        }
                    }
                }
            }
        }
    }
}
