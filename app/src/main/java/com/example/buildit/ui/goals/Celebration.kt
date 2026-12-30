package com.example.buildit.ui.goals

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.today.KolamLoop
import com.example.buildit.ui.today.rememberKolamProgress
import com.example.buildit.ui.today.systemAnimationsEnabled

sealed interface Celebration {
    data class Goal(val id: String, val title: String) : Celebration
    data class Reward(val goodDays: Int, val title: String) : Celebration
}

/** A card, not a dialog: it never stands in the way of a tap. */
@Composable
fun CelebrationCard(celebration: Celebration, onDismiss: () -> Unit) = key(celebration) {
    val (heading, title) = when (celebration) {
        is Celebration.Goal -> stringResource(R.string.goal_reached_heading) to celebration.title
        is Celebration.Reward -> stringResource(R.string.reward_reached_heading, celebration.goodDays) to celebration.title
    }
    Section(heading) {
        KolamLoop(progress = rememberKolamProgress(animate = systemAnimationsEnabled()), size = 56.dp, contentDescription = heading)
        Text(title, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.celebration_close)) }
    }
}
