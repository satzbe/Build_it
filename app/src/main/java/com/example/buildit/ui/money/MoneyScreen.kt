package com.example.buildit.ui.money

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.example.buildit.R
import com.example.buildit.domain.MoneyRules
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.PeriodHeader
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import java.time.format.DateTimeFormatter

@Composable
fun MoneyScreen(viewModel: MoneyViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    // Leaving the app locks the screen again.
    LifecycleStartEffect(Unit) { onStopOrDispose { unlocked = false } }

    AppScreen(stringResource(R.string.money), onBack = onBack) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                if (data.book.lock && !unlocked && canLock(context)) {
                    LaunchedEffect(Unit) { askToUnlock(context) { unlocked = true } }
                    Text(stringResource(R.string.money_locked))
                    Button(onClick = { askToUnlock(context) { unlocked = true } }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.unlock))
                    }
                } else {
                    PeriodHeader(data.month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), { viewModel.move(-1) }, { viewModel.move(1) })
                    LeftSection(data, viewModel)
                    PaymentsSection(data, viewModel)
                    SpendingSection(data, viewModel)
                    LoansSection(data, viewModel)
                    SavingsSection(data, viewModel)
                    LockRow(data.book.lock, canLock(context)) { on ->
                        unlocked = true
                        viewModel.update { it.copy(lock = on) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeftSection(data: MoneyData, viewModel: MoneyViewModel) {
    var editing by remember { mutableStateOf(false) }
    val left = MoneyRules.leftThisMonth(data.book, data.month, data.unplannedPaise)
    Section(stringResource(R.string.left_this_month)) {
        if (left == null) Text(stringResource(R.string.enter_pay_first))
        else Text(MoneyRules.rupees(left), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.left_explain), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { editing = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            val pay = data.book.payPaise
            Text(if (pay == null) stringResource(R.string.add_pay) else stringResource(R.string.pay_value, MoneyRules.rupees(pay)))
        }
    }
    if (editing) {
        FormDialog(
            stringResource(R.string.monthly_pay), listOf(Field(stringResource(R.string.amount_rupees), plain(data.book.payPaise))),
            { editing = false }, valid = { MoneyRules.parsePaise(it[0]) != null },
            onSave = { values -> viewModel.update { it.copy(payPaise = MoneyRules.parsePaise(values[0])) } }
        )
    }
}

@Composable
private fun SavingsSection(data: MoneyData, viewModel: MoneyViewModel) {
    var editing by remember { mutableStateOf(false) }
    val target = data.book.savingsTargetPaise
    Section(stringResource(R.string.savings_goal)) {
        if (target != null && target > 0) {
            Text(stringResource(R.string.saved_of, MoneyRules.rupees(data.book.savedPaise), MoneyRules.rupees(target)))
            LinearProgressIndicator(
                progress = { (data.book.savedPaise.toDouble() / target).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        TextButton(onClick = { editing = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (target == null) R.string.set_savings_goal else R.string.change))
        }
    }
    if (editing) {
        FormDialog(
            stringResource(R.string.savings_goal),
            listOf(Field(stringResource(R.string.savings_target), plain(target)), Field(stringResource(R.string.saved_so_far), plain(data.book.savedPaise))),
            { editing = false }, valid = { MoneyRules.parsePaise(it[0]) != null && MoneyRules.parsePaise(it[1]) != null },
            onSave = { values ->
                viewModel.update { it.copy(savingsTargetPaise = MoneyRules.parsePaise(values[0]), savedPaise = MoneyRules.parsePaise(values[1]) ?: 0) }
            }
        )
    }
}

@Composable
private fun LockRow(on: Boolean, available: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(on, enabled = available, role = Role.Switch) { onChange(it) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(if (available) R.string.money_lock else R.string.money_lock_unavailable), Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = on, onCheckedChange = null, enabled = available)
    }
}

/** An amount as it is typed: no symbol and no grouping. */
internal fun plain(paise: Long?): String = when {
    paise == null -> ""
    paise % 100 == 0L -> (paise / 100).toString()
    else -> "${paise / 100}.${(paise % 100).toString().padStart(2, '0')}"
}
