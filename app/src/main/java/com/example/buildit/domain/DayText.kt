package com.example.buildit.domain

data class DayTextTask(val line: String, val done: Boolean, val details: List<String> = emptyList())

/** One whole day as plain text, to paste into a message or a document. Empty parts are left out. */
object DayText {
    fun build(title: String, tasks: List<DayTextTask>, facts: List<String>, noteHeading: String, note: String?, files: List<String>): String =
        buildString {
            appendLine(title)
            if (tasks.isNotEmpty()) appendLine()
            tasks.forEach { task ->
                appendLine((if (task.done) "[x] " else "[ ] ") + task.line)
                task.details.filter { it.isNotBlank() }.forEach { detail -> detail.lines().forEach { appendLine("    $it") } }
            }
            if (facts.isNotEmpty()) appendLine()
            facts.forEach { appendLine(it) }
            if (!note.isNullOrBlank()) {
                appendLine()
                appendLine(noteHeading)
                appendLine(note)
            }
            if (files.isNotEmpty()) appendLine()
            files.forEach { appendLine(it) }
        }.trimEnd()
}
