package com.example.buildit

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.buildit.data.UserSettings
import com.example.buildit.reminders.Notifications
import com.example.buildit.reminders.RescheduleWorker
import com.example.buildit.data.health.HealthSyncWorker
import com.example.buildit.ui.health.HealthScreen
import com.example.buildit.ui.health.HealthViewModel
import com.example.buildit.ui.common.containerViewModel
import com.example.buildit.ui.goals.GoalsScreen
import com.example.buildit.ui.goals.GoalsViewModel
import com.example.buildit.ui.money.MoneyScreen
import com.example.buildit.ui.money.MoneyViewModel
import com.example.buildit.ui.onboarding.FirstLaunchScreen
import com.example.buildit.ui.onboarding.SetupFileButton
import com.example.buildit.ui.plan.CustomiseScreen
import com.example.buildit.ui.plan.CustomiseViewModel
import com.example.buildit.ui.plan.FreeTimeScreen
import com.example.buildit.ui.plan.FreeTimeViewModel
import com.example.buildit.ui.plan.MyWeekScreen
import com.example.buildit.ui.plan.MyWeekViewModel
import com.example.buildit.ui.plan.PlanScreen
import com.example.buildit.ui.plan.PlanViewModel
import com.example.buildit.ui.plan.PrepScreen
import com.example.buildit.ui.plan.PrepViewModel
import com.example.buildit.ui.plan.TimeOffScreen
import com.example.buildit.ui.plan.TimeOffViewModel
import com.example.buildit.ui.plan.YearsScreen
import com.example.buildit.ui.plan.YearsViewModel
import com.example.buildit.ui.progress.ProgressScreen
import com.example.buildit.ui.progress.ProgressViewModel
import com.example.buildit.ui.reviews.ReviewListScreen
import com.example.buildit.ui.reviews.ReviewListViewModel
import com.example.buildit.ui.reviews.ReviewScreen
import com.example.buildit.ui.reviews.ReviewViewModel
import com.example.buildit.ui.settings.ReminderHelpScreen
import com.example.buildit.ui.settings.SettingsScreen
import com.example.buildit.ui.settings.SettingsViewModel
import com.example.buildit.ui.theme.BuildItTheme
import com.example.buildit.ui.today.TodayScreen
import com.example.buildit.ui.today.TodayViewModel
import com.example.buildit.ui.today.vibrator
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as BuildItApplication).container
        lifecycleScope.launch {
            container.settings.update { it.copy(firstUseDate = it.firstUseDate ?: container.repository.today().toString()) }
            container.scheduler.reschedule()
        }
        RescheduleWorker.start(this)
        HealthSyncWorker.start(this)

        setContent {
            BuildItTheme {
                val settings by container.settings.settings.collectAsState(initial = null)
                val current = settings
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when {
                        current == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        current.onboardingDone -> BuildItApp(container, current)
                        else -> {
                            val scope = rememberCoroutineScope()
                            val backup = containerViewModel("setup") { SettingsViewModel(container) }
                            FirstLaunchScreen(Modifier.safeDrawingPadding(), setupFile = { SetupFileButton(backup) }) { change ->
                                scope.launch { container.settings.update(change) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", R.string.nav_today, Icons.Default.Home),
    Tab("plan", R.string.nav_plan, Icons.Default.DateRange),
    Tab("progress", R.string.nav_progress, Icons.Default.CheckCircle),
    Tab("goals", R.string.nav_goals, Icons.Default.Star)
)

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun BuildItApp(container: AppContainer, settings: UserSettings) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val context = LocalContext.current
    // Lives as long as the app, so Progress can open a day in it.
    val today = containerViewModel("today") { TodayViewModel(container, context.applicationContext.vibrator()) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        today.refreshClock()
        // Sync on every return to the app; it does nothing when nothing is connected.
        scope.launch { container.health.sync() }
        onPauseOrDispose { }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = { nav.openTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { TabLabel(stringResource(tab.label)) }
                    )
                }
            }
        }
    ) { padding ->
        val back: () -> Unit = { nav.popBackStack() }
        NavHost(nav, startDestination = "today", modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            composable("today") {
                TodayScreen(
                    viewModel = today,
                    onSettingsClick = { nav.navigate("settings") },
                    onRenewClick = { nav.navigate("years") },
                    onReviewClick = { nav.navigate("review/$it") },
                    onBackupClick = { nav.navigate("settings") },
                    notificationPrompt = if (settings.notificationAsked || Notifications.allowed(context)) null else {
                        { NotificationPrompt(container) }
                    }
                )
            }
            composable("plan") {
                PlanScreen(
                    containerViewModel { PlanViewModel(container) },
                    onPrep = { nav.navigate("prep") }, onTimeOff = { nav.navigate("timeoff") }, onYears = { nav.navigate("years") },
                    onMyWeek = { nav.navigate("myweek") }, onCustomise = { nav.navigate("customise") },
                    onFreeTime = { nav.navigate("freetime") }, onSettings = { nav.navigate("settings") }
                )
            }
            composable("progress") { ProgressScreen(containerViewModel { ProgressViewModel(container) }, { nav.navigate("settings") }) { nav.navigate("money") } }
            composable("money") { MoneyScreen(containerViewModel { MoneyViewModel(container) }, back) }
            composable("goals") { GoalsScreen(containerViewModel { GoalsViewModel(container) }, { nav.navigate("settings") }) { nav.navigate("reviews") } }
            composable("settings") {
                SettingsScreen(
                    containerViewModel { SettingsViewModel(container) }, back,
                    onYears = { nav.navigate("years") }, onReminderHelp = { nav.navigate("reminderhelp") },
                    onHealth = { nav.navigate("health") }
                )
            }
            composable("health") { HealthScreen(containerViewModel { HealthViewModel(container) }, back) }
            composable("reminderhelp") { ReminderHelpScreen(containerViewModel { SettingsViewModel(container) }, back) }
            composable("freetime") { FreeTimeScreen(containerViewModel { FreeTimeViewModel(container) }, back) }
            composable("myweek") { MyWeekScreen(containerViewModel { MyWeekViewModel(container) }, back) }
            composable("customise") { CustomiseScreen(containerViewModel { CustomiseViewModel(container) }, back) }
            composable("prep") { PrepScreen(containerViewModel { PrepViewModel(container) }, back) }
            composable("timeoff") { TimeOffScreen(containerViewModel { TimeOffViewModel(container) }, back) }
            composable("years") { YearsScreen(containerViewModel { YearsViewModel(container) }, back) }
            composable("reviews") { ReviewListScreen(containerViewModel { ReviewListViewModel(container) }, { nav.navigate("review/$it") }, back) }
            composable("review/{id}") { reviewEntry ->
                val id = requireNotNull(reviewEntry.arguments?.getString("id"))
                ReviewScreen(containerViewModel { ReviewViewModel(container, id) }, back)
            }
        }
    }
}

/** Four words must fit side by side, so tab labels stop growing at one and a half times. */
@Composable
private fun TabLabel(text: String) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1.5f))) {
        Text(text, maxLines = 1)
    }
}

/** A card on Today until answered. Android's own permission window opens only when the user says yes. */
@Composable
private fun NotificationPrompt(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val asked: () -> Unit = {
        scope.launch {
            container.settings.update { it.copy(notificationAsked = true) }
            container.scheduler.reschedule()
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked() }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.ask_notifications))
            Row {
                TextButton(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.allow_reminders)) }
                TextButton(onClick = asked) { Text(stringResource(R.string.not_now)) }
            }
        }
    }
}
