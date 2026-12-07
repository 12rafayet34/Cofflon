package org.matrix.vector.manager.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import org.matrix.vector.ui.theme.SeedScheme
import org.matrix.vector.ui.theme.ThemeMode
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import com.itos.coui.theme.CouiTheme
import org.matrix.vector.manager.di.ServiceLocator

@Composable
fun VectorTheme(content: @Composable () -> Unit) {
    val settings = ServiceLocator.settings
    val modeKey by settings.themeMode.collectAsState()
    val dynamicRequested by settings.dynamicColor.collectAsState()
    val seed by settings.seedColor.collectAsState()

    val dark =
        when (ThemeMode.from(modeKey)) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }

    val context = LocalContext.current
    val scheme = if (dynamicRequested) {
        val accent = if (Build.VERSION.SDK_INT >= 34) {
            if (dark) android.R.color.system_primary_dark else android.R.color.system_primary_light
        } else {
            if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600
        }
        val onAccent = if (Build.VERSION.SDK_INT >= 34) {
            if (dark) android.R.color.system_on_primary_dark else android.R.color.system_on_primary_light
        } else {
            if (dark) android.R.color.system_accent1_800 else android.R.color.system_accent1_0
        }
        SeedScheme.withAccent(dark, Color(context.getColor(accent)), Color(context.getColor(onAccent)))
    } else remember(seed, dark) { SeedScheme.of(seed, dark) }

    CouiTheme(darkTheme = dark, colorScheme = scheme) {
        ProvideCouiMenuBackdrop { windowSource ->
            Box(Modifier.fillMaxSize().then(windowSource).background(scheme.background)) {
                content()
            }
        }
    }
}
