package com.example.buildit.data

import com.example.buildit.data.db.AppMetadataEntity
import com.example.buildit.data.db.BuildItDatabase
import java.time.LocalDate

/** The user's own changes to a plan: rules, targets, meals and lists. */
class PlanCustomStore(
    private val db: BuildItDatabase,
    private val plans: suspend () -> List<PlanInfo>,
    private val today: () -> LocalDate,
    private val invalidatePlans: () -> Unit,
    private val changed: suspend () -> Unit
) {
    suspend fun customise(planId: String, change: (PlanCustom) -> PlanCustom) {
        val plan = plans().first { it.id == planId }
        val new = change(plan.custom)
        require(MealRules.allowed(plan.original.meals, plan.original.meals + new.meals)) { "Below the calorie floor" }
        db.metadataDao().setMetadata(AppMetadataEntity(PlanCustom.key(planId), new.encode()))
        invalidatePlans()
        changed()
    }

    /** Puts rules, targets, meals and lists back. Good days already earned stay as they were. */
    suspend fun reset(planId: String) {
        val day = today()
        val default = plans().first { it.id == planId }.original.rules.goodDayTicks
        customise(planId) { old ->
            val past = old.goodDayTicks.filter { it.from < day.toString() }
            if (past.isEmpty()) PlanCustom() else PlanCustom(goodDayTicks = past).withTicks(day, default)
        }
    }
}
