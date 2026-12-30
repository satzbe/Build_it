package com.example.buildit.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.domain.AttachedFile

/**
 * The files of a day or a task. A tap opens one in whichever app reads it. With [onAttach] and
 * [onRemove] null the list is read only.
 */
@Composable
fun AttachedFiles(files: List<AttachedFile>, onAttach: ((uri: String, name: String) -> Unit)?, onRemove: ((AttachedFile) -> Unit)?) {
    val context = LocalContext.current
    var problem by remember { mutableStateOf<Int?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || onAttach == null) return@rememberLauncherForActivityResult
        // Without this the link stops working after the phone restarts.
        if (context.keepReading(uri)) {
            problem = null
            onAttach(uri.toString(), context.fileName(uri))
        } else {
            problem = R.string.file_not_attached
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        files.forEach { file ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { problem = if (context.open(file)) null else R.string.file_missing },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text(file.name) }
                if (onRemove != null) {
                    TextButton(onClick = { onRemove(file) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.remove)) }
                }
            }
        }
        if (onAttach != null) {
            OutlinedButton(onClick = { pick.launch(arrayOf("*/*")) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.attach_file))
            }
        }
        problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
    }
}

private fun Context.keepReading(uri: Uri): Boolean = try {
    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    true
} catch (e: SecurityException) {
    false
}

private fun Context.fileName(uri: Uri): String =
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    } ?: uri.lastPathSegment ?: getString(R.string.attached_file)

private fun Context.open(file: AttachedFile): Boolean = try {
    val uri = Uri.parse(file.uri)
    startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, contentResolver.getType(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    )
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}
