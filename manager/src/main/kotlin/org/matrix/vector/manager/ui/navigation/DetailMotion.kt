package org.matrix.vector.manager.ui.navigation

import android.view.RoundedCorner
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.itos.coui.theme.CouiTheme

internal fun detailPush(direction: Int) = slideInHorizontally(tween(500)) { direction * it } togetherWith
    slideOutHorizontally(tween(500)) { -direction * it / 4 }

internal fun detailPop(direction: Int, predictive: Boolean = false) =
    slideInHorizontally(if (predictive) tween(500, easing = LinearEasing) else spring(stiffness = 146f)) {
        -direction * it / 4
    } togetherWith slideOutHorizontally(
        if (predictive) tween(500, easing = LinearEasing) else spring(stiffness = 146f),
    ) { direction * it }

internal const val DetailRootContentKey = "detail-overlay-root"

@Composable
internal fun rememberDetailMotion(): NavEntryDecorator<NavKey> {
    val view = LocalView.current
    val density = LocalDensity.current
    val radius = with(density) {
        (view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0).toDp()
    }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return remember(radius, rtl) {
        NavEntryDecorator { entry ->
            if (entry.contentKey == DetailRootContentKey) {
                entry.Content()
            } else {
                val progress by LocalNavAnimatedContentScope.current.transition.animateFloat(
                    transitionSpec = { tween(500, easing = LinearEasing) }, label = "Detail geometry",
                ) { state -> if (state == EnterExitState.Visible) 0f else 1f }
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val amount = progress.coerceIn(0f, 1f)
                        val main = maxOf(radius, 0.dp) * amount
                        shape = RoundedCornerShape(topStart = main, bottomStart = main)
                        clip = amount > 0f
                        transformOrigin = TransformOrigin(if (rtl) 0f else 1f, 0.5f)
                        scaleX = 1f - 0.015f * amount
                        scaleY = scaleX
                    }.background(CouiTheme.colorScheme.background).drawWithContent {
                        drawContent()
                        if (progress > 0f) drawRect(Color.Black, alpha = 0.15f * progress)
                    },
                ) { entry.Content() }
            }
        }
    }
}
