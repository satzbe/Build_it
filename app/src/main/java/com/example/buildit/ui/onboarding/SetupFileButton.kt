package com.example.buildit.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.ui.common.ConfirmDialog
import com.example.buildit.ui.common.pretty
import com.example.buildit.ui.settings.BackupState
import com.example.buildit.ui.settings.SettingsViewModel
import java.time.LocalDate

/** One file sets everything up. It is the same file as Settings > Backup, checked the same way. */
@Composable
fun SetupFileButton(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val state by viewModel.backup.collectAsState()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.check(context.applicationContext, uri)
    }
    OutlinedButton(
        onClick = { open.launch(arrayOf("*/*")) }, enabled = state != BackupState.Working, modifier = Modifier.heightIn(min = 48.dp)
    ) { Text(stringResource(R.string.load_setup_file)) }
    val message = when (state) {
        BackupState.Working -> R.string.working
        BackupState.Damaged -> R.string.backup_damaged
        BackupState.Newer -> R.string.backup_newer
        BackupState.Failed -> R.string.backup_failed
        else -> null
    }
    message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
    (state as? BackupState.Ready)?.let { ready ->
        ConfirmDialog(
            title = stringResource(R.string.load_setup_file),
            text = stringResource(R.string.setup_details, LocalDate.parse(ready.summary.date).pretty(), ready.summary.plans.joinToString()),
            confirm = stringResource(R.string.setup_load),
            onDismiss = { viewModel.backup.value = BackupState.Idle },
            onConfirm = { viewModel.restore(ready.file) }
        )
    }
}
