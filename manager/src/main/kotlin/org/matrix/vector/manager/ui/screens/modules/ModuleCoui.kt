package org.matrix.vector.manager.ui.screens.modules

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBarButton

internal val moduleBarInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
internal fun ModuleToolbarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    if (Build.VERSION.SDK_INT >= 34) {
        TopAppBarButton(onClick = onClick) {
            Image(icon, label, Modifier.size(CouiPageDefaults.iconSize), colorFilter = ColorFilter.tint(CouiTheme.colorScheme.onSurface))
        }
    } else {
        ModuleIconButton(icon, label, onClick)
    }
}

@Composable
internal fun ModuleIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = CouiTheme.colorScheme.onSurface,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(CouiPageDefaults.rowMinHeight).clip(CouiCapsuleShape)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = enabled)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val color = if (enabled) tint else CouiPageDefaults.themeColors().disabled
        Image(icon, label, Modifier.size(CouiPageDefaults.iconSize), colorFilter = ColorFilter.tint(color))
    }
}

@Composable
internal fun ModulePill(label: String, muted: Boolean = false) {
    val colors = CouiTheme.colorScheme
    val background = if (muted) colors.onSurfaceVariant.copy(alpha = 0.06f) else colors.accent.copy(alpha = 0.12f)
    Text(
        modifier = Modifier.background(background, CouiCapsuleShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        text = label,
        kind = CouiTextKind.GroupTitle,
        color = if (muted) colors.onSurfaceVariant.copy(alpha = 0.62f) else colors.accentOnSurface,
        maxLines = 1,
    )
}
