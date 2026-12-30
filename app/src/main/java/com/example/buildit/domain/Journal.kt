package com.example.buildit.domain

import kotlinx.serialization.Serializable

/** A link to a file on the phone. The file itself stays where the user keeps it. [taskId] null means the whole day. */
@Serializable
data class AttachedFile(val uri: String, val name: String, val taskId: String? = null)

/** What the user added to one day beside the day note: a note per task, and files. */
@Serializable
data class DayJournal(
    val taskNotes: Map<String, String> = emptyMap(),
    val files: List<AttachedFile> = emptyList()
) {
    fun withTaskNote(taskId: String, note: String) =
        copy(taskNotes = if (note.isBlank()) taskNotes - taskId else taskNotes + (taskId to note.take(NOTE_LIMIT)))

    fun attach(file: AttachedFile) = if (file in files) this else copy(files = files + file)

    fun detach(file: AttachedFile) = copy(files = files - file)

    fun filesFor(taskId: String?) = files.filter { it.taskId == taskId }

    companion object {
        /** Room for a full workout and food log, while keeping the backup file small. */
        const val NOTE_LIMIT = 20_000
    }
}
