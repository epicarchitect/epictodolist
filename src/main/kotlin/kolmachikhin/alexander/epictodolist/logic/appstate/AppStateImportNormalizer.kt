package kolmachikhin.alexander.epictodolist.logic.appstate

import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object AppStateImportNormalizer {

    fun normalize(
        state: AppState,
        legacy: Boolean,
    ): AppState {
        if (legacy) normalizeLegacy(state)
        normalizeRepeatables(state)
        normalizeChallenges(state)
        validateOccurrences(state)
        validateChallengeLinks(state)
        state.status.idCounter = findMaxId(state)
        return state
    }

    private fun normalizeLegacy(state: AppState) {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate().toEpochDay()
        for (task in state.repeatableTasks) {
            task.nextOccurrenceEpochDay = task.firstOccurrenceAfter(now, zone)
        }
        val activeTaskIds = state.challenges
            .filter { it.isActive }
            .flatMap { challenge -> challenge.tasks!!.map { it.currentTask.id to it.id } }
        for (challenge in state.challenges) {
            challenge.currentDayStartEpochDay = if (challenge.isActive) today else null
        }
        for (current in state.currentTasks) {
            val source = activeTaskIds.firstOrNull { it.first == current.id }
            if (source != null) {
                current.sourceType = CurrentTaskModel.SOURCE_CHALLENGE
                current.sourceId = source.second
                current.occurrenceEpochDay = today
            }
        }
    }

    private fun normalizeRepeatables(state: AppState) {
        for (rule in state.repeatableTasks) {
            val hasDays = rule.copyDays!!.any { it }
            if (!hasDays) {
                require(rule.nextOccurrenceEpochDay == null) { "Cursor without schedule days" }
                continue
            }
            val cursor = rule.nextOccurrenceEpochDay
            require(cursor != null) { "Repeatable task has no cursor" }
            val dayIndex = LocalDate.ofEpochDay(cursor).dayOfWeek.value - 1
            require(rule.copyDays!![dayIndex]) { "Cursor points to unselected day" }
        }
    }

    private fun normalizeChallenges(state: AppState) {
        for (challenge in state.challenges) {
            if (challenge.isActive) {
                require(challenge.currentDayStartEpochDay != null) {
                    "Active challenge has no day start"
                }
            } else {
                challenge.currentDayStartEpochDay = null
            }
        }
    }

    private fun validateOccurrences(state: AppState) {
        val keys = HashSet<String>()
        for (task in state.currentTasks) {
            validateOccurrence(task.sourceType, task.sourceId, task.occurrenceEpochDay, keys)
        }
        for (task in state.completedTasks) {
            validateOccurrence(task.sourceType, task.sourceId, task.occurrenceEpochDay, keys)
        }
    }

    private fun validateOccurrence(
        sourceType: Int?,
        sourceId: Int?,
        occurrenceEpochDay: Long?,
        keys: HashSet<String>,
    ) {
        val filled = listOf(sourceType, sourceId, occurrenceEpochDay).count { it != null }
        require(filled == 0 || filled == 3) { "Incomplete occurrence key" }
        if (filled == 0) return
        require(
            sourceType == CurrentTaskModel.SOURCE_REPEATABLE ||
                sourceType == CurrentTaskModel.SOURCE_CHALLENGE,
        ) { "Unknown occurrence source" }
        require(keys.add("$sourceType:$sourceId:$occurrenceEpochDay")) {
            "Duplicate occurrence key"
        }
    }

    private fun validateChallengeLinks(state: AppState) {
        for (current in state.currentTasks) {
            if (current.sourceType != CurrentTaskModel.SOURCE_CHALLENGE) continue
            val challenge = state.challenges.firstOrNull { candidate ->
                candidate.isActive && candidate.tasks!!.any { it.id == current.sourceId }
            }
            require(challenge != null) { "Challenge occurrence has no active task" }
            require(current.occurrenceEpochDay == challenge.currentDayStartEpochDay) {
                "Challenge occurrence date mismatch"
            }
        }
    }

    private fun findMaxId(state: AppState): Int {
        val ids = ArrayList<Int>()
        ids.add(state.status.idCounter)
        ids.addAll(state.achievements.map { it.id })
        ids.addAll(state.notifications.map { it.id })
        ids.addAll(state.products.map { it.id })
        ids.addAll(state.skills.map { it.id })
        ids.addAll(state.completedTasks.map { it.id })
        ids.addAll(state.currentTasks.map { it.id })
        ids.addAll(state.repeatableTasks.map { it.id })
        for (challenge in state.challenges) {
            ids.add(challenge.id)
            for (task in challenge.tasks!!) {
                ids.add(task.id)
                ids.add(task.currentTask.id)
            }
        }
        return ids.maxOrNull() ?: 0
    }
}
