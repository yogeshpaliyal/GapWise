package com.yogeshpaliyal.gapwise.nfc

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R

/** "Hold a tag to the back of your phone", then writes it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NfcWriteDialog(eventId: Long, onDone: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    var result by remember { mutableStateOf<NfcTags.Result?>(null) }
    val on = remember { NfcTags.enabled(context) }

    if (on && activity != null) {
        DisposableEffect(eventId) {
            NfcTags.startWriting(activity, eventId) { r ->
                if (r == NfcTags.Result.WRITTEN) com.yogeshpaliyal.gapwise.analytics.Analytics.event("feature_used", "feature" to "nfc_tag")
                activity.runOnUiThread { result = r }
            }
            onDispose { NfcTags.stop(activity) }
        }
    }

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(L10n.s(R.string.nfc_write)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val r = result
                when {
                    !on -> Text(L10n.s(R.string.nfc_off))
                    r == null -> {
                        LoadingIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(L10n.s(R.string.nfc_hold))
                    }
                    else -> Text(
                        L10n.s(
                            when (r) {
                                NfcTags.Result.WRITTEN -> R.string.nfc_written
                                NfcTags.Result.READ_ONLY -> R.string.nfc_read_only
                                NfcTags.Result.TOO_SMALL -> R.string.nfc_too_small
                                NfcTags.Result.FAILED -> R.string.nfc_failed
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        },
        confirmButton = {
            when {
                !on -> TextButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    onDone()
                }) { Text(L10n.s(R.string.nfc_open_settings)) }
                result != null && result != NfcTags.Result.WRITTEN -> TextButton(onClick = { result = null }) { Text(L10n.s(R.string.nfc_try_again)) }
                else -> TextButton(onClick = onDone) { Text(L10n.s(if (result == NfcTags.Result.WRITTEN) R.string.done else R.string.cancel)) }
            }
        },
    )
}
