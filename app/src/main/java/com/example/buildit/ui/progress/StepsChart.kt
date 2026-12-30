package com.example.buildit.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.DayFact
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.short

/** One bar for each day that has steps. A day left empty is a gap, never 0. */
@Composable
internal fun StepsSection(facts: List<DayFact>) = Section(stringResource(R.string.steps_chart)) {
    val filled = facts.filter { it.steps != null }
    if (filled.size < 3) {
        Text(stringResource(R.string.steps_need_more))
        return@Section
    }
    var tapped by remember(facts.first().date) { mutableStateOf<DayFact?>(null) }
    val bar = MaterialTheme.colorScheme.outline
    val chosen = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val label = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val measurer = rememberTextMeasurer()
    val high = (filled.maxOf { it.steps!! } / 1000 + 1) * 1000
    val spoken = stringResource(R.string.steps_spoken, filled.size, filled.sumOf { it.steps!! } / filled.size)

    Canvas(
        Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = spoken }
            .pointerInput(facts) {
                val left = 44.dp.toPx()
                detectTapGestures { offset ->
                    val index = ((offset.x - left) / ((size.width - left) / facts.size)).toInt()
                    tapped = facts.getOrNull(index)?.takeIf { it.steps != null }
                }
            }
    ) {
        val left = 44.dp.toPx()
        val bottom = size.height - 20.dp.toPx()
        val top = 8.dp.toPx()
        val width = (size.width - left) / facts.size
        listOf(0, high / 2, high).forEach { value ->
            val y = bottom - (bottom - top) * value / high
            drawLine(grid, Offset(left, y), Offset(size.width, y))
            drawText(measurer, value.toString(), Offset(0f, (y - 8.dp.toPx()).coerceAtLeast(0f)), label)
        }
        facts.forEachIndexed { i, fact ->
            val steps = fact.steps ?: return@forEachIndexed
            val height = (bottom - top) * steps / high
            drawRect(if (fact == tapped) chosen else bar, Offset(left + width * i + 1f, bottom - height), Size((width - 2f).coerceAtLeast(1f), height))
        }
        drawText(measurer, facts.first().date.short(), Offset(left, bottom + 2.dp.toPx()), label, maxLines = 1, softWrap = false)
    }
    val day = tapped
    Text(
        if (day != null) stringResource(R.string.steps_on_day, day.date.short(), day.steps!!) else stringResource(R.string.steps_legend),
        style = MaterialTheme.typography.bodySmall
    )
}
