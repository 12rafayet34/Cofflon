package org.matrix.vector.manager.ui.screens.modules

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.search.SearchBar
import com.itos.coui.search.rememberCouiSearchBarState
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBarButton
import org.matrix.vector.ui.R as UiR

internal val moduleBarInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
internal fun ModuleToolbarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = label, tint = CouiTheme.colorScheme.onSurface)
    }
    if (Build.VERSION.SDK_INT >= 34) TopAppBarButton(onClick = onClick) { content() }
    else IconButton(onClick = onClick, content = content)
}

@Composable
internal fun ModuleSearch(query: String, onQueryChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    var searching by rememberSaveable { mutableStateOf(false) }
    val closeSearch = {
        searching = false
        onQueryChange("")
    }
    BackHandler(searching, closeSearch)
    SearchBar(
        modifier = modifier.semantics { contentDescription = label },
        state = rememberCouiSearchBarState(searching),
        query = query,
        onQueryChange = onQueryChange,
        onExpandedChange = { if (it) searching = true else closeSearch() },
        placeholder = if (searching) label else "",
        cancelText = stringResource(UiR.string.store_cancel),
        clearDescription = stringResource(UiR.string.store_clear_search),
    )
}

@Composable
internal fun ModuleTonalCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(CouiShape(18.dp)).background(CouiPageDefaults.themeColors().card).then(modifier)) {
        content()
    }
}

@Composable
internal fun ModulePill(label: String) {
    val colors = CouiTheme.colorScheme
    Text(
        modifier = Modifier.background(colors.accent.copy(alpha = 0.12f), CouiCapsuleShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        text = label,
        kind = CouiTextKind.GroupTitle,
        color = colors.accentOnSurface,
        maxLines = 1,
    )
}
