fun normalizeTaskTitle(raw: String): String {
    val normalized = raw.trim()
    return if (normalized.isEmpty()) "Task" else normalized
}
