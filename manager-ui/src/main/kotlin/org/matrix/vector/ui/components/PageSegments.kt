package org.matrix.vector.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itos.coui.segmentbutton.SegmentedControl
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme

@Composable
fun PageSegments(labels: List<String>, selected: Int, onSelected: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = CouiTheme.colorScheme
    if (Build.VERSION.SDK_INT >= 34) {
        SegmentedControl(modifier, labels, selected, onSelected)
    } else {
        Row(modifier.clip(CouiCapsuleShape).background(colors.card).padding(3.dp).selectableGroup()) {
            labels.forEachIndexed { index, label ->
                val active = index == selected
                Box(
                    Modifier.weight(1f).heightIn(min = 42.dp).clip(CouiCapsuleShape)
                        .then(if (active) Modifier.background(colors.accent.copy(alpha = 0.15f)) else Modifier)
                        .selectable(active, role = Role.Tab, onClick = { onSelected(index) })
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = label, kind = CouiTextKind.ItemTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
