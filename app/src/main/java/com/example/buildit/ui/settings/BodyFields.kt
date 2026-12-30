package com.example.buildit.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.buildit.R
import com.example.buildit.domain.ActivityLevel
import com.example.buildit.domain.BodyGuide
import com.example.buildit.domain.CalorieAdvice
import com.example.buildit.domain.WaterGoal
import com.example.buildit.ui.common.Choices

/** Empty or impossible values are stored as "not set". */
internal fun age(text: String): Int? = text.toFloatOrNull()?.toInt()?.takeIf { it in 10..100 }
internal fun height(text: String): Int? = text.toFloatOrNull()?.toInt()?.takeIf { it in 100..250 }

@Composable
internal fun ActivityChoices(selected: ActivityLevel?, onSelect: (ActivityLevel) -> Unit) {
    Text(stringResource(R.string.activity_label), style = MaterialTheme.typography.titleSmall)
    Choices(
        listOf(
            ActivityLevel.LOW to stringResource(R.string.activity_low),
            ActivityLevel.LIGHT to stringResource(R.string.activity_light),
            ActivityLevel.MODERATE to stringResource(R.string.activity_moderate),
            ActivityLevel.HIGH to stringResource(R.string.activity_high)
        ), selected, onSelect
    )
}

/** Calories, water and sleep in plain words. It only suggests; the user still picks. */
@Composable
internal fun SuggestionText(male: Boolean?, age: Int?, heightCm: Int?, weightKg: Float?, goalKg: Float?, activity: ActivityLevel?) {
    Text(stringResource(R.string.suggestion_title), style = MaterialTheme.typography.titleSmall)
    if (age != null && age < BodyGuide.ADULT_AGE) {
        Text(stringResource(R.string.suggestion_adults_only))
        return
    }
    val advice = BodyGuide.calories(male, age, heightCm, weightKg, goalKg, activity)
    if (advice == null) {
        Text(stringResource(R.string.suggestion_missing))
    } else {
        Text(stringResource(R.string.suggestion_calories, advice.level, advice.maintenance))
        when (advice.fit) {
            CalorieAdvice.Fit.PLAN_IS_MORE -> Text(stringResource(R.string.suggestion_plan_more))
            CalorieAdvice.Fit.PLAN_IS_LESS -> Text(stringResource(R.string.suggestion_plan_less))
            CalorieAdvice.Fit.CLOSE -> Unit
        }
    }
    Text(stringResource(R.string.suggestion_water, WaterGoal.ml(WaterGoal.suggestedGlasses(male, weightKg, activity))))
    Text(stringResource(R.string.suggestion_sleep, BodyGuide.MIN_SLEEP_HOURS))
    Text(stringResource(R.string.suggestion_note), style = MaterialTheme.typography.bodySmall)
}
