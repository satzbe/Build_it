package com.example.buildit.ui.today

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.data.health.HealthSync
import com.example.buildit.data.mealForLevel
import com.example.buildit.domain.DayPart
import com.example.buildit.domain.PlannedTask
import com.example.buildit.domain.ReviewType
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.NumberDialog
import com.example.buildit.ui.common.pretty
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal const val TAG_TICK_CIRCLE = "tick_circle"
internal const val TAG_DONE_BUTTON = "now_done_button"
internal const val TAG_UNDO = "undo_button"
internal const val TAG_BUSY_DAY = "busy_day_switch"
internal const val TAG_TICK_DUE = "tick_due_button"
internal const val TAG_PREV_DAY = "prev_day_button"
internal const val TAG_NEXT_DAY = "next_day_button"
internal const val TAG_GOOD_DAY = "good_day_banner"
internal const val TAG_TASK_LIST = "task_list"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRenewClick: () -> Unit = {},
    onReviewClick: (String) -> Unit = {},
    onBackupClick: () -> Unit = {},
    notificationPrompt: (@Composable () -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.undo)
    val tickRecorded = stringResource(R.string.tick_recorded)

    val selectedDate = (state as? TodayUiState.Content)?.date ?: (state as? TodayUiState.Empty)?.date
    var lastDate by remember { mutableStateOf<LocalDate?>(null) }
    LaunchedEffect(selectedDate) {
        if (selectedDate == null) return@LaunchedEffect
        if (lastDate != null && lastDate != selectedDate) {
            snackbarHostState.currentSnackbarData?.dismiss()
        }
        lastDate = selectedDate
    }

    val undoEventId = (state as? TodayUiState.Content)?.undoEventId ?: 0L
    LaunchedEffect(undoEventId) {
        if (undoEventId == 0L) return@LaunchedEffect
        val timeout = launch {
            delay(5_000L)
            snackbarHostState.currentSnackbarData?.dismiss()
        }
        try {
            val result = snackbarHostState.showSnackbar(
                message = tickRecorded,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Indefinite
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                viewModel.undoLastTick()
            }
        } finally {
            timeout.cancel()
        }
    }

    val onCard: (TodayCard) -> Unit = { card ->
        when (card) {
            is TodayCard.RenewPlan -> onRenewClick()
            is TodayCard.ReviewDue -> onReviewClick(card.period.id)
            TodayCard.BackupDue -> onBackupClick()
        }
    }

    AppScreen(
        title = stringResource(R.string.app_name),
        modifier = modifier,
        actions = {
            IconButton(onClick = onSettingsClick) {
                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
            }
        },
        snackbar = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        val current = state
        when (current) {
            TodayUiState.Loading -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.loading))
                }
            }
            TodayUiState.Error -> {
                Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.error_message))
                }
            }
            is TodayUiState.Empty -> TodayEmptyState(current, innerPadding, viewModel, onCard, notificationPrompt)
            is TodayUiState.Content -> Column(Modifier.padding(innerPadding)) {
                notificationPrompt?.invoke()
                // Above the list, so it is seen wherever the sixth tick was made.
                if (current.justBecameGoodDay && current.isGoodDay) GoodDayBanner()
                val refreshing by viewModel.refreshing.collectAsState()
                PullToRefreshBox(isRefreshing = refreshing, onRefresh = viewModel::refreshHealth) {
                    TodayContent(state = current, viewModel = viewModel, onCard = onCard)
                }
            }
        }
    }
}

@Composable
private fun TodayEmptyState(
    state: TodayUiState.Empty,
    padding: androidx.compose.foundation.layout.PaddingValues,
    viewModel: TodayViewModel,
    onCard: (TodayCard) -> Unit,
    notificationPrompt: (@Composable () -> Unit)?
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Greeting(state.dayPart)
        DateNavigator(state.date, null, viewModel)
        WeekStrip(state.weekDays, viewModel::selectDate)
        val text = when (state.daysUntilStart) {
            null -> stringResource(R.string.no_plan_for_day)
            1L -> stringResource(R.string.countdown_tomorrow)
            else -> stringResource(R.string.countdown_to_start, state.daysUntilStart)
        }
        Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        state.daysUntilStart?.let { days ->
            Text(stringResource(R.string.before_start_hint), textAlign = TextAlign.Center)
            Button(onClick = { viewModel.selectDate(state.date.plusDays(days)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.see_day_one))
            }
        }
        notificationPrompt?.invoke()
        state.card?.let { ActionCard(it, onCard) }
    }
}

@Composable
private fun ActionCard(card: TodayCard, onCard: (TodayCard) -> Unit) {
    val (text, button) = when (card) {
        is TodayCard.RenewPlan ->
            stringResource(R.string.renew_card, card.planTitle, card.end.pretty()) to stringResource(R.string.renew_button, card.nextYear)
        is TodayCard.ReviewDue -> stringResource(
            when (card.period.type) {
                ReviewType.WEEK -> R.string.review_card_week
                ReviewType.MONTH -> R.string.review_card_month
                ReviewType.QUARTER -> R.string.review_card_quarter
                ReviewType.YEAR -> R.string.review_card_year
            }
        ) to stringResource(R.string.review_start)
        TodayCard.BackupDue -> stringResource(R.string.backup_card) to stringResource(R.string.backup_save)
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = { onCard(card) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(button) }
        }
    }
}

@Composable
private fun GoodDayBanner() {
    val message = stringResource(R.string.good_day_message)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag(TAG_GOOD_DAY),
        verticalAlignment = Alignment.CenterVertically
    ) {
        KolamLoop(progress = rememberKolamProgress(animate = systemAnimationsEnabled()), size = 40.dp, contentDescription = stringResource(R.string.good_day))
        Spacer(Modifier.width(8.dp))
        Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun TodayContent(
    state: TodayUiState.Content,
    viewModel: TodayViewModel,
    onCard: (TodayCard) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedTaskId by rememberSaveable(state.date.toString()) { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag(TAG_TASK_LIST),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
    ) {
        item { DayHeader(state, viewModel) }
        item { WeekStrip(state.weekDays, viewModel::selectDate) }
        state.card?.let { card -> item { ActionCard(card, onCard) } }
        if (state.isTimeOff) {
            item {
                Text(stringResource(R.string.time_off_today), style = MaterialTheme.typography.bodyMedium)
                if (state.canEdit) {
                    TextButton(onClick = viewModel::endTimeOff, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.time_off_end_day)) }
                }
            }
        }
        if (state.isWarmup) {
            item {
                Text(
                    stringResource(R.string.warm_up_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // One list item, so the card sits right under what to do now.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NowCard(state, viewModel)
                if (state.date == state.today) CheerCard(state.date, state.cheers)
            }
        }
        item { DayActions(state, viewModel) }
        if (!state.canEdit) {
            item {
                Text(
                    stringResource(R.string.future_day_read_only),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Text(stringResource(R.string.tasks_for_day), style = MaterialTheme.typography.titleMedium)
        }

        items(state.tasks, key = { it.id }) { task ->
            TaskRow(
                task = task,
                done = state.ticks[task.id]?.done == true,
                didItDifferently = state.ticks[task.id]?.didItDifferently == true,
                fromHealth = state.ticks[task.id]?.takeIf { it.done }?.source == HealthSync.SOURCE,
                canEdit = state.canEdit,
                expanded = expandedTaskId == task.id,
                state = state,
                onCircleClick = { viewModel.toggleTick(task) },
                onRowClick = { expandedTaskId = if (expandedTaskId == task.id) null else task.id },
                onWeightChange = viewModel::setWeight,
                onWaistChange = viewModel::setWaist,
                onSpendingAdd = viewModel::addUnplannedSpending,
                onSpendingClear = viewModel::clearSpending,
                onProblemAdjust = viewModel::adjustProblemCount,
                extras = { TaskExtras(task, state, viewModel) }
            )
        }

        // Below the tasks: ticking is the everyday job, these are extras.
        item { HealthCard(state, viewModel) }
        item(key = "notes/${state.date}") { DayNotesCard(state, viewModel) }
    }
}

@Composable
private fun DayHeader(state: TodayUiState.Content, viewModel: TodayViewModel) {
    val title = when {
        state.isWarmup -> stringResource(R.string.warm_up_day)
        state.dayNumber != null -> stringResource(R.string.day_number, state.dayNumber, state.planDays)
        else -> null
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Greeting(state.dayPart)
        DateNavigator(state.date, title, viewModel)
        if (state.run > 0) Text(pluralStringResource(R.plurals.run_days, state.run, state.run), style = MaterialTheme.typography.bodyMedium)
        state.focus?.let {
            Text(stringResource(R.string.focus_this_week, it), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Greeting(part: DayPart?) {
    val text = when (part) {
        DayPart.MORNING -> R.string.good_morning
        DayPart.AFTERNOON -> R.string.good_afternoon
        DayPart.EVENING -> R.string.good_evening
        null -> return
    }
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun DateNavigator(date: LocalDate, title: String?, viewModel: TodayViewModel) {
    val prevLabel = stringResource(R.string.previous_day)
    val nextLabel = stringResource(R.string.next_day)
    val todayLabel = stringResource(R.string.back_to_today)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = { viewModel.selectDate(date.minusDays(1)) },
            modifier = Modifier.testTag(TAG_PREV_DAY).semantics { contentDescription = prevLabel }
        ) {
            Text(stringResource(R.string.arrow_previous), style = MaterialTheme.typography.titleLarge)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(onClickLabel = todayLabel) { viewModel.goToToday() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(date.format(DateTimeFormatter.ofPattern("EEEE")), style = MaterialTheme.typography.titleLarge)
            Text(date.pretty(), style = MaterialTheme.typography.bodyMedium)
            title?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
        }
        IconButton(
            onClick = { viewModel.selectDate(date.plusDays(1)) },
            modifier = Modifier.testTag(TAG_NEXT_DAY).semantics { contentDescription = nextLabel }
        ) {
            Text(stringResource(R.string.arrow_next), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun WeekStrip(
    weekDays: List<WeekDayInfo>,
    onSelectDate: (LocalDate) -> Unit
) {
    val goodDayLabel = stringResource(R.string.good_day)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        weekDays.forEach { info ->
            val dayInitial = info.date.format(DateTimeFormatter.ofPattern("EEE"))
            val label = info.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")).let {
                if (info.isGoodDay) stringResource(R.string.day_good_day, it, goodDayLabel) else it
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (info.isSelected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surface
                    )
                    .clickable { onSelectDate(info.date) }
                    .semantics { contentDescription = label },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(dayInitial, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                Text(
                    info.date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (info.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                if (info.isGoodDay) {
                    KolamLoop(size = 24.dp, contentDescription = goodDayLabel)
                } else {
                    Spacer(Modifier.size(24.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NowCard(state: TodayUiState.Content, viewModel: TodayViewModel) {
    val nowTask = state.tasks.firstOrNull { it.id == state.nowTaskId }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(stringResource(R.string.now_label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (state.earlierOpen > 0) {
                Text(stringResource(R.string.earlier_open, state.earlierOpen), style = MaterialTheme.typography.bodySmall)
            }
            if (nowTask == null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(if (state.tasks.isEmpty()) R.string.no_tasks_yet else R.string.all_done),
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text(nowTask.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.time_and_minutes, nowTask.at, nowTask.min),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.toggleTick(nowTask) },
                        enabled = state.canEdit,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(TAG_DONE_BUTTON)
                    ) {
                        Text(stringResource(R.string.done))
                    }
                    TextButton(
                        onClick = { viewModel.toggleTick(nowTask, didItDifferently = true) },
                        enabled = state.canEdit,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.did_it_differently))
                    }
                }
            }
                Text(stringResource(R.string.differently_hint), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayActions(state: TodayUiState.Content, viewModel: TodayViewModel) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (state.canEdit && state.date == state.today) {
            TextButton(
                onClick = viewModel::tickDueTasks,
                modifier = Modifier.heightIn(min = 48.dp).testTag(TAG_TICK_DUE)
            ) {
                Text(stringResource(R.string.tick_due_tasks))
            }
        }
        // A plan without busy-day tasks has nothing to switch to.
        if (state.plan.library.busyDay.isEmpty() && !state.isBusyDay) return@FlowRow
        val busyLabel = stringResource(if (state.isBusyDay) R.string.busy_day_on else R.string.busy_day_off)
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(busyLabel, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = state.isBusyDay,
                onCheckedChange = viewModel::setBusyDay,
                enabled = state.canEdit,
                modifier = Modifier.testTag(TAG_BUSY_DAY).semantics { contentDescription = busyLabel }
            )
        }
    }
}

@Composable
private fun TaskRow(
    task: PlannedTask,
    done: Boolean,
    didItDifferently: Boolean,
    fromHealth: Boolean,
    canEdit: Boolean,
    expanded: Boolean,
    state: TodayUiState.Content,
    onCircleClick: () -> Unit,
    onRowClick: () -> Unit,
    onWeightChange: (Float) -> Unit,
    onWaistChange: (Float) -> Unit,
    onSpendingAdd: (Long) -> Unit,
    onSpendingClear: () -> Unit,
    onProblemAdjust: (PlannedTask, Boolean, Int) -> Unit,
    extras: @Composable () -> Unit
) {
    val circleLabel = stringResource(if (done) R.string.untick_task else R.string.tick_task)
    val animationsOn = systemAnimationsEnabled()
    val fillColor by animateColorAsState(
        targetValue = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = if (animationsOn) tween(200) else snap(),
        label = "tickFill"
    )
    val bounce by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (done) 1f else 0.92f,
        animationSpec = if (animationsOn) {
            spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)
        } else {
            snap()
        },
        label = "tickBounce"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRowClick)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer { scaleX = bounce; scaleY = bounce }
                        .clip(CircleShape)
                        .background(fillColor)
                        .testTag(TAG_TICK_CIRCLE),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(enabled = canEdit, onClick = onCircleClick)
                            .testTag("${TAG_TICK_CIRCLE}_${task.id}")
                            .semantics { contentDescription = circleLabel },
                        contentAlignment = Alignment.Center
                    ) {
                        if (done) {
                            Text(stringResource(R.string.tick_mark), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    val timeText = stringResource(R.string.time_and_minutes, task.at, task.min)
                    Text(
                        if (didItDifferently) {
                            stringResource(R.string.time_and_minutes_label, timeText, stringResource(R.string.did_it_differently))
                        } else if (fromHealth) {
                            stringResource(R.string.time_and_minutes_label, timeText, stringResource(R.string.from_health_connect))
                        } else {
                            timeText
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (expanded) {
                TaskDetails(
                    task = task,
                    state = state,
                    onWeightChange = onWeightChange,
                    onWaistChange = onWaistChange,
                    onSpendingAdd = onSpendingAdd,
                    onSpendingClear = onSpendingClear,
                    onProblemAdjust = onProblemAdjust,
                    extras = extras
                )
            }
        }
    }
}

@Composable
private fun TaskDetails(
    task: PlannedTask,
    state: TodayUiState.Content,
    onWeightChange: (Float) -> Unit,
    onWaistChange: (Float) -> Unit,
    onSpendingAdd: (Long) -> Unit,
    onSpendingClear: () -> Unit,
    onProblemAdjust: (PlannedTask, Boolean, Int) -> Unit,
    extras: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        task.sub?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (task.steps.isNotEmpty()) {
            task.steps.forEach { step -> Text(stringResource(R.string.bullet_item, step), style = MaterialTheme.typography.bodyMedium) }
        }
        task.meal?.let { mealKey ->
            val meal = mealForLevel(state.plan.library.meals[mealKey], state.settings.kcalLevel)
            if (meal != null) {
                Text(meal.summary, style = MaterialTheme.typography.titleSmall)
                meal.items.forEach { item -> Text(stringResource(R.string.bullet_item, item), style = MaterialTheme.typography.bodyMedium) }
                if (state.settings.showCalories) Text(
                    stringResource(R.string.calories_and_protein, meal.kcal, meal.proteinG),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (task.id == "start" && state.canEdit) {
            BodyRow(stringResource(R.string.weight_label), state.dayLog?.weight ?: state.health?.weightKg, state.lastWeightKg ?: 70f, 0.1f, onWeightChange)
            if (state.date.dayOfWeek == DayOfWeek.SUNDAY) {
                BodyRow(stringResource(R.string.waist_label), state.dayLog?.waist, 34f, 0.5f, onWaistChange)
            }
        }
        if ((task.dsa != null || task.sql != null) && state.canEdit) {
            val correction = state.corrections[task.id]
            if (task.dsa != null) {
                StepperRow(
                    label = stringResource(R.string.dsa_problems),
                    value = (correction?.dsaCorrection ?: task.dsa).toString(),
                    step = 1f,
                    onDecrease = { onProblemAdjust(task, true, -1) },
                    onIncrease = { onProblemAdjust(task, true, 1) }
                )
            }
            if (task.sql != null) {
                StepperRow(
                    label = stringResource(R.string.sql_problems),
                    value = (correction?.sqlCorrection ?: task.sql).toString(),
                    step = 1f,
                    onDecrease = { onProblemAdjust(task, false, -1) },
                    onIncrease = { onProblemAdjust(task, false, 1) }
                )
            }
        }
        if (task.id == "close" && state.canEdit) {
            Text(stringResource(R.string.unplanned_spending), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50L to R.string.spend_plus_50, 100L to R.string.spend_plus_100, 500L to R.string.spend_plus_500)
                    .forEach { (rupees, label) ->
                        TextButton(
                            onClick = { onSpendingAdd(rupees * 100) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(stringResource(label)) }
                    }
            }
            state.dayLog?.unplannedSpending?.let { paise ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.money_rupees, paise / 100), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onSpendingClear, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.clear)) }
                }
            }
        }
        extras()
    }
}

/** Nothing is stored until a button is pressed: until then it says "not entered today". */
@Composable
private fun BodyRow(label: String, today: Float?, start: Float, step: Float, onChange: (Float) -> Unit) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val value = today ?: start
    fun rounded(v: Float) = (v * 10).roundToInt() / 10f
    StepperRow(
        label = label,
        value = "%.1f".format(value) + if (today == null) stringResource(R.string.not_entered_today) else "",
        step = step,
        onDecrease = { onChange(rounded(value - step)) },
        onIncrease = { onChange(rounded(value + step)) }
    )
    Row {
        if (today == null) {
            TextButton(onClick = { onChange(value) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.same_as_shown)) }
        }
        TextButton(onClick = { typing = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.type_it)) }
    }
    if (typing) NumberDialog(label, "%.1f".format(java.util.Locale.ROOT, value), { typing = false }, onChange)
}

@Composable
internal fun StepperRow(
    label: String,
    value: String,
    step: Float,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val decreaseLabel = stringResource(R.string.decrease_by, step)
    val increaseLabel = stringResource(R.string.increase_by, step)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(stringResource(R.string.field_value, label, value), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onDecrease, modifier = Modifier.heightIn(min = 48.dp).semantics {
            contentDescription = decreaseLabel
        }) { Text(stringResource(R.string.decrease), style = MaterialTheme.typography.titleLarge) }
        TextButton(onClick = onIncrease, modifier = Modifier.heightIn(min = 48.dp).semantics {
            contentDescription = increaseLabel
        }) { Text(stringResource(R.string.increase), style = MaterialTheme.typography.titleLarge) }
    }
}

