package org.matrix.vector.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.search.SearchBar
import com.itos.coui.search.rememberCouiSearchBarState
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.theme.CouiTheme
import org.matrix.vector.ui.R

@Composable
fun CouiSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    showIdlePlaceholder: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(query.isNotEmpty()) }
    val closeSearch = {
        expanded = false
        if (query.isNotEmpty()) onQueryChange("")
    }
    BackHandler(expanded, closeSearch)

    Row(modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        SearchBar(
            modifier = Modifier.weight(1f).semantics { contentDescription = placeholder },
            state = rememberCouiSearchBarState(expanded),
            query = query,
            onQueryChange = onQueryChange,
            onExpandedChange = { if (it) expanded = true else closeSearch() },
            placeholder = if (expanded || showIdlePlaceholder) placeholder else "",
            cancelText = stringResource(R.string.store_cancel),
            clearDescription = stringResource(R.string.store_clear_search),
        )
        if (expanded && trailing != null) {
            Row(Modifier.padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}

@Composable
internal fun CouiIconAction(
    icon: ImageVector,
    label: String,
    tint: Color = CouiTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(48.dp).clip(CouiCapsuleShape)
            .couiButtonFeedback(CouiTheme.isDark, interaction, enabled = enabled)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(icon, label, Modifier.size(24.dp), colorFilter = ColorFilter.tint(tint))
    }
}
