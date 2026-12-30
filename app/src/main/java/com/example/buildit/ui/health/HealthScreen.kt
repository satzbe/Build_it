package com.example.buildit.ui.health

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.buildit.AppContainer
import com.example.buildit.R
import com.example.buildit.data.health.HealthConnectSource
import com.example.buildit.data.health.SyncResult
import com.example.buildit.domain.HealthType
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.LoadViewModel
import com.example.buildit.ui.common.Loaded
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.common.Section
import java.time.Instant
import java.time.format.DateTimeFormatter

data class HealthUi(
    val available: Boolean,
    val granted: Set<HealthType>,
    /** Null when this phone does not offer it. */
    val history: Boolean?,
    val background: Boolean?,
    val lastSync: Long?,
    val failed: Boolean
)

class HealthViewModel(container: AppContainer) : LoadViewModel<HealthUi>(container) {
    private var failed = false

    init { start() }

    override suspend fun load(): HealthUi {
        val source = container.healthConnect
        return HealthUi(
            available = source.available,
            granted = container.health.granted(),
            history = if (source.historySupported()) source.historyGranted() else null,
            background = if (source.backgroundSupported()) source.backgroundGranted() else null,
            lastSync = container.health.lastSync(),
            failed = failed
        )
    }

    fun sync(allAgain: Boolean = false) = write {
        failed = container.health.sync(allAgain) == SyncResult.FAILED
        reload()
    }

    /** Permissions can change in Health Connect while the app is in the background. */
    fun refresh() = reload()

    fun zone() = container.clock.zone
}

@Composable
fun HealthScreen(viewModel: HealthViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    // Android stops showing its window after two refusals: then the settings page is the only way.
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (granted.isEmpty()) context.openHealthSettings() else viewModel.sync(allAgain = true)
    }
    AppScreen(stringResource(R.string.health_connect), onBack = onBack) { padding ->
        Loaded(viewModel) { ui ->
            ScrollColumn(padding) {
                if (!ui.available) {
                    Text(stringResource(R.string.health_unavailable))
                    return@ScrollColumn
                }
                Text(stringResource(R.string.health_intro))
                Section(stringResource(R.string.health_status)) {
                    HealthType.entries.forEach { type ->
                        val status = stringResource(if (type in ui.granted) R.string.connected else R.string.not_connected)
                        Text(stringResource(R.string.field_value, stringResource(type.label()), status))
                    }
                    if (ui.granted.size < HealthType.entries.size) {
                        Button(onClick = { ask.launch(HealthConnectSource.READ_ALL) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.connect))
                        }
                    }
                    Text(
                        ui.lastSync?.let {
                            val time = Instant.ofEpochMilli(it).atZone(viewModel.zone()).format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))
                            stringResource(R.string.last_sync, time)
                        } ?: stringResource(R.string.never_synced)
                    )
                    if (ui.granted.isNotEmpty()) Text(stringResource(R.string.priority_hint), style = MaterialTheme.typography.bodySmall)
                    if (ui.failed) Text(stringResource(R.string.sync_failed), color = MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick = { viewModel.sync() }, enabled = ui.granted.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.sync_now))
                    }
                    OutlinedButton(onClick = { context.openHealthSettings() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.manage_permissions))
                    }
                }
                // Asked separately and later: only once something is connected.
                if (ui.granted.isNotEmpty() && ui.history == false) {
                    Extra(R.string.history_title, R.string.history_why) { ask.launch(setOf(HealthConnectSource.HISTORY)) }
                }
                if (ui.granted.isNotEmpty() && ui.background == false) {
                    Extra(R.string.background_title, R.string.background_why) { ask.launch(setOf(HealthConnectSource.BACKGROUND)) }
                }
            }
        }
    }
}

@Composable
private fun Extra(title: Int, why: Int, onAllow: () -> Unit) = Section(stringResource(title)) {
    Text(stringResource(why))
    OutlinedButton(onClick = onAllow, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.allow)) }
}

internal fun HealthType.label() = when (this) {
    HealthType.STEPS -> R.string.steps_label
    HealthType.DISTANCE -> R.string.distance_label
    HealthType.EXERCISE -> R.string.exercise_label
    HealthType.SLEEP -> R.string.sleep_label
    HealthType.WEIGHT -> R.string.weight_label
    HealthType.HEART_RATE -> R.string.heart_rate_label
    HealthType.RESTING_HEART_RATE -> R.string.resting_heart_rate_label
    HealthType.BLOOD_PRESSURE -> R.string.blood_pressure_label
    HealthType.CALORIES -> R.string.calories_burned_label
}

private fun Context.openHealthSettings() {
    try {
        startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
    } catch (e: ActivityNotFoundException) {
        // The screen already says when Health Connect is not there.
    }
}
