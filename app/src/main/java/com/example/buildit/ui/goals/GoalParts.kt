package com.example.buildit.ui.goals

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.data.db.GoalEntity
import com.example.buildit.domain.GoalLink
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.NumberField

/** [linked] is the line that shows where a weight or steps goal stands now. */
@Composable
internal fun GoalRow(goal: GoalEntity, showWhy: Boolean, linked: String?, onToggle: () -> Unit, onEdit: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            // A linked goal ticks itself.
            Modifier.weight(1f).heightIn(min = 48.dp)
                .toggleable(goal.completed, enabled = GoalLink.of(goal.category) == GoalLink.MANUAL, role = Role.Checkbox) { onToggle() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = goal.completed, onCheckedChange = null)
            Column(Modifier.padding(start = 12.dp)) {
                Text(goal.title)
                linked?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                goal.why?.takeIf { showWhy }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
        TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.edit)) }
    }
}

@Composable
internal fun GoalEditor(goal: GoalEntity, onDismiss: () -> Unit, onSave: (GoalEntity) -> Unit) {
    var title by remember { mutableStateOf(goal.title) }
    var why by remember { mutableStateOf(goal.why.orEmpty()) }
    var link by remember { mutableStateOf(GoalLink.of(goal.category)) }
    var target by remember { mutableStateOf(goal.targetValue?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() }.orEmpty()) }
    val number = target.toFloatOrNull()
    val targetOk = when (link) {
        GoalLink.MANUAL -> true
        GoalLink.WEIGHT -> number != null && number in 20f..400f
        GoalLink.STEPS -> number != null && number in 500f..100_000f
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (goal.title.isEmpty()) R.string.add_goal else R.string.edit_goal)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it.take(120) }, label = { Text(stringResource(R.string.goal_title)) })
                Choices(
                    listOf(
                        GoalLink.MANUAL to stringResource(R.string.goal_type_manual),
                        GoalLink.WEIGHT to stringResource(R.string.goal_type_weight),
                        GoalLink.STEPS to stringResource(R.string.goal_type_steps)
                    ), link, { link = it }
                )
                if (link != GoalLink.MANUAL) {
                    NumberField(
                        stringResource(if (link == GoalLink.WEIGHT) R.string.goal_target_weight else R.string.goal_target_steps),
                        target, { target = it }
                    )
                }
                OutlinedTextField(why, { why = it.take(200) }, label = { Text(stringResource(R.string.goal_why)) })
                if (goal.title.isNotEmpty()) {
                    TextButton(onClick = { onSave(goal.copy(archived = true)) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.archive)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && targetOk, onClick = {
                val value = number.takeIf { link != GoalLink.MANUAL }
                // A new kind or number starts open again.
                val same = link.category == goal.category && value == goal.targetValue
                onSave(
                    goal.copy(
                        title = title.trim(), why = why.trim().ifEmpty { null },
                        category = link.category, targetValue = value, completed = goal.completed && same
                    )
                )
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
