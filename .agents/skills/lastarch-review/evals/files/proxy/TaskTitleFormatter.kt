fun formatTaskTitle(raw: String): String = raw.trim().ifEmpty { "Task" }

class TaskTitleFormatter {
    fun format(raw: String): String = formatTaskTitle(raw)
}
