package com.example.buildit.ui.money

import com.example.buildit.AppContainer
import com.example.buildit.domain.MoneyBook
import com.example.buildit.ui.common.LoadViewModel
import java.time.YearMonth

data class MoneyData(val month: YearMonth, val book: MoneyBook, val unplannedPaise: Long)

class MoneyViewModel(container: AppContainer) : LoadViewModel<MoneyData>(container) {
    private var month = YearMonth.from(container.repository.today())

    init { start() }

    override suspend fun load(): MoneyData {
        // Spending entered on Today, so it is counted once and typed once.
        val unplanned = container.repository.facts(month.atDay(1), month.atEndOfMonth()).sumOf { it.spendingPaise }
        return MoneyData(month, container.repository.extras.money(), unplanned)
    }

    fun move(months: Long) {
        month = month.plusMonths(months)
        reload()
    }

    fun update(change: (MoneyBook) -> MoneyBook) = write { container.repository.extras.updateMoney(change) }

    fun newId(): String = container.repository.newTaskId()
    fun today() = container.repository.today()
}
