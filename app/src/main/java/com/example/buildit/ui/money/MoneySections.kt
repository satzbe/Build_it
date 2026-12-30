package com.example.buildit.ui.money

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.FixedPayment
import com.example.buildit.domain.MoneyRules
import com.example.buildit.domain.Spend
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.NumberField
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.short
import java.time.LocalDate

/** The key is what is saved, so changing the wording never loses history. */
private val categories = listOf(
    "food" to R.string.cat_food, "travel" to R.string.cat_travel, "home" to R.string.cat_home,
    "health" to R.string.cat_health, "other" to R.string.cat_other
)

@Composable
internal fun PaymentsSection(data: MoneyData, viewModel: MoneyViewModel) {
    var editing by remember { mutableStateOf<FixedPayment?>(null) }
    var adding by remember { mutableStateOf(false) }
    val due = MoneyRules.due(data.book, data.month)

    Section(stringResource(R.string.fixed_payments)) {
        if (due.isEmpty()) Text(stringResource(R.string.no_payments))
        due.forEach { item ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val key = MoneyRules.key(data.month, item.payment.id)
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp).toggleable(item.paid, role = Role.Checkbox) { paid ->
                        viewModel.update { it.copy(paid = if (paid) it.paid + key else it.paid - key) }
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = item.paid, onCheckedChange = null)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(item.payment.name)
                        Text(stringResource(R.string.amount_due_on, MoneyRules.rupees(item.paise), item.due.short()), style = MaterialTheme.typography.bodySmall)
                    }
                }
                TextButton(onClick = { editing = item.payment }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.edit)) }
            }
        }
        TextButton(onClick = { adding = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.add_payment)) }
    }

    fun payment(values: List<String>): FixedPayment? {
        val paise = MoneyRules.parsePaise(values[1]) ?: return null
        val day = values[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        val name = values[0].trim().ifEmpty { return null }
        return FixedPayment(viewModel.newId(), name, paise, day, data.month.toString())
    }
    val fields = @Composable { old: FixedPayment?, paise: Long? ->
        listOf(
            Field(stringResource(R.string.name), old?.name.orEmpty(), number = false),
            Field(stringResource(R.string.amount_rupees), plain(paise)),
            Field(stringResource(R.string.due_day), old?.dueDay?.toString().orEmpty())
        )
    }

    if (adding) {
        FormDialog(
            stringResource(R.string.add_payment), fields(null, null), { adding = false },
            valid = { payment(it) != null },
            onSave = { values -> payment(values)?.let { new -> viewModel.update { it.copy(payments = it.payments + new) } } }
        )
    }
    editing?.let { old ->
        val amount = due.firstOrNull { it.payment.id == old.id }?.paise ?: old.paise
        FormDialog(
            stringResource(R.string.change_payment), fields(old, amount), { editing = null },
            valid = { payment(it) != null },
            // Save means from this month on. Earlier months keep what they were.
            onSave = { values -> payment(values)?.let { new -> viewModel.update { MoneyRules.changeFrom(it, data.month, old, new) } } },
            extra = { values ->
                Text(stringResource(R.string.save_means_from_now), style = MaterialTheme.typography.bodySmall)
                TextButton(
                    enabled = MoneyRules.parsePaise(values[1]) != null,
                    onClick = {
                        val paise = MoneyRules.parsePaise(values[1]) ?: return@TextButton
                        viewModel.update { it.copy(monthAmounts = it.monthAmounts + (MoneyRules.key(data.month, old.id) to paise)) }
                        editing = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.amount_this_month_only)) }
                TextButton(
                    onClick = { viewModel.update { MoneyRules.stopFrom(it, data.month, old) }; editing = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.stop_payment)) }
            }
        )
    }
}

@Composable
internal fun SpendingSection(data: MoneyData, viewModel: MoneyViewModel) {
    var category by rememberSaveable { mutableStateOf(categories.first().first) }
    var amount by rememberSaveable { mutableStateOf("") }
    var limiting by remember { mutableStateOf(false) }
    val spent = MoneyRules.spentByCategory(data.book, data.month)
    val names = categories.associate { it.first to stringResource(it.second) }

    Section(stringResource(R.string.spending)) {
        Choices(categories.map { it.first to names.getValue(it.first) }, category) { category = it }
        NumberField(stringResource(R.string.amount_rupees), amount, { amount = it })
        val paise = MoneyRules.parsePaise(amount)?.takeIf { it > 0 }
        Button(
            enabled = paise != null,
            onClick = {
                val today = viewModel.today()
                // Added to the month on screen, on today's date if that month is this one.
                val date: LocalDate = if (today.startsIn(data.month)) today else data.month.atEndOfMonth()
                viewModel.update { it.copy(spends = it.spends + Spend(viewModel.newId(), date.toString(), category, paise ?: 0)) }
                amount = ""
            },
            modifier = Modifier.heightIn(min = 48.dp)
        ) { Text(stringResource(R.string.add_spending)) }

        categories.forEach { (key, _) ->
            val total = spent[key] ?: 0
            val limit = data.book.limits[key]
            if (total > 0 || limit != null) {
                Text(
                    if (limit == null) stringResource(R.string.field_value, names.getValue(key), MoneyRules.rupees(total))
                    else stringResource(R.string.spent_of_limit, names.getValue(key), MoneyRules.rupees(total), MoneyRules.rupees(limit))
                )
            }
        }
        if (data.unplannedPaise > 0) Text(stringResource(R.string.from_today_screen, MoneyRules.rupees(data.unplannedPaise)))
        TextButton(onClick = { limiting = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.set_limit, names.getValue(category)))
        }
        MoneyRules.spendsIn(data.book, data.month).sortedByDescending { it.date }.forEach { spend ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.spend_line, LocalDate.parse(spend.date).short(), names[spend.category] ?: spend.category, MoneyRules.rupees(spend.paise)),
                    Modifier.weight(1f)
                )
                TextButton(
                    onClick = { viewModel.update { it.copy(spends = it.spends.filter { s -> s.id != spend.id }) } },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.remove)) }
            }
        }
    }
    if (limiting) {
        FormDialog(
            stringResource(R.string.set_limit, names.getValue(category)),
            listOf(Field(stringResource(R.string.limit_hint), plain(data.book.limits[category]))),
            { limiting = false }, valid = { it[0].isBlank() || MoneyRules.parsePaise(it[0]) != null },
            onSave = { values ->
                val limit = MoneyRules.parsePaise(values[0])
                viewModel.update { it.copy(limits = if (limit == null) it.limits - category else it.limits + (category to limit)) }
            }
        )
    }
}

private fun LocalDate.startsIn(month: java.time.YearMonth) = year == month.year && monthValue == month.monthValue
