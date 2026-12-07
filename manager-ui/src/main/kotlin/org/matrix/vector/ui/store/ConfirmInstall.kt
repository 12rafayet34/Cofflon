package org.matrix.vector.ui.store

import org.matrix.vector.ui.R
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.dialog.CouiDialogAction
import com.itos.coui.dialog.CouiDialogActionStyle
import com.itos.coui.dialog.Dialog

/**
 * The consent gate — and parasitically it is the *only* one.
 *
 * Where the manager inherits `INSTALL_PACKAGES` (shell-mode), the commit that follows installs a
 * third-party APK with no system confirmation at all; standalone, the platform asks as usual. The
 * dialog therefore names the module, the version, the file and its size before anything is
 * downloaded, and says which of the two is about to happen. [silent] — whether the host installs
 * without a further system prompt — is passed in rather than read here, because only the app knows
 * which mode its installer runs in.
 */
@Composable
fun ConfirmInstall(
    module: OnlineModule?,
    packageName: String,
    asset: ReleaseAsset,
    silent: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val body = installConsentBody(asset, packageName)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.store_confirm_title, module?.title ?: packageName)) },
        text = {
            Column {
                Text(body)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.store_confirm_trust),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (silent) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.store_confirm_silent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text(stringResource(R.string.store_install)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.store_cancel)) }
        },
    )
}

@Composable
internal fun ConfirmInstall(
    module: OnlineModule?,
    packageName: String,
    asset: ReleaseAsset?,
    visible: Boolean,
    silent: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var lastAsset by remember { mutableStateOf<ReleaseAsset?>(null) }
    if (asset != null) SideEffect { lastAsset = asset }
    val displayAsset = asset ?: lastAsset
    Dialog(
        visible = visible,
        title = stringResource(R.string.store_confirm_title, module?.title ?: packageName),
        message = displayAsset?.let {
            val body = installConsentBody(it, packageName)
            val trust = stringResource(R.string.store_confirm_trust)
            val silentNotice = if (silent) stringResource(R.string.store_confirm_silent) else null
            listOfNotNull(body, trust, silentNotice).joinToString("\n\n")
        },
        confirmAction = CouiDialogAction(stringResource(R.string.store_install), onConfirm,
            style = CouiDialogActionStyle.Primary),
        dismissAction = CouiDialogAction(stringResource(R.string.store_cancel), onDismiss),
        onDismissRequest = onDismiss,
    )
}

@Composable
private fun installConsentBody(asset: ReleaseAsset, packageName: String): String {
    val size = Formatter.formatShortFileSize(LocalContext.current, asset.size)
    return stringResource(R.string.store_confirm_body, asset.name.orEmpty(), size, packageName)
}
