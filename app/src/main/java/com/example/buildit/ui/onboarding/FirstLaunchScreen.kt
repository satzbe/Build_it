package com.example.buildit.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.data.UserSettings
import com.example.buildit.domain.ActivityLevel
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.DateField
import com.example.buildit.ui.common.NumberField
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.settings.ActivityChoices
import com.example.buildit.ui.settings.SexChoices
import com.example.buildit.ui.settings.SuggestionText
import com.example.buildit.ui.settings.age
import com.example.buildit.ui.settings.height
import com.example.buildit.ui.settings.weight
import java.time.LocalDate

/** Three short pages: how it works, then two questions. Skip keeps what was typed so far. */
@Composable
fun FirstLaunchScreen(
    modifier: Modifier = Modifier,
    setupFile: @Composable () -> Unit = {},
    onFinish: ((UserSettings) -> UserSettings) -> Unit
) {
    var page by rememberSaveable { mutableStateOf(0) }
    var startWeight by rememberSaveable { mutableStateOf("") }
    var goalWeight by rememberSaveable { mutableStateOf("") }
    var goalDate by rememberSaveable { mutableStateOf<String?>(null) }
    var kcalLevel by rememberSaveable { mutableStateOf(2300) }
    var male by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var years by rememberSaveable { mutableStateOf("") }
    var tall by rememberSaveable { mutableStateOf("") }
    var activity by rememberSaveable { mutableStateOf<String?>(null) }
    val finish = {
        onFinish {
            it.copy(
                startWeightKg = weight(startWeight), goalWeightKg = weight(goalWeight), goalDate = goalDate,
                kcalLevel = kcalLevel, male = male, age = age(years), heightCm = height(tall), activity = activity,
                onboardingDone = true
            )
        }
    }

    AppScreen(stringResource(R.string.app_name), modifier) { padding ->
        ScrollColumn(padding) {
            if (page == 0) {
                Text(stringResource(R.string.how_title), style = MaterialTheme.typography.headlineMedium)
                listOf(R.string.how_tick, R.string.how_good_day, R.string.how_run, R.string.how_kolam, R.string.how_differently).forEach {
                    Text(stringResource(it))
                }
                setupFile()
            } else if (page == 1) {
                Text(stringResource(R.string.first_launch_title_1), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.first_launch_body_1))
                NumberField(stringResource(R.string.start_weight), startWeight, { startWeight = it })
                NumberField(stringResource(R.string.goal_weight), goalWeight, { goalWeight = it })
                Text(stringResource(R.string.sex_label), style = MaterialTheme.typography.titleSmall)
                SexChoices(male) { male = it }
                NumberField(stringResource(R.string.age_label), years, { years = it })
                NumberField(stringResource(R.string.height_label), tall, { tall = it })
                ActivityChoices(ActivityLevel.of(activity)) { activity = it.key }
            } else {
                Text(stringResource(R.string.first_launch_title_2), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.first_launch_body_2))
                DateField(stringResource(R.string.goal_date), goalDate?.let(LocalDate::parse)) { goalDate = it.toString() }
                SuggestionText(male, age(years), height(tall), weight(startWeight), weight(goalWeight), ActivityLevel.of(activity))
                Text(stringResource(R.string.calorie_level), style = MaterialTheme.typography.titleSmall)
                Choices(listOf(2300, 2150, 2000).map { it to it.toString() }, kcalLevel) { kcalLevel = it }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = finish, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.skip)) }
                Button(onClick = { if (page < 2) page++ else finish() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (page < 2) R.string.continue_label else R.string.save))
                }
            }
        }
    }
}
