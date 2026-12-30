package com.example.buildit.reminders

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri

data class Sound(val uri: Uri, val name: String)

/**
 * The sound the user picked for reminders and for alarms. Kept on this phone only, outside backups,
 * because another phone has other sounds.
 */
object Sounds {
    private fun saved(context: Context) = context.getSharedPreferences("sounds", Context.MODE_PRIVATE)
    private fun key(alarm: Boolean) = if (alarm) "alarm" else "reminder"
    private fun type(alarm: Boolean) = if (alarm) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION

    /** Null until the user picks one: the phone's usual sound is used then. */
    fun chosen(context: Context, alarm: Boolean): Uri? = saved(context).getString(key(alarm), null)?.let(Uri::parse)

    fun usual(alarm: Boolean): Uri = RingtoneManager.getDefaultUri(type(alarm))

    fun choose(context: Context, alarm: Boolean, uri: Uri) {
        saved(context).edit().putString(key(alarm), uri.toString()).apply()
        Notifications.channel(context, alarm)
    }

    /** Only sounds already on the phone, so nothing has to be downloaded. */
    fun installed(context: Context, alarm: Boolean): List<Sound> {
        val manager = RingtoneManager(context).apply { setType(type(alarm)) }
        return manager.cursor.let { cursor ->
            List(cursor.count) { position ->
                cursor.moveToPosition(position)
                val name = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)
                Sound(manager.getRingtoneUri(position), name)
            }
        }
    }
}
