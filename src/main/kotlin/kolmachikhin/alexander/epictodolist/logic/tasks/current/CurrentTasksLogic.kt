package kolmachikhin.alexander.epictodolist.logic.tasks.current

import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeTaskModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengesRepository
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.database.tasks.completed.CompletedTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.completed.CompletedTasksRepository
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTasksRepository
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTasksRepository
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.Observer
import kolmachikhin.alexander.epictodolist.logic.challenges.ChallengesLogic
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Callable

class CurrentTasksLogic(core: Core) : Logic(core) {

    private val repository by lazy { CurrentTasksRepository.getInstance(context) }
    private val repeatableRepository by lazy { RepeatableTasksRepository.getInstance(context) }
    private val completedRepository by lazy { CompletedTasksRepository.getInstance(context) }
    private val challengesRepository by lazy { ChallengesRepository.getInstance(context) }
    private val database by lazy { AppDatabase.getInstance(context) }
    private val statusRepository by lazy { StatusRepository.getInstance(context) }
    private var tasks = ArrayList<CurrentTaskModel>()
    val observer = Observer<CurrentTaskModel>()

    var currentTasks: ArrayList<CurrentTaskModel>
        get() = ArrayList(tasks)
        private set(list) {
            tasks = list
            sort(tasks, true)
            ready()
        }

    override fun postInit() {}

    override fun attachRef() {
        repository.liveList.observeForever { recompute() }
        repeatableRepository.liveList.observeForever { recompute() }
        completedRepository.liveList.observeForever { recompute() }
        challengesRepository.liveList.observeForever { recompute() }
    }

    fun reload() {
        recompute()
    }

    private fun recompute() {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val newTasks = collectTasks(now, zone)
        val changed = taskSignature(newTasks) != taskSignature(tasks)
        currentTasks = newTasks
        if (changed) {
            observer.notify(UPDATE, tasks.firstOrNull() ?: CurrentTaskModel())
        }
    }

    private fun collectTasks(
        now: Instant,
        zone: ZoneId,
    ): ArrayList<CurrentTaskModel> {
        val today = now.atZone(zone).toLocalDate().toEpochDay()
        val persisted = database.currentTasksDao().getListIncludingDeleted()
        val completedKeys = database.completedTasksDao().getList().mapNotNull {
            occurrenceKey(it.sourceType, it.sourceId, it.occurrenceEpochDay)
        }.toHashSet()
        val occurrenceRows = HashMap<String, CurrentTaskModel>()
        for (row in persisted) {
            occurrenceKey(row.sourceType, row.sourceId, row.occurrenceEpochDay)
                ?.let { occurrenceRows[it] = row }
        }
        val result = ArrayList<CurrentTaskModel>()
        for (row in persisted) {
            if (!row.isDeleted && row.sourceType == null) result.add(row)
        }
        addRepeatableTasks(
            plans = database.repeatableTasksDao().getList().sortedBy { it.id },
            occurrenceRows = occurrenceRows,
            completedKeys = completedKeys,
            now = now,
            zone = zone,
            result = result,
        )
        addChallengeTasks(
            challenges = database.challengesDao().getList().sortedBy { it.id },
            occurrenceRows = occurrenceRows,
            completedKeys = completedKeys,
            today = today,
            result = result,
        )
        return result
    }

    private fun addRepeatableTasks(
        plans: List<RepeatableTaskModel>,
        occurrenceRows: Map<String, CurrentTaskModel>,
        completedKeys: Set<String>,
        now: Instant,
        zone: ZoneId,
        result: ArrayList<CurrentTaskModel>,
    ) {
        for (plan in plans) {
            val occurrence = plan.latestOccurrenceAtOrBefore(now, zone) ?: continue
            val task = resolveRepeatableTask(plan, occurrence, occurrenceRows, completedKeys, result)
            if (task != null) result.add(task)
        }
    }

    private fun resolveRepeatableTask(
        plan: RepeatableTaskModel,
        occurrence: Long,
        occurrenceRows: Map<String, CurrentTaskModel>,
        completedKeys: Set<String>,
        result: List<CurrentTaskModel>,
    ): CurrentTaskModel? {
        val key = occurrenceKey(CurrentTaskModel.SOURCE_REPEATABLE, plan.id, occurrence)
        val existing = key?.let { occurrenceRows[it] }
        val unavailable = key == null || key in completedKeys || existing?.isDeleted == true
        val blocked = plan.notCreateIfExists &&
            result.any { it.content == plan.content && it.skillId == plan.skillId }
        return when {
            unavailable -> null
            existing != null -> existing
            blocked -> null
            else -> plan.toDerivedTask(occurrence)
        }
    }

    private fun RepeatableTaskModel.toDerivedTask(occurrence: Long) = CurrentTaskModel(this).apply {
        id = derivedId(CurrentTaskModel.SOURCE_REPEATABLE, this@toDerivedTask.id)
        sourceType = CurrentTaskModel.SOURCE_REPEATABLE
        sourceId = this@toDerivedTask.id
        occurrenceEpochDay = occurrence
        notificationIds = ArrayList()
        isDeleted = false
    }

    private fun addChallengeTasks(
        challenges: List<ChallengeModel>,
        occurrenceRows: Map<String, CurrentTaskModel>,
        completedKeys: Set<String>,
        today: Long,
        result: ArrayList<CurrentTaskModel>,
    ) {
        for (challenge in challenges) {
            if (!challenge.isActive || challenge.currentDayStartEpochDay != today) continue
            challenge.tasks.orEmpty()
                .sortedBy { it.id }
                .filter { !it.isCompleted }
                .mapNotNull { it.toAvailableDerivedTask(today, occurrenceRows, completedKeys) }
                .forEach { result.add(it) }
        }
    }

    private fun ChallengeTaskModel.toAvailableDerivedTask(
        today: Long,
        occurrenceRows: Map<String, CurrentTaskModel>,
        completedKeys: Set<String>,
    ): CurrentTaskModel? {
        val key = occurrenceKey(CurrentTaskModel.SOURCE_CHALLENGE, id, today)
        val unavailable = key == null || key in completedKeys || occurrenceRows[key]?.isDeleted == true
        return if (unavailable) null else toDerivedTask(today)
    }

    private fun ChallengeTaskModel.toDerivedTask(today: Long) = CurrentTaskModel(currentTask).apply {
        id = derivedId(CurrentTaskModel.SOURCE_CHALLENGE, this@toDerivedTask.id)
        sourceType = CurrentTaskModel.SOURCE_CHALLENGE
        sourceId = this@toDerivedTask.id
        occurrenceEpochDay = today
        notificationIds = ArrayList(currentTask.notificationIds ?: emptyList())
        isDeleted = false
    }

    private fun occurrenceKey(
        sourceType: Int?,
        sourceId: Int?,
        occurrenceEpochDay: Long?,
    ): String? {
        if (sourceType == null || sourceId == null || occurrenceEpochDay == null) return null
        return "$sourceType:$sourceId:$occurrenceEpochDay"
    }

    private fun derivedId(
        sourceType: Int,
        sourceId: Int,
    ): Int = -(sourceId * 2 + sourceType)

    private fun taskSignature(list: List<CurrentTaskModel>): List<String> = list.map {
        "${it.id}|${it.sourceType}|${it.sourceId}|${it.occurrenceEpochDay}|" +
            "${it.content}|${it.difficulty}|${it.skillId}|${it.notificationIds}"
    }

    fun complete(
        task: CurrentTaskModel,
        callback: (Boolean) -> Unit = {},
    ) {
        App.runOnBackgroundThread {
            try {
                val completed = database.runInTransaction(
                    Callable {
                        if (task.id < 0) completeDerived(task) else completePersisted(task.id)
                    },
                )
                App.runOnMainThread { applyCompleteResult(task, completed, callback) }
            } catch (expected: Throwable) {
                App.runOnMainThread { throw IllegalStateException("Task completion failed", expected) }
            }
        }
    }

    private fun completeDerived(task: CurrentTaskModel): CurrentTaskModel? {
        val sourceType = task.sourceType
        val sourceId = task.sourceId
        val occurrence = task.occurrenceEpochDay
        val completedDao = database.completedTasksDao()
        val existing = if (sourceType != null && sourceId != null && occurrence != null) {
            completedDao.findByOccurrence(sourceType, sourceId, occurrence)
        } else {
            null
        }
        var valid = existing == null && sourceType != null && sourceId != null && occurrence != null
        var challenge: ChallengeModel? = null
        if (valid && sourceType == CurrentTaskModel.SOURCE_CHALLENGE) {
            challenge = findActiveChallenge(task)
            valid = challenge != null
        }
        if (!valid) return null
        if (challenge != null) {
            val challengeTask = challenge.tasks!!.first { it.id == task.sourceId }
            challengeTask.isCompleted = true
            database.challengesDao().update(challenge)
        }
        val completed = CompletedTaskModel(task)
        completed.id = statusRepository.nextIdInTransaction()
        completedDao.insert(completed)
        return task
    }

    private fun completePersisted(taskId: Int): CurrentTaskModel? {
        val currentDao = database.currentTasksDao()
        val current = currentDao.getById(taskId)
        val active = current?.takeIf { !it.isDeleted }
        val challenge = if (active?.sourceType == CurrentTaskModel.SOURCE_CHALLENGE) {
            findActiveChallenge(active)
        } else {
            null
        }
        val valid = active != null &&
            (active.sourceType != CurrentTaskModel.SOURCE_CHALLENGE || challenge != null)
        val completedTask = if (valid && currentDao.deleteActiveById(taskId) == 1) active else null
        if (completedTask != null) {
            val completed = CompletedTaskModel(completedTask)
            completed.id = statusRepository.nextIdInTransaction()
            database.completedTasksDao().insert(completed)
            if (challenge != null) {
                val challengeTask = challenge.tasks!!.first { it.id == completedTask.sourceId }
                challengeTask.isCompleted = true
                database.challengesDao().update(challenge)
            }
        }
        return completedTask
    }

    private fun findActiveChallenge(task: CurrentTaskModel): ChallengeModel? {
        val occurrence = task.occurrenceEpochDay ?: return null
        return database.challengesDao().getList().firstOrNull {
            it.isActive &&
                it.currentDayStartEpochDay == occurrence &&
                it.tasks!!.any { challengeTask ->
                    challengeTask.id == task.sourceId && !challengeTask.isCompleted
                }
        }
    }

    private fun applyCompleteResult(
        original: CurrentTaskModel,
        completedTask: CurrentTaskModel?,
        callback: (Boolean) -> Unit,
    ) {
        core.completedTasksLogic.reload()
        core.challengesLogic.reload()
        recompute()
        if (completedTask != null) {
            observer.notify(COMPLETE, completedTask)
            observer.notify(DELETE, completedTask)
            notifyChallengeTaskChanged(completedTask)
        } else {
            observer.notify(UPDATE, original)
        }
        callback(completedTask != null)
    }

    private fun notifyChallengeTaskChanged(task: CurrentTaskModel) {
        if (task.sourceType != CurrentTaskModel.SOURCE_CHALLENGE) return
        val challenge = core.challengesLogic.getChallenges().firstOrNull {
            it.tasks!!.any { challengeTask -> challengeTask.id == task.sourceId }
        } ?: return
        core.challengesLogic.observer.notify(ChallengesLogic.CHALLENGE_CHECK_DAY, challenge)
    }

    fun create(task: CompletedTaskModel) = create(CurrentTaskModel(task), true)

    fun create(task: RepeatableTaskModel) = create(CurrentTaskModel(task), true)

    fun create(
        task: CurrentTaskModel,
        newId: Boolean = true,
    ): CurrentTaskModel {
        database.runInTransaction {
            if (newId) task.id = statusRepository.nextIdInTransaction()
            task.sourceType = null
            task.sourceId = null
            task.occurrenceEpochDay = null
            task.isDeleted = false
            database.currentTasksDao().insert(task)
        }
        recompute()
        observer.notify(CREATE, task)
        return task
    }

    fun update(task: CurrentTaskModel): CurrentTaskModel {
        var updated: CurrentTaskModel? = null
        database.runInTransaction {
            updated = if (task.id < 0) updateDerived(task) else updatePersisted(task)
        }
        if (task.sourceType == CurrentTaskModel.SOURCE_CHALLENGE) core.challengesLogic.reload()
        recompute()
        val updatedTask = updated ?: return task
        observer.notify(UPDATE, updatedTask)
        return updatedTask
    }

    private fun updateDerived(task: CurrentTaskModel): CurrentTaskModel? = if (
        task.sourceType == CurrentTaskModel.SOURCE_CHALLENGE
    ) {
        updateDerivedChallenge(task)
    } else {
        val override = CurrentTaskModel(task)
        override.id = statusRepository.nextIdInTransaction()
        override.isDeleted = false
        database.currentTasksDao().insert(override)
        override
    }

    private fun updateDerivedChallenge(task: CurrentTaskModel): CurrentTaskModel? {
        val challenge = database.challengesDao().getList().firstOrNull {
            it.tasks!!.any { challengeTask -> challengeTask.id == task.sourceId }
        } ?: return null
        val challengeTask = challenge.tasks!!.first { it.id == task.sourceId }
        challengeTask.currentTask.content = task.content
        challengeTask.currentTask.difficulty = task.difficulty
        challengeTask.currentTask.skillId = task.skillId
        challengeTask.currentTask.notificationIds = task.notificationIds
        database.challengesDao().update(challenge)
        return task
    }

    private fun updatePersisted(task: CurrentTaskModel): CurrentTaskModel? {
        val fresh = database.currentTasksDao().getById(task.id)
        return if (fresh == null || fresh.isDeleted) {
            null
        } else {
            fresh.content = task.content
            fresh.difficulty = task.difficulty
            fresh.skillId = task.skillId
            fresh.notificationIds = task.notificationIds
            database.currentTasksDao().update(fresh)
            fresh
        }
    }

    fun delete(task: CurrentTaskModel): CurrentTaskModel {
        var deleted = task
        database.runInTransaction {
            deleted = if (task.id < 0) deleteDerived(task) else deletePersisted(task)
        }
        recompute()
        observer.notify(DELETE, deleted)
        return deleted
    }

    private fun deleteDerived(task: CurrentTaskModel): CurrentTaskModel {
        val sourceType = task.sourceType
        val sourceId = task.sourceId
        val occurrence = task.occurrenceEpochDay
        val existing = if (sourceType != null && sourceId != null && occurrence != null) {
            database.currentTasksDao().findByOccurrence(sourceType, sourceId, occurrence)
        } else {
            null
        }
        return if (existing != null) {
            existing.isDeleted = true
            database.currentTasksDao().update(existing)
            existing
        } else {
            val tombstone = CurrentTaskModel(task)
            tombstone.id = statusRepository.nextIdInTransaction()
            tombstone.isDeleted = true
            database.currentTasksDao().insert(tombstone)
            tombstone
        }
    }

    private fun deletePersisted(task: CurrentTaskModel): CurrentTaskModel {
        val fresh = database.currentTasksDao().getById(task.id)
        return if (fresh == null || fresh.isDeleted) {
            task
        } else {
            if (fresh.sourceType == null) {
                database.currentTasksDao().deleteActiveById(fresh.id)
            } else {
                fresh.isDeleted = true
                database.currentTasksDao().update(fresh)
            }
            fresh
        }
    }

    companion object {
        const val CREATE = 0
        const val UPDATE = 1
        const val DELETE = 2
        const val COMPLETE = 3
    }
}
