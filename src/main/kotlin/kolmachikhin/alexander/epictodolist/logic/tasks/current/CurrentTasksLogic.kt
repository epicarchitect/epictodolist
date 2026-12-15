package kolmachikhin.alexander.epictodolist.logic.tasks.current

import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeModel
import kolmachikhin.alexander.epictodolist.database.notifications.NotificationModel
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.database.tasks.completed.CompletedTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTasksRepository
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.Observer
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Callable

internal data class ReconcileResult(
    val challengeEvents: ArrayList<Pair<Int, ChallengeModel>>,
    val createdRepeatables: ArrayList<CurrentTaskModel>,
    val beforeCurrent: List<CurrentTaskModel>,
    val afterCurrent: List<CurrentTaskModel>,
)

internal data class TaskCompleteResult(
    val completedTask: CurrentTaskModel?,
    val challengeEvents: ArrayList<Pair<Int, ChallengeModel>>,
    val beforeCurrent: List<CurrentTaskModel>,
    val afterCurrent: List<CurrentTaskModel>,
)

class CurrentTasksLogic(core: Core) : Logic(core) {

    private val repository by lazy { CurrentTasksRepository.getInstance(context) }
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
        repository.liveList.observeForever { list ->
            currentTasks = list
        }
    }

    fun reload() {
        currentTasks = ArrayList(database.currentTasksDao().getActiveList())
    }

    fun reconcile(callback: () -> Unit = {}) {
        App.runOnBackgroundThread {
            try {
                val result = reconcileData()
                App.runOnMainThread {
                    applyReconcileResult(result)
                    callback()
                }
            } catch (expected: Throwable) {
                App.runOnMainThread { throw IllegalStateException("Task reconcile failed", expected) }
            }
        }
    }

    internal fun reconcileData(
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): ReconcileResult {
        val today = now.atZone(zone).toLocalDate().toEpochDay()
        return database.runInTransaction(
            Callable {
                val before = database.currentTasksDao().getActiveList()
                val challengeEvents = core.challengesLogic.reconcileSession(database, today)
                val created = core.repeatableTasksLogic.reconcileSession(database, now, zone)
                val after = database.currentTasksDao().getActiveList()
                ReconcileResult(challengeEvents, created, before, after)
            },
        )
    }

    internal fun applyReconcileResult(result: ReconcileResult) {
        reload()
        core.challengesLogic.reload()
        core.repeatableTasksLogic.reload()
        val beforeIds = result.beforeCurrent.mapTo(HashSet()) { it.id }
        val afterIds = result.afterCurrent.mapTo(HashSet()) { it.id }
        for (task in result.beforeCurrent) {
            if (task.id !in afterIds) observer.notify(DELETE, task)
        }
        for (task in result.afterCurrent) {
            if (task.id !in beforeIds) observer.notify(CREATE, task)
        }
        if (core.settingsLogic.getSettings().showNewTaskNotification) {
            for (task in result.createdRepeatables) {
                core.notificationsLogic.sendNotification(
                    NotificationModel(
                        task.id,
                        getString(R.string.new_task),
                        task.content ?: "",
                        0,
                    ),
                )
            }
        }
        core.repeatableTasksLogic.repeatableTasks.firstOrNull()?.let { rule ->
            core.repeatableTasksLogic.observer.notify(
                kolmachikhin.alexander.epictodolist.logic.tasks.repeatable.RepeatableTasksLogic.UPDATE,
                rule,
            )
        }
        core.challengesLogic.notifyEvents(result.challengeEvents)
    }

    fun complete(
        task: CurrentTaskModel,
        callback: (Boolean) -> Unit = {},
    ) {
        val today = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        App.runOnBackgroundThread {
            try {
                val result = completeInTransaction(task.id, today)
                App.runOnMainThread { applyCompleteResult(task, result, callback) }
            } catch (expected: Throwable) {
                App.runOnMainThread { throw IllegalStateException("Task completion failed", expected) }
            }
        }
    }

    private fun completeInTransaction(
        taskId: Int,
        today: Long,
    ): TaskCompleteResult {
        var completedTask: CurrentTaskModel? = null
        var challengeEvents = ArrayList<Pair<Int, ChallengeModel>>()
        var before = emptyList<CurrentTaskModel>()
        var after = emptyList<CurrentTaskModel>()
        database.runInTransaction {
            val currentDao = database.currentTasksDao()
            before = currentDao.getActiveList()
            val candidate = currentDao.getById(taskId)
            if (candidate?.sourceType == CurrentTaskModel.SOURCE_CHALLENGE) {
                challengeEvents = core.challengesLogic.reconcileSession(database, today)
            }
            val current = currentDao.getById(taskId)
            completedTask = tryComplete(current, today)
            after = currentDao.getActiveList()
        }
        return TaskCompleteResult(completedTask, challengeEvents, before, after)
    }

    private fun tryComplete(
        current: CurrentTaskModel?,
        today: Long,
    ): CurrentTaskModel? {
        if (current == null || current.isDeleted) return null
        val challenge =
            if (current.sourceType == CurrentTaskModel.SOURCE_CHALLENGE) {
                findActiveChallenge(current, today)
            } else {
                null
            }
        val validChallenge =
            current.sourceType != CurrentTaskModel.SOURCE_CHALLENGE || challenge != null
        val deleted = validChallenge && database.currentTasksDao().deleteActiveById(current.id) == 1
        return if (!deleted) {
            null
        } else {
            val completed = CompletedTaskModel(current)
            completed.id = statusRepository.nextIdInTransaction()
            database.completedTasksDao().insert(completed)
            if (challenge != null) {
                val challengeTask = challenge.tasks!!.first { it.id == current.sourceId }
                challengeTask.isCompleted = true
                database.challengesDao().update(challenge)
            }
            current
        }
    }

    private fun findActiveChallenge(
        current: CurrentTaskModel,
        today: Long,
    ): ChallengeModel? = database.challengesDao().getList().firstOrNull {
        it.isActive &&
            it.currentDayStartEpochDay == today &&
            current.occurrenceEpochDay == it.currentDayStartEpochDay &&
            it.tasks!!.any { task -> task.id == current.sourceId && !task.isCompleted }
    }

    private fun applyCompleteResult(
        original: CurrentTaskModel,
        result: TaskCompleteResult,
        callback: (Boolean) -> Unit,
    ) {
        reload()
        core.completedTasksLogic.reload()
        core.challengesLogic.reload()
        val beforeIds = result.beforeCurrent.mapTo(HashSet()) { it.id }
        val afterIds = result.afterCurrent.mapTo(HashSet()) { it.id }
        for (task in result.beforeCurrent) {
            if (task.id !in afterIds && task.id != result.completedTask?.id) {
                observer.notify(DELETE, task)
            }
        }
        val currentTask = result.completedTask
        if (currentTask != null) {
            observer.notify(COMPLETE, currentTask)
            observer.notify(DELETE, currentTask)
            notifyChallengeTaskChanged(currentTask)
        } else if (beforeIds == afterIds) {
            observer.notify(UPDATE, original)
        }
        for (task in result.afterCurrent) {
            if (task.id !in beforeIds) observer.notify(CREATE, task)
        }
        core.challengesLogic.notifyEvents(result.challengeEvents)
        callback(currentTask != null)
    }

    private fun notifyChallengeTaskChanged(task: CurrentTaskModel) {
        if (task.sourceType != CurrentTaskModel.SOURCE_CHALLENGE) return
        val challenge = core.challengesLogic.getChallenges().firstOrNull {
            it.tasks!!.any { challengeTask -> challengeTask.id == task.sourceId }
        } ?: return
        core.challengesLogic.observer.notify(
            kolmachikhin.alexander.epictodolist.logic.challenges.ChallengesLogic.CHALLENGE_CHECK_DAY,
            challenge,
        )
    }

    fun syncAfterExternalMutation(
        before: List<CurrentTaskModel>,
        forceUpdate: Boolean = false,
    ) {
        reload()
        val beforeIds = before.mapTo(HashSet()) { it.id }
        val afterIds = tasks.mapTo(HashSet()) { it.id }
        for (task in before) {
            if (task.id !in afterIds) observer.notify(DELETE, task)
        }
        for (task in tasks) {
            if (task.id !in beforeIds) observer.notify(CREATE, task)
        }
        if (forceUpdate && tasks.isNotEmpty()) {
            observer.notify(UPDATE, tasks.first())
        }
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
        reload()
        observer.notify(CREATE, task)
        return task
    }

    fun update(task: CurrentTaskModel): CurrentTaskModel {
        var updated: CurrentTaskModel? = null
        database.runInTransaction {
            val fresh = database.currentTasksDao().getById(task.id)
            if (fresh == null || fresh.isDeleted) return@runInTransaction
            fresh.content = task.content
            fresh.difficulty = task.difficulty
            fresh.skillId = task.skillId
            fresh.notificationIds = task.notificationIds
            database.currentTasksDao().update(fresh)
            updated = fresh
        }
        reload()
        val updatedTask = updated ?: return task
        observer.notify(UPDATE, updatedTask)
        return updatedTask
    }

    fun delete(task: CurrentTaskModel): CurrentTaskModel {
        var deleted = task
        database.runInTransaction {
            val fresh = database.currentTasksDao().getById(task.id) ?: return@runInTransaction
            if (fresh.isDeleted) return@runInTransaction
            if (fresh.sourceType == null) {
                database.currentTasksDao().deleteActiveById(fresh.id)
            } else {
                fresh.isDeleted = true
                database.currentTasksDao().update(fresh)
            }
            deleted = fresh
        }
        reload()
        observer.notify(DELETE, deleted)
        return deleted
    }

    companion object {
        const val CREATE = 0
        const val UPDATE = 1
        const val DELETE = 2
        const val COMPLETE = 3
    }
}
