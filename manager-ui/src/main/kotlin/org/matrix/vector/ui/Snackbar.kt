package org.matrix.vector.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.matrix.vector.ui.navigation.LocalPanelNavigationHeight

enum class SnackbarTone { Neutral, Success, Working, Failure }

enum class SnackbarDuration(internal val millis: Long) {
    Short(4_000), Long(10_000), Indefinite(kotlin.Long.MAX_VALUE),
}

enum class SnackbarResult { Dismissed, ActionPerformed }

class SnackbarData internal constructor(
    internal val message: String,
    internal val actionLabel: String?,
    internal val duration: SnackbarDuration,
    internal val tone: SnackbarTone,
) {
    internal val result = CompletableDeferred<SnackbarResult>()

    fun dismiss() { result.complete(SnackbarResult.Dismissed) }

    internal fun performAction() { result.complete(SnackbarResult.ActionPerformed) }
}

@Stable
class SnackbarHostState {
    private val queue = Mutex()
    var currentSnackbarData by mutableStateOf<SnackbarData?>(null)
        private set

    suspend fun showSnackbar(
        message: String,
        actionLabel: String? = null,
        duration: SnackbarDuration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Indefinite,
        tone: SnackbarTone = SnackbarTone.Neutral,
    ): SnackbarResult = queue.withLock {
        val data = SnackbarData(message, actionLabel, duration, tone)
        currentSnackbarData = data
        try {
            data.result.await()
        } finally {
            currentSnackbarData = null
        }
    }
}

suspend fun SnackbarHostState.show(message: String, tone: SnackbarTone = SnackbarTone.Neutral) {
    currentSnackbarData?.dismiss()
    showSnackbar(message, duration = if (tone == SnackbarTone.Failure) SnackbarDuration.Long else SnackbarDuration.Short, tone = tone)
}

@Composable
fun SharedSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val data = hostState.currentSnackbarData
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(data, accessibility) {
        if (data != null && data.duration != SnackbarDuration.Indefinite) {
            val timeout = accessibility?.calculateRecommendedTimeoutMillis(
                data.duration.millis, containsIcons = true, containsText = true, containsControls = data.actionLabel != null,
            ) ?: data.duration.millis
            delay(timeout)
            data.dismiss()
        }
    }

    val visibility = remember { MutableTransitionState(false) }
    var displayed by remember { mutableStateOf<SnackbarData?>(null) }
    LaunchedEffect(data) {
        if (data != null) displayed = data
        visibility.targetState = data != null
    }
    val barHeight = LocalPanelNavigationHeight.current
    val bottom = if (barHeight > 0.dp) Modifier.padding(bottom = barHeight)
        else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    AnimatedVisibility(
        visibleState = visibility,
        modifier = modifier.then(bottom).padding(horizontal = 16.dp).padding(bottom = 16.dp),
        enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 4 },
        exit = fadeOut(tween(120)) + slideOutVertically(tween(120)) { it / 4 },
    ) {
        val message = displayed ?: return@AnimatedVisibility
        val colors = CouiTheme.colorScheme
        val icon = when (message.tone) {
            SnackbarTone.Neutral -> Icons.Rounded.Info
            SnackbarTone.Success -> Icons.Rounded.CheckCircle
            SnackbarTone.Working -> Icons.Rounded.Bolt
            SnackbarTone.Failure -> Icons.Rounded.ErrorOutline
        }
        Row(
            Modifier.background(colors.menuSurface, CouiShape(20.dp)).semantics {
                liveRegion = LiveRegionMode.Polite
                dismiss { message.dismiss(); true }
            }.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(icon, null, Modifier.size(20.dp), colorFilter = ColorFilter.tint(colors.accentOnSurface))
            Text(text = message.message, kind = CouiTextKind.ItemSummary, color = colors.onSurface, modifier = Modifier.weight(1f, fill = false))
            message.actionLabel?.let { label ->
                Button(text = label, onClick = message::performAction, style = CouiButtonStyle.Transparent)
            }
        }
    }
}
