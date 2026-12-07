package org.matrix.vector.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
class MainPagerState(val pagerState: PagerState, private val scope: CoroutineScope) {
    private var targetPage by mutableStateOf<Int?>(null)
    private var animation: Job? = null

    val selectedPage: Int get() = targetPage ?: pagerState.currentPage

    fun animateToPage(page: Int) {
        if (page !in 0 until pagerState.pageCount || page == selectedPage) return
        animation?.cancel()
        targetPage = page
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                pagerState.scroll(MutatePriority.Default) {
                    with(pagerState) { updateTargetPage(page) }
                    val start = pagerState.currentPage + pagerState.currentPageOffsetFraction
                    Animatable(start).animateTo(
                        targetValue = page.toFloat(),
                        animationSpec = spring(dampingRatio = 0.90f, stiffness = 322.2f, visibilityThreshold = 0.0005f),
                    ) {
                        val position = value.coerceIn(0f, (pagerState.pageCount - 1).toFloat())
                        val nearestPage = position.roundToInt()
                        with(pagerState) { updateCurrentPage(nearestPage, position - nearestPage) }
                    }
                }
            } finally {
                if (animation === coroutineContext[Job]) {
                    targetPage = null
                    animation = null
                }
            }
        }
        animation = job
        job.start()
    }

    fun snapToPage(page: Int) {
        animation?.cancel()
        animation = null
        targetPage = null
        pagerState.requestScrollToPage(page)
    }
}
