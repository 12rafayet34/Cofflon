package org.matrix.vector.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.itos.coui.theme.CouiTheme

@Composable
private fun cycle() = rememberInfiniteTransition(label = "progress").animateFloat(
    0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "phase",
)

@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = CouiTheme.colorScheme.controlAccent,
    strokeWidth: Dp = 4.dp,
) {
    val phase = cycle()
    Canvas(modifier.size(40.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
        val stroke = strokeWidth.toPx()
        val diameter = (size.minDimension - stroke).coerceAtLeast(0f)
        drawArc(color, phase.value * 360f, 90f, false,
            topLeft = center - Offset(diameter / 2, diameter / 2), size = Size(diameter, diameter),
            style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

@Composable
fun LinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = CouiTheme.colorScheme.controlAccent,
    trackColor: Color = CouiTheme.colorScheme.outlineVariant,
) {
    LinearTrack(modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress().fraction(), 0f..1f) },
        color, trackColor) { 0f..progress().fraction() }
}

@Composable
fun LinearProgressIndicator(modifier: Modifier = Modifier) {
    val phase = cycle()
    val colors = CouiTheme.colorScheme
    LinearTrack(modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
        colors.controlAccent, colors.outlineVariant) {
        val end = phase.value * 1.3f
        (end - 0.3f).fraction()..end.fraction()
    }
}

@Composable
private fun LinearTrack(modifier: Modifier, color: Color, track: Color, segment: () -> ClosedFloatingPointRange<Float>) {
    Canvas(modifier.size(240.dp, 4.dp)) {
        drawRect(track)
        val range = segment()
        val width = size.width * (range.endInclusive - range.start)
        val start = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) range.start else 1f - range.endInclusive
        if (width > 0f) drawRect(color, Offset(size.width * start, 0f), Size(width, size.height))
    }
}

private fun Float.fraction() = if (isNaN()) 0f else coerceIn(0f, 1f)
