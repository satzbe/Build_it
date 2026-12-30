package com.example.buildit.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToLong

// All amounts are whole paise in a Long. Months are "yyyy-MM".

/** A payment that repeats each month from [from] up to and including [to]. */
@Serializable
data class FixedPayment(val id: String, val name: String, val paise: Long, val dueDay: Int, val from: String, val to: String? = null)

@Serializable
data class Spend(val id: String, val date: String, val category: String, val paise: Long)

@Serializable
data class Loan(
    val id: String,
    val name: String,
    val balancePaise: Long,
    val annualRatePercent: Double,
    val monthlyPaise: Long,
    val renewal: String? = null
)

@Serializable
data class MoneyBook(
    val payPaise: Long? = null,
    val payments: List<FixedPayment> = emptyList(),
    /** Amount for one month only, keyed "yyyy-MM:paymentId". */
    val monthAmounts: Map<String, Long> = emptyMap(),
    /** Ticked as paid, keyed the same way. */
    val paid: Set<String> = emptySet(),
    val spends: List<Spend> = emptyList(),
    /** Monthly limit for a spending category. */
    val limits: Map<String, Long> = emptyMap(),
    val loans: List<Loan> = emptyList(),
    val savingsTargetPaise: Long? = null,
    val savedPaise: Long = 0,
    val lock: Boolean = false
)

data class DuePayment(val payment: FixedPayment, val paise: Long, val due: LocalDate, val paid: Boolean)

sealed interface Payoff {
    /** The monthly payment does not cover the interest. */
    data object Never : Payoff
    /** An estimate. [balances] is what is left after each month. */
    data class Closes(val month: YearMonth, val balances: List<Long>) : Payoff
}

object MoneyRules {
    private const val MAX_MONTHS = 600

    fun key(month: YearMonth, paymentId: String) = "$month:$paymentId"

    /** Due day 31 falls on the last day of a shorter month. */
    fun dueDate(month: YearMonth, day: Int): LocalDate = month.atDay(day.coerceIn(1, month.lengthOfMonth()))

    fun due(book: MoneyBook, month: YearMonth): List<DuePayment> = book.payments
        .filter { YearMonth.parse(it.from) <= month && (it.to == null || month <= YearMonth.parse(it.to)) }
        .map {
            val key = key(month, it.id)
            DuePayment(it, book.monthAmounts[key] ?: it.paise, dueDate(month, it.dueDay), key in book.paid)
        }
        .sortedBy { it.due }

    /** Earlier months keep the old amount. The id stays, so this month's paid tick stays with it. */
    fun changeFrom(book: MoneyBook, month: YearMonth, old: FixedPayment, new: FixedPayment): MoneyBook {
        val rest = book.payments.filter { it != old }
        val cleared = book.monthAmounts.filterKeys { it != key(month, old.id) }
        val changed = new.copy(id = old.id, to = old.to)
        val parts = if (YearMonth.parse(old.from) >= month) listOf(changed.copy(from = old.from))
        else listOf(old.copy(to = month.minusMonths(1).toString()), changed.copy(from = month.toString()))
        return book.copy(payments = rest + parts, monthAmounts = cleared)
    }

    fun stopFrom(book: MoneyBook, month: YearMonth, old: FixedPayment): MoneyBook = book.copy(
        payments = book.payments
            .filterNot { it.id == old.id && YearMonth.parse(it.from) >= month }
            .map { if (it == old) it.copy(to = month.minusMonths(1).toString()) else it }
    )

    fun spendsIn(book: MoneyBook, month: YearMonth): List<Spend> = book.spends.filter { it.date.startsWith(month.toString()) }

    fun spentByCategory(book: MoneyBook, month: YearMonth): Map<String, Long> =
        spendsIn(book, month).groupBy { it.category }.mapValues { entry -> entry.value.sumOf { it.paise } }

    /**
     * Pay, less fixed payments, loan payments and everything spent. [unplannedPaise] is the month's
     * spending entered on Today, so it is counted once. Null until pay is entered.
     */
    fun leftThisMonth(book: MoneyBook, month: YearMonth, unplannedPaise: Long): Long? {
        val pay = book.payPaise ?: return null
        val loans = book.loans.filter { it.balancePaise > 0 }.sumOf { it.monthlyPaise }
        return pay - due(book, month).sumOf { it.paise } - loans - spendsIn(book, month).sumOf { it.paise } - unplannedPaise
    }

    /** Interest is added monthly, then the payment is taken off. */
    fun payoff(loan: Loan, from: YearMonth): Payoff {
        var balance = loan.balancePaise
        val balances = mutableListOf<Long>()
        var month = from
        while (balance > 0) {
            val interest = (balance * loan.annualRatePercent / 1200.0).roundToLong()
            if (loan.monthlyPaise <= interest || balances.size >= MAX_MONTHS) return Payoff.Never
            balance = (balance + interest - loan.monthlyPaise).coerceAtLeast(0)
            balances += balance
            month = month.plusMonths(1)
        }
        return Payoff.Closes(month.minusMonths(1), balances)
    }

    /** Indian grouping: ₹1,00,000. Paise show only when there are any. */
    fun rupees(paise: Long): String {
        val whole = abs(paise) / 100
        val part = abs(paise) % 100
        val digits = whole.toString()
        val grouped = if (digits.length <= 3) digits else {
            val head = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
            "$head,${digits.takeLast(3)}"
        }
        val decimals = if (part == 0L) "" else "." + part.toString().padStart(2, '0')
        return (if (paise < 0) "-" else "") + "₹" + grouped + decimals
    }

    /** Rupees typed by the user, to whole paise, without going through a floating-point number. */
    fun parsePaise(text: String): Long? =
        text.replace(",", "").trim().toBigDecimalOrNull()?.takeIf { it.signum() >= 0 }?.movePointRight(2)?.toLong()
}
