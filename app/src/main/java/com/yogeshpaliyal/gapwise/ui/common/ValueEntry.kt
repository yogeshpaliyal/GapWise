package com.yogeshpaliyal.gapwise.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.R
import com.yogeshpaliyal.gapwise.data.EventWithLogs
import com.yogeshpaliyal.gapwise.data.VALUE_READING
import java.text.NumberFormat
import java.util.Locale

/** Reads "1,200", "1 200", "12,5" or "12.5". */
fun parseNumber(text: String): Double? {
    val t = text.trim().replace(" ", "").replace(" ", "")
    if (t.isEmpty()) return null
    val normal = when {
        t.contains('.') && t.contains(',') -> t.replace(",", "") // 1,234.5
        t.count { it == ',' } == 1 && t.substringAfter(',').length != 3 -> t.replace(',', '.') // 12,5
        else -> t.replace(",", "") // 1,200
    }
    return normal.toDoubleOrNull()
}

/** "₹1,200", "5,240 km", "72.5 kg". Single-symbol units (currencies) go in front. */
fun formatValue(v: Double, unit: String?): String {
    val n = NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }.format(v)
    val u = unit?.trim().orEmpty()
    return when {
        u.isEmpty() -> n
        u.length == 1 && !u[0].isLetter() -> "$u$n"
        else -> "$n $u"
    }
}

/** The editable text for a stored number, without grouping. */
fun valueText(v: Double?): String =
    v?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }.orEmpty()

/** Right after a tap on an event that tracks a number: ask for it. */
data class ValueAsk(
    val logId: Long,
    val name: String,
    val mode: String,
    val unit: String?,
    /** The last reading, shown as a hint. */
    val last: Double?,
)

fun EventWithLogs.valueAsk(logId: Long): ValueAsk? {
    val mode = event.valueMode ?: return null
    return ValueAsk(
        logId = logId,
        name = event.name,
        mode = mode,
        unit = event.valueUnit,
        last = logs.filter { it.id != logId && it.value != null }.maxByOrNull { it.startAt }?.value,
    )
}

@Composable
fun ValueField(mode: String, unit: String?, text: String, last: Double?, onText: (String) -> Unit, onDone: () -> Unit = {}, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = text,
        onValueChange = { t -> onText(t.filter { it.isDigit() || it in ".,  " }.take(14)) },
        label = { Text(L10n.s(if (mode == VALUE_READING) R.string.value_reading else R.string.value_amount)) },
        placeholder = last?.let { { Text(L10n.s(R.string.value_last, formatValue(it, unit))) } },
        suffix = unit?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier,
    )
}

@Composable
fun ValueDialog(ask: ValueAsk, onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var text by remember(ask.logId) { mutableStateOf("") }
    val value = parseNumber(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L10n.s(if (ask.mode == VALUE_READING) R.string.value_ask_reading else R.string.value_ask_amount, ask.name)) },
        text = {
            Column {
                ValueField(ask.mode, ask.unit, text, ask.last, { text = it }, onDone = { value?.let(onSave) }, Modifier.fillMaxWidth())
                Text(
                    L10n.s(R.string.value_ask_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { value?.let(onSave) }, enabled = value != null) { Text(L10n.s(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L10n.s(R.string.skip)) } },
    )
}
