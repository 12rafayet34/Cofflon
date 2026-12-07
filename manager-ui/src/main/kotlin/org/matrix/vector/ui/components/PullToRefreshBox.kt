package org.matrix.vector.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.theme.CouiTheme

@Composable
fun PullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    val refresh by rememberUpdatedState(onRefresh)
    var pull by remember(threshold, isRefreshing) { mutableFloatStateOf(0f) }
    val connection = remember(threshold, isRefreshing) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || isRefreshing || available.y >= 0f) return Offset.Zero
                val consumed = available.y.coerceAtLeast(-pull)
                pull += consumed
                return Offset(0f, consumed)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || isRefreshing || available.y <= 0f) return Offset.Zero
                pull += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val distance = pull
                pull = 0f
                if (!isRefreshing && distance >= threshold * 2) refresh()
                return if (distance > 0f && available.y > 0f) Velocity(0f, available.y) else Velocity.Zero
            }
        }
    }
    val ratio = (pull / (threshold * 2)).coerceIn(0f, 1f)
    val resting by animateFloatAsState(if (isRefreshing) 1f else ratio, label = "refresh indicator")
    val position = if (!isRefreshing && pull > 0f) ratio else resting
    Box(modifier.nestedScroll(connection)) {
        content()
        if (position > 0f) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = (position * 56 - 44).dp).alpha(position)
                    .size(40.dp).background(CouiTheme.colorScheme.card, CouiCapsuleShape),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }
    }
}
