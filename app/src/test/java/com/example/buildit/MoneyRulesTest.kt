package com.example.buildit

import com.example.buildit.domain.FixedPayment
import com.example.buildit.domain.Loan
import com.example.buildit.domain.MoneyBook
import com.example.buildit.domain.MoneyRules
import com.example.buildit.domain.Payoff
import com.example.buildit.domain.Spend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MoneyRulesTest {
    private val jan = YearMonth.of(2027, 1)
    private val feb = YearMonth.of(2027, 2)
    private val rent = FixedPayment("r", "Rent", 1_000_00, 31, "2027-01")

    @Test
    fun dueDay31FallsOnTheLastDayOfAShortMonth() {
        assertEquals(LocalDate.of(2027, 2, 28), MoneyRules.dueDate(feb, 31))
        assertEquals(LocalDate.of(2028, 2, 29), MoneyRules.dueDate(YearMonth.of(2028, 2), 31))
        assertEquals(LocalDate.of(2027, 1, 31), MoneyRules.dueDate(jan, 31))
    }

    @Test
    fun leftThisMonthCountsEverythingOnce() {
        val book = MoneyBook(
            payPaise = 10_000_00, payments = listOf(rent),
            spends = listOf(Spend("1", "2027-01-05", "food", 500_00), Spend("2", "2027-02-01", "food", 900_00)),
            loans = listOf(Loan("l", "Car", 50_000_00, 9.0, 2_000_00))
        )
        assertEquals(10_000_00L - 1_000_00 - 2_000_00 - 500_00 - 100_00, MoneyRules.leftThisMonth(book, jan, 100_00))
        assertNull(MoneyRules.leftThisMonth(book.copy(payPaise = null), jan, 0))
        assertEquals(-1_000_00L - 2_000_00 - 500_00, MoneyRules.leftThisMonth(book.copy(payPaise = 0), jan, 0))
    }

    @Test
    fun aChangeFromThisMonthKeepsEarlierMonthsAndThePaidTick() {
        val book = MoneyBook(payments = listOf(rent), paid = setOf(MoneyRules.key(feb, "r")))
        val changed = MoneyRules.changeFrom(book, feb, rent, rent.copy(id = "other", paise = 1_200_00, from = "2027-02"))
        assertEquals(1_000_00L, MoneyRules.due(changed, jan).single().paise)
        assertEquals(1_200_00L, MoneyRules.due(changed, feb).single().paise)
        assertTrue(MoneyRules.due(changed, feb).single().paid)

        val again = MoneyRules.changeFrom(changed, feb, MoneyRules.due(changed, feb).single().payment, rent.copy(paise = 1_300_00))
        assertEquals(1_300_00L, MoneyRules.due(again, feb).single().paise)
        assertTrue(MoneyRules.due(again, feb).single().paid)

        val stopped = MoneyRules.stopFrom(again, jan, MoneyRules.due(again, jan).single().payment)
        assertTrue(MoneyRules.due(stopped, jan).isEmpty())
        assertTrue(MoneyRules.due(stopped, feb).isEmpty())
    }

    @Test
    fun aLoanThatCannotBePaidOffSaysSo() {
        // 12% a year on 1,00,000 is 1,000 a month of interest.
        assertEquals(Payoff.Never, MoneyRules.payoff(Loan("l", "x", 100_000_00, 12.0, 1_000_00), jan))
        val closes = MoneyRules.payoff(Loan("l", "x", 3_000_00, 0.0, 1_000_00), jan) as Payoff.Closes
        assertEquals(YearMonth.of(2027, 3), closes.month)
        assertEquals(0L, closes.balances.last())
    }

    @Test
    fun rupeesUseIndianGroupingAndTypingGivesWholePaise() {
        assertEquals("₹1,00,000", MoneyRules.rupees(1_00_000_00))
        assertEquals("₹12,34,567.05", MoneyRules.rupees(12_34_567_05))
        assertEquals("-₹999", MoneyRules.rupees(-999_00))
        assertEquals(1005L, MoneyRules.parsePaise("10.05"))
        assertEquals(1_00_000_00L, MoneyRules.parsePaise("1,00,000"))
        assertNull(MoneyRules.parsePaise("-1"))
        assertNull(MoneyRules.parsePaise(""))
    }
}
