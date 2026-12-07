package org.matrix.vector.manager.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import org.matrix.vector.ui.theme.SeedScheme
import org.matrix.vector.ui.theme.ThemeMode
import org.matrix.vector.ui.theme.toAmoled
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.theme.CouiPresets
import com.itos.coui.theme.CouiTheme
import org.matrix.vector.manager.di.ServiceLocator

@Composable
fun VectorTheme(content: @Composable () -> Unit) {
    val settings = ServiceLocator.settings
    val modeKey by settings.themeMode.collectAsState()
    val dynamicRequested by settings.dynamicColor.collectAsState()
    val amoled by settings.amoledBlack.collectAsState()
    val seed by settings.seedColor.collectAsState()

    val dark =
        when (ThemeMode.from(modeKey)) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }

    val context = LocalContext.current
    var scheme =
        when {
            dynamicRequested && dark -> dynamicDarkColorScheme(context)
            dynamicRequested -> dynamicLightColorScheme(context)
            else -> remember(seed, dark) { SeedScheme.of(seed, dark) }
        }
    if (dark && amoled) scheme = scheme.toAmoled()

    val preset = if (dark) CouiPresets.Dark else CouiPresets.Light
    val couiScheme = preset.copy(
        accent = scheme.primary,
        accentOnSurface = scheme.primary,
        onAccent = scheme.onPrimary,
        checkboxAccent = scheme.primary,
        menuCheckboxAccent = scheme.primary,
        background = if (dark && amoled) scheme.background else preset.background,
    )
    MaterialTheme(colorScheme = scheme) {
        CouiTheme(darkTheme = dark, colorScheme = couiScheme) {
            ProvideCouiMenuBackdrop { windowSource ->
                Box(Modifier.fillMaxSize().then(windowSource).background(couiScheme.background)) {
                    content()
                }
            }
        }
    }
}
