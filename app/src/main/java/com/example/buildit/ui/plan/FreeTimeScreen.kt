package com.example.buildit.ui.plan

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.domain.FreeBlock
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.Choices
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import com.example.buildit.ui.common.TimeField
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

data class FreeTimeData(val blocks: List<FreeBlock>, val interests: List<String>)

class FreeTimeViewModel(container: AppContainer) : LoadViewModel<FreeTimeData>(container) {
    init { start() }

    private val extras get() = container.repository.extras

    override suspend fun load() = FreeTimeData(extras.freeBlocks(), extras.interests())

    fun addBlock(block: FreeBlock) = write { extras.updateFreeBlocks { (it + block).distinct().sortedWith(compareBy({ b -> b.day }, { b -> b.from })) } }
    fun removeBlock(block: FreeBlock) = write { extras.updateFreeBlocks { it - block } }
    fun addInterest(text: String) = write { extras.updateInterests { (it + text).distinct() } }
    fun removeInterest(text: String) = write { extras.updateInterests { it - text } }
}

@Composable
fun FreeTimeScreen(viewModel: FreeTimeViewModel, onBack: () -> Unit) {
    var weekday by rememberSaveable { mutableStateOf(DayOfWeek.MONDAY) }
    var from by rememberSaveable { mutableStateOf("18:00") }
    var to by rememberSaveable { mutableStateOf("21:00") }
    var interest by remember { mutableStateOf("") }

    AppScreen(stringResource(R.string.free_time), onBack = onBack) { padding ->
        Loaded(viewModel) { data ->
            ScrollColumn(padding) {
                Text(stringResource(R.string.free_time_explain))
                Choices(DayOfWeek.entries.map { it to it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }, weekday) { weekday = it }
                val blocks = data.blocks.filter { it.day == weekday.value }
                Section(weekday.getDisplayName(TextStyle.FULL, Locale.getDefault())) {
                    if (blocks.isEmpty()) Text(stringResource(R.string.free_time_none))
                    blocks.forEach { block ->
                        RemovableRow(stringResource(R.string.free_block, block.from, block.to)) { viewModel.removeBlock(block) }
                    }
                    TimeField(stringResource(R.string.from_time), from) { from = it }
                    TimeField(stringResource(R.string.to_time), to) { to = it }
                    Button(
                        onClick = { viewModel.addBlock(FreeBlock(weekday.value, from, to)) },
                        enabled = from < to, modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.add_free_time)) }
                }
                Section(stringResource(R.string.interests)) {
                    Text(stringResource(R.string.interests_explain))
                    data.interests.forEach { item -> RemovableRow(item) { viewModel.removeInterest(item) } }
                    OutlinedTextField(interest, { interest = it.take(60) }, label = { Text(stringResource(R.string.interest)) }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.addInterest(interest.trim()); interest = "" },
                        enabled = interest.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.add_interest)) }
                }
            }
        }
    }
}

@Composable
private fun RemovableRow(text: String, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f))
        TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.remove)) }
    }
}
