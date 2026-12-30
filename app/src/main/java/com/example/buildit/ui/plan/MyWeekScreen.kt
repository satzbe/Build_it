package com.example.buildit.ui.plan

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.DayData
import com.example.buildit.domain.EditScope
import com.example.buildit.domain.FreeBlock
import com.example.buildit.domain.TaskEdit
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** The coming week, shown by weekday: what is changed here repeats every week from then on. */
data class MyWeekData(val days: List<DayData>, val blocks: List<FreeBlock>)

class MyWeekViewModel(container: AppContainer) : LoadViewModel<MyWeekData>(container) {
    override suspend fun load(): MyWeekData {
        val repository = container.repository
        val from = maxOf(repository.today(), repository.firstDay())
        val week = repository.days(from, from.plusDays(6))
        val days = DayOfWeek.entries.map { weekday -> week.first { it.date == from.with(TemporalAdjusters.nextOrSame(weekday)) } }
        return MyWeekData(days, repository.extras.freeBlocks())
    }

    init { start() }

    fun save(edit: TaskEdit) = write { container.repository.saveEdit(edit) }
    fun newTaskId() = container.repository.newTaskId()
}

@Composable
fun MyWeekScreen(viewModel: MyWeekViewModel, onBack: () -> Unit) {
    var weekday by remember { mutableStateOf(DayOfWeek.MONDAY) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    AppScreen(stringResource(R.string.my_week), onBack = onBack) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                Text(stringResource(R.string.my_week_explain))
                Choices(DayOfWeek.entries.map { it to it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }, weekday) { weekday = it }
                val day = data.days.first { it.date.dayOfWeek == weekday }
                DayCard(day, canEdit = day.hasPlan && !day.isBusy, onTask = { editing = Editing(day, it, data.blocks) })
            }
        }
    }
    editing?.let { current ->
        TaskEditor(
            current.day, current.task, viewModel::newTaskId, onDismiss = { editing = null },
            onSave = { viewModel.save(it); editing = null }, firstScope = EditScope.WEEKDAY, blocks = current.blocks
        )
    }
}
