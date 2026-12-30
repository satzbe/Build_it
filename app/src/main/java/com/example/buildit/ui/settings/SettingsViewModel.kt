package com.example.buildit.ui.settings

import android.content.Context
import android.net.Uri
import com.example.buildit.AppContainer
import com.example.buildit.data.BackupException
import com.example.buildit.data.BackupFile
import com.example.buildit.data.BackupSummary
import com.example.buildit.data.UserSettings
import com.example.buildit.ui.common.LoadViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

sealed interface BackupState {
    data object Idle : BackupState
    data object Working : BackupState
    data object Saved : BackupState
    data class Ready(val file: BackupFile, val summary: BackupSummary) : BackupState
    data object Restored : BackupState
    data object Damaged : BackupState
    data object Newer : BackupState
    data object Failed : BackupState
}

class SettingsViewModel(container: AppContainer) : LoadViewModel<UserSettings>(container) {
    val backup = MutableStateFlow<BackupState>(BackupState.Idle)

    /** The latest weight, for the suggested water goal. */
    val weightKg = MutableStateFlow<Float?>(null)

    init { start() }

    override suspend fun load(): UserSettings {
        weightKg.value = container.repository.lastWeight(container.repository.today().plusDays(1))
        return container.settings.current()
    }

    fun update(reschedule: Boolean = false, change: (UserSettings) -> UserSettings) = write {
        container.settings.update(change)
        if (reschedule) container.repository.onScheduleChanged()
    }

    fun sendTest(alarm: Boolean = false) = container.scheduler.sendTestIn(1, alarm)

    fun backupName(): String = "buildit-backup-${container.repository.today()}.json"

    fun saveTo(context: Context, uri: Uri) = working {
        val today = container.repository.today()
        container.repository.plans() // Loads the plan first if this is a very first start.
        val text = container.backup.export(today)
        withContext(Dispatchers.IO) {
            // "wt" empties the file first, so a shorter backup never keeps the end of an older one.
            (context.contentResolver.openOutputStream(uri, "wt") ?: error("No file")).use { it.write(text.toByteArray()) }
        }
        container.settings.update { it.copy(lastBackupDate = today.toString()) }
        BackupState.Saved
    }

    /** Reads and checks only. Nothing changes until [restore]. */
    fun check(context: Context, uri: Uri) = working {
        val text = withContext(Dispatchers.IO) {
            (context.contentResolver.openInputStream(uri) ?: error("No file")).use { it.readBytes().decodeToString() }
        }
        withContext(Dispatchers.Default) {
            val file = container.backup.parse(text)
            BackupState.Ready(file, container.backup.summary(file))
        }
    }

    fun restore(file: BackupFile) = working {
        container.backup.restore(file)
        container.repository.reloadAll()
        BackupState.Restored
    }

    private fun working(block: suspend () -> BackupState) = write {
        backup.value = BackupState.Working
        backup.value = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupException) {
            if (e.reason == BackupException.Reason.NEWER) BackupState.Newer else BackupState.Damaged
        } catch (e: Exception) {
            BackupState.Failed
        }
    }
}
