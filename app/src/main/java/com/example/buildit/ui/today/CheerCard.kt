package com.example.buildit.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.Cheer
import com.example.buildit.domain.Cheers
import java.time.LocalDate

/** Encouragement earned, then one line of wisdom for the day. Calm, and nothing to tap. */
@Composable
internal fun CheerCard(date: LocalDate, cheers: List<Cheer>) {
    val quotes = stringArrayResource(R.array.daily_quotes)
    Card(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            cheers.forEach { Text(cheerText(it, date), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
            Text(quotes[Cheers.quoteIndex(date, quotes.size)], style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun cheerText(cheer: Cheer, date: LocalDate): String {
    @Composable
    fun pick(id: Int): String = stringArrayResource(id).let { it[Cheers.quoteIndex(date, it.size)] }
    return when (cheer) {
        Cheer.GoodDay -> pick(R.array.cheer_good_day)
        is Cheer.FewMoreTicks -> stringResource(R.string.cheer_few_ticks, cheer.left)
        Cheer.WeekDone -> pick(R.array.cheer_week_done)
        is Cheer.WeekPush -> stringResource(R.string.cheer_week_push, cheer.left)
        Cheer.QuarterDone -> stringResource(R.string.cheer_quarter_done)
        Cheer.OwnWeekGoalsDone -> stringResource(R.string.cheer_own_week)
        Cheer.OwnMonthGoalsDone -> stringResource(R.string.cheer_own_month)
        is Cheer.WeightMoved -> stringResource(R.string.cheer_weight_moved, cheer.from, cheer.now, cheer.left)
        is Cheer.WeightReached -> stringResource(
            if (cheer.early) R.string.cheer_weight_early else R.string.cheer_weight_reached, cheer.from, cheer.now
        )
    }
}
