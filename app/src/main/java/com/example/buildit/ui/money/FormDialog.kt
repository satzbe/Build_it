package com.example.buildit.ui.money

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.buildit.R

internal data class Field(val label: String, val initial: String = "", val number: Boolean = true)

/** A small form. [valid] decides when Save can be pressed, and [extra] adds buttons under the fields. */
@Composable
internal fun FormDialog(
    title: String,
    fields: List<Field>,
    onDismiss: () -> Unit,
    valid: (List<String>) -> Boolean,
    onSave: (List<String>) -> Unit,
    extra: @Composable (List<String>) -> Unit = {}
) {
    val values = remember { mutableStateListOf<String>().apply { addAll(fields.map { it.initial }) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEachIndexed { i, field ->
                    OutlinedTextField(
                        values[i], { values[i] = it.take(if (field.number) 14 else 60) },
                        label = { Text(field.label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = if (field.number) KeyboardType.Decimal else KeyboardType.Text)
                    )
                }
                extra(values)
            }
        },
        confirmButton = {
            TextButton(enabled = valid(values), onClick = { onSave(values); onDismiss() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
