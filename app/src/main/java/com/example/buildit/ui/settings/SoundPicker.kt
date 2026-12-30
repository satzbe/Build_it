package com.example.buildit.ui.settings

import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.buildit.R
import com.example.buildit.reminders.Sounds

/** A button that names the current sound and opens the list. A tap on a row plays it. */
@Composable
fun SoundPicker(alarm: Boolean) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    var current by remember { mutableStateOf(Sounds.chosen(context, alarm)) }
    val sounds = remember { Sounds.installed(context, alarm) }
    val name = sounds.firstOrNull { it.uri == current }?.name ?: stringResource(R.string.usual_sound)
    val title = stringResource(if (alarm) R.string.alarm_sound else R.string.reminder_sound)

    OutlinedButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.field_value, title, name))
    }
    if (!open) return

    var picked by remember { mutableStateOf<Uri?>(current) }
    var playing by remember { mutableStateOf<Ringtone?>(null) }
    DisposableEffect(Unit) { onDispose { playing?.stop() } }
    fun play(uri: Uri) {
        playing?.stop()
        playing = RingtoneManager.getRingtone(context, uri)?.apply {
            audioAttributes = AudioAttributes.Builder()
                .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                .build()
            play()
        }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            if (sounds.isEmpty()) Text(stringResource(R.string.no_sounds))
            else LazyColumn {
                items(sounds) { sound ->
                    val select = { picked = sound.uri; play(sound.uri) }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(picked == sound.uri, role = Role.RadioButton, onClick = select),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = picked == sound.uri, onClick = null)
                        Text(sound.name)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                picked?.let { Sounds.choose(context, alarm, it); current = it }
                open = false
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } }
    )
}
