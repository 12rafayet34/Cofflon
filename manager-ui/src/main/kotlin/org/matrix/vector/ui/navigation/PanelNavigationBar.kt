package org.matrix.vector.ui.navigation

import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.navigation3.runtime.NavKey
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.effect.CouiFloatingSurface
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.effect.couiFloatingSurface
import com.itos.coui.effect.couiNavigationFeedback
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.motion.couiPressMotion
import com.itos.coui.motion.couiTouchMotion
import com.itos.coui.motion.rememberCouiPressMotion
import com.itos.coui.motion.rememberCouiTouchMotion
import com.itos.coui.navigation.CouiNavigationBarDefaults
import com.itos.coui.navigation.CouiNavigationItem
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.theme.CouiTheme

val LocalPanelNavigationHeight = compositionLocalOf { 0.dp }

@Composable
fun PanelNavigationBar(
    panels: List<TopLevelDestination>,
    current: NavKey?,
    backdrop: CouiBackdrop? = null,
    onSelect: (NavKey) -> Unit,
) {
    val selected = panels.indexOfFirst { it.route == current }
    if (selected !in panels.indices) return
    val items = panels.map {
        CouiNavigationItem(title = stringResource(it.labelRes), icon = it.icon, selectedIcon = it.selectedIcon)
    }
    val onSelection: (Int) -> Unit = { index -> panels.getOrNull(index)?.let { onSelect(it.route) } }
    when {
        Build.VERSION.SDK_INT >= 34 && backdrop != null -> FloatingNavigationBar(items, selected, backdrop, onSelection)
        else -> StaticNavigationBar(items, selected, onSelection)
    }
}

@RequiresApi(34)
@Composable
private fun FloatingNavigationBar(
    items: List<CouiNavigationItem>,
    selected: Int,
    backdrop: CouiBackdrop,
    onSelection: (Int) -> Unit,
) {
    val renderer = remember {
        runCatching { CouiFloatingRenderer.standalone() }
            .onFailure { Log.w("PanelNavigationBar", "Could not initialize navigation material", it) }
            .getOrNull()
    }
    if (renderer == null) {
        StaticNavigationBar(items, selected, onSelection)
    } else {
        FloatingCapsule(items, selected, onSelection, backdrop, renderer)
    }
}

@RequiresApi(34)
@Composable
private fun FloatingCapsule(
    items: List<CouiNavigationItem>,
    selected: Int,
    onSelection: (Int) -> Unit,
    backdrop: CouiBackdrop,
    renderer: CouiFloatingRenderer,
) {
    val dark = CouiTheme.isDark
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val style = CouiNavigationBarDefaults.transparentActionStyle(dark)
    val material = style.material.copy(index = 1, extension = with(density) { 4.dp.roundToPx() })
    val shadow = style.shadow.copy(smoothCorner = true)
    val layer = rememberGraphicsLayer()
    val motion = rememberCouiTouchMotion(expanded = true)
    val press = rememberCouiPressMotion()
    val (spotlightInput, drawSpotlight) = rememberCouiSpotlight(
        interactive = true, preset = SpotlightPreset.OpaqueSmall2, dark = dark, color = material.lightColor,
    )
    var bounds by remember { mutableStateOf(IntSize.Zero) }
    var preview by remember { mutableIntStateOf(-1) }
    val select by rememberUpdatedState(onSelection)
    val insets = WindowInsets.tappableElement
    val bottom = if (insets.getBottom(density) == 0) 24.dp else 16.dp
    Box(
        Modifier.fillMaxWidth()
            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottom),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.widthIn(max = 400.dp).fillMaxWidth().height(56.dp)
                .onSizeChanged { bounds = it }
                .couiFloatingSurface(
                    backdrop, renderer, material, shadow, CouiCapsuleShape, layer, LocalCouiContourGlowEnabled.current,
                ) {
                    CouiFloatingSurface(
                        bounds = Rect(Offset(motion.translationX.value, motion.translationY.value), bounds.toSize()),
                        scaleX = motion.scaleX.value + press.scale.value - 1f,
                        scaleY = motion.scaleY.value + press.scale.value - 1f,
                    )
                },
        ) {
            Row(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        translationX = motion.translationX.value
                        translationY = motion.translationY.value
                        scaleX = motion.scaleX.value + press.scale.value - 1f
                        scaleY = motion.scaleY.value + press.scale.value - 1f
                    }
                    .couiTouchMotion(motion, expanded = true)
                    .couiPressMotion(press)
                    .then(spotlightInput)
                    .drawWithContent { layer.record { this@drawWithContent.drawContent() } }
                    .drawBehind { drawSpotlight?.invoke(this) }
                    .padding(horizontal = 12.dp)
                    .pointerInput(items.size, rtl) {
                        fun indexAt(x: Float): Int {
                            val index = (x * items.size / size.width).toInt().coerceIn(items.indices)
                            return if (rtl) items.lastIndex - index else index
                        }
                        detectHorizontalDragGestures(
                            onDragStart = { preview = indexAt(it.x) },
                            onDragEnd = {
                                val target = preview
                                preview = -1
                                if (target in items.indices) select(target)
                            },
                            onDragCancel = { preview = -1 },
                            onHorizontalDrag = { change, _ -> preview = indexAt(change.position.x) },
                        )
                    }
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val foreground = if (dark) Color.White else Color.Black
                val highlighted = if (preview >= 0) preview else selected
                items.forEachIndexed { index, item ->
                    val active = index == highlighted
                    val tint = foreground.copy(alpha = if (active) 230f / 255f else 184f / 255f)
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        Modifier.weight(1f).height(48.dp)
                            .couiNavigationFeedback(dark, interaction)
                            .selectable(index == selected, interaction, null, role = Role.Tab, onClick = { select(index) })
                            .padding(top = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            if (active) item.selectedIcon else item.icon, null,
                            Modifier.size(CouiPageDefaults.iconSize), colorFilter = ColorFilter.tint(tint),
                        )
                        BasicText(
                            item.title,
                            modifier = Modifier.padding(top = 2.dp),
                            style = TextStyle(color = tint, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StaticNavigationBar(
    items: List<CouiNavigationItem>,
    selected: Int,
    onSelection: (Int) -> Unit,
) {
    val colors = CouiTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(CouiCapsuleShape).background(colors.card).selectableGroup()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val active = selected == index
            val foreground = if (active) colors.onSurface else colors.onSurfaceVariant
            val source = remember { MutableInteractionSource() }
            Column(
                modifier = Modifier.weight(1f).heightIn(min = CouiPageDefaults.rowMinHeight)
                    .clip(CouiCapsuleShape)
                    .background(if (active) colors.onSurface.copy(alpha = 0.10f) else Color.Transparent)
                    .couiButtonFeedback(CouiTheme.isDark, source)
                    .selectable(active, source, null, role = Role.Tab, onClick = { onSelection(index) }),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    imageVector = if (active) item.selectedIcon else item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(CouiPageDefaults.iconSize),
                    colorFilter = ColorFilter.tint(foreground),
                )
                BasicText(
                    text = item.title,
                    style = CouiTheme.typography.label.copy(color = foreground),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
