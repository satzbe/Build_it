package com.example.buildit.ui.money

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.Loan
import com.example.buildit.domain.MoneyRules
import com.example.buildit.domain.Payoff
import com.example.buildit.ui.common.Section
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monthFormat = DateTimeFormatter.ofPattern("MMM yyyy")

@Composable
internal fun LoansSection(data: MoneyData, viewModel: MoneyViewModel) {
    var editing by remember { mutableStateOf<Loan?>(null) }
    var adding by remember { mutableStateOf(false) }
    val now = YearMonth.from(viewModel.today())

    Section(stringResource(R.string.loans)) {
        if (data.book.loans.isEmpty()) Text(stringResource(R.string.no_loans))
        data.book.loans.forEach { loan ->
            Text(loan.name, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.loan_line, MoneyRules.rupees(loan.balancePaise), loan.annualRatePercent.toString(), MoneyRules.rupees(loan.monthlyPaise)))
            loan.renewal?.let { Text(stringResource(R.string.loan_renewal_on, it)) }
            when (val payoff = MoneyRules.payoff(loan, now)) {
                Payoff.Never -> Text(stringResource(R.string.loan_never), color = MaterialTheme.colorScheme.primary)
                is Payoff.Closes -> if (loan.balancePaise > 0) {
                    Text(stringResource(R.string.loan_closes, payoff.month.format(monthFormat)))
                    BalanceLine(loan.balancePaise, payoff.balances)
                }
            }
            Row { TextButton(onClick = { editing = loan }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.edit)) } }
        }
        TextButton(onClick = { adding = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.add_loan)) }
    }

    fun loan(values: List<String>, id: String): Loan? {
        val name = values[0].trim().ifEmpty { return null }
        val balance = MoneyRules.parsePaise(values[1]) ?: return null
        val rate = values[2].toDoubleOrNull()?.takeIf { it in 0.0..100.0 } ?: return null
        val monthly = MoneyRules.parsePaise(values[3]) ?: return null
        val renewal = values[4].trim()
        if (renewal.isNotEmpty() && runCatching { LocalDate.parse(renewal) }.isFailure) return null
        return Loan(id, name, balance, rate, monthly, renewal.ifEmpty { null })
    }
    if (adding || editing != null) {
        val old = editing
        val close = { adding = false; editing = null }
        FormDialog(
            stringResource(if (old == null) R.string.add_loan else R.string.change),
            listOf(
                Field(stringResource(R.string.name), old?.name.orEmpty(), number = false),
                Field(stringResource(R.string.loan_balance), plain(old?.balancePaise)),
                Field(stringResource(R.string.loan_rate), old?.annualRatePercent?.toString().orEmpty()),
                Field(stringResource(R.string.loan_monthly), plain(old?.monthlyPaise)),
                Field(stringResource(R.string.loan_renewal), old?.renewal.orEmpty(), number = false)
            ),
            close, valid = { loan(it, "") != null },
            onSave = { values ->
                loan(values, old?.id ?: viewModel.newId())?.let { new ->
                    viewModel.update { book -> book.copy(loans = book.loans.filter { it.id != new.id } + new) }
                }
            },
            extra = {
                if (old != null) {
                    TextButton(
                        onClick = { viewModel.update { book -> book.copy(loans = book.loans.filter { it.id != old.id }) }; close() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.remove)) }
                }
            }
        )
    }
}

/** Balance from today's amount down to zero. The words above say the same for TalkBack. */
@Composable
private fun BalanceLine(start: Long, balances: List<Long>) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val points = listOf(start) + balances
    val top = points.max().toFloat()
    Canvas(Modifier.fillMaxWidth().height(80.dp).clearAndSetSemantics {}) {
        fun at(i: Int) = Offset(size.width * i / (points.size - 1).coerceAtLeast(1), size.height * (1 - points[i] / top))
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height))
        (1 until points.size).forEach { drawLine(line, at(it - 1), at(it), 3.dp.toPx()) }
    }
}
