package kolmachikhin.alexander.epictodolist.logic.challenges

import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.Model.Companion.isVoid
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeTaskModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengesRepository
import kolmachikhin.alexander.epictodolist.database.notifications.NotificationModel
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.Observer
import java.time.LocalDate

class ChallengesLogic(core: Core) : Logic(core) {

    private var challenges = ArrayList<ChallengeModel>()
    private val repository by lazy { ChallengesRepository.getInstance(context) }
    private val database by lazy { AppDatabase.getInstance(context) }
    private val statusRepository by lazy { StatusRepository.getInstance(context) }
    val observer = Observer<ChallengeModel>()

    fun getChallenges() = ArrayList(challenges)

    val activeChallenges: ArrayList<ChallengeModel>
        get() {
            val list = ArrayList<ChallengeModel>()
            for (challenge in challenges) {
                if (challenge.isActive) list.add(challenge)
            }
            return list
        }

    private fun setChallenges(list: ArrayList<ChallengeModel>) {
        challenges = list
        sort(challenges, true)
        ready()
    }

    fun reload() {
        setChallenges(ArrayList(database.challengesDao().getList()))
    }

    override fun postInit() {}

    fun findById(id: Int) = findModel(challenges, id) ?: ChallengeModel()

    override fun attachRef() {
        repository.liveList.observeForever { list ->
            setChallenges(list)
        }
    }

    fun create(challenge: ChallengeModel): ChallengeModel {
        validateChallenge(challenge)
        val today = LocalDate.now().toEpochDay()
        val before = core.currentTasksLogic.currentTasks
        database.runInTransaction {
            challenge.id = statusRepository.nextIdInTransaction()
            challenge.isActive = true
            challenge.currentDay = 0
            challenge.currentDayStartEpochDay = today
            challenge.tasks = prepareNewAttemptTasks(challenge.tasks!!)
            database.challengesDao().insert(challenge)
            materializeToday(database, challenge, today)
            database.challengesDao().update(challenge)
        }
        reload()
        core.currentTasksLogic.syncAfterExternalMutation(before)
        observer.notify(CHALLENGE_CHECK_DAY, challenge)
        return challenge
    }

    fun update(challenge: ChallengeModel): ChallengeModel {
        validateChallenge(challenge)
        val before = core.currentTasksLogic.currentTasks
        database.runInTransaction {
            val stored = database.challengesDao().getById(challenge.id) ?: challenge
            if (stored.isActive && !isVoid(stored)) {
                val storedTasks = stored.tasks!!.associateBy { it.id }
                if (challenge.needDays != stored.needDays || challenge.tasks!!.size != stored.tasks!!.size) {
                    throw IllegalArgumentException("Active challenge structure cannot be changed")
                }
                for (task in challenge.tasks!!) {
                    val original = storedTasks[task.id]
                        ?: throw IllegalArgumentException("Active challenge task cannot be changed")
                    val originalTaskId = original.currentTask.id
                    original.currentTask = task.currentTask
                    task.isCompleted = original.isCompleted
                    task.currentTask.id = originalTaskId
                }
                stored.title = challenge.title
                stored.iconId = challenge.iconId
                stored.tasks = challenge.tasks
                stampCurrentTaskTemplates(database, stored)
                database.challengesDao().update(stored)
                challenge.currentDay = stored.currentDay
                challenge.currentDayStartEpochDay = stored.currentDayStartEpochDay
                challenge.isActive = stored.isActive
                syncActiveTasks(database, stored)
            } else {
                database.challengesDao().update(challenge)
            }
        }
        reload()
        core.currentTasksLogic.syncAfterExternalMutation(before, forceUpdate = true)
        observer.notify(CHALLENGE_CHECK_DAY, challenge)
        return challenge
    }

    fun delete(challenge: ChallengeModel) {
        val before = core.currentTasksLogic.currentTasks
        database.runInTransaction {
            deleteCurrentTasks(database, database.challengesDao().getById(challenge.id) ?: challenge)
            database.challengesDao().deleteById(challenge.id)
        }
        reload()
        core.currentTasksLogic.syncAfterExternalMutation(before)
        observer.notify(CHALLENGE_DELETED, challenge)
    }

    fun fail(challenge: ChallengeModel) {
        val before = core.currentTasksLogic.currentTasks
        var changed = false
        database.runInTransaction {
            val fresh = database.challengesDao().getById(challenge.id)
            if (fresh != null && fresh.isActive) {
                fresh.isActive = false
                fresh.countFails++
                fresh.currentDayStartEpochDay = null
                resetCompleted(fresh)
                deleteCurrentTasks(database, fresh)
                database.challengesDao().update(fresh)
                changed = true
            }
        }
        if (!changed) return
        reload()
        core.currentTasksLogic.syncAfterExternalMutation(before)
        notifyChallenge(observer, CHALLENGE_FAILED, challenge)
    }

    fun restart(challenge: ChallengeModel) {
        val today = LocalDate.now().toEpochDay()
        val before = core.currentTasksLogic.currentTasks
        var restarted = false
        database.runInTransaction {
            val fresh = database.challengesDao().getById(challenge.id)
            if (fresh != null) {
                deleteCurrentTasks(database, fresh)
                fresh.isActive = true
                fresh.currentDay = 0
                fresh.currentDayStartEpochDay = today
                fresh.tasks = prepareNewAttemptTasks(fresh.tasks!!)
                database.challengesDao().update(fresh)
                materializeToday(database, fresh, today)
                database.challengesDao().update(fresh)
                challenge.tasks = fresh.tasks
                challenge.currentDay = fresh.currentDay
                challenge.currentDayStartEpochDay = fresh.currentDayStartEpochDay
                challenge.isActive = fresh.isActive
                restarted = true
            }
        }
        if (!restarted) return
        reload()
        core.currentTasksLogic.syncAfterExternalMutation(before)
        observer.notify(CHALLENGE_CHECK_DAY, challenge)
    }

    fun reconcileSession(
        database: AppDatabase,
        today: Long,
    ): ArrayList<Pair<Int, ChallengeModel>> {
        val events = ArrayList<Pair<Int, ChallengeModel>>()
        val dao = database.challengesDao()
        for (challenge in dao.getList().sortedBy { it.id }) {
            if (challenge.isActive) {
                if (challenge.currentDayStartEpochDay == null) {
                    challenge.currentDayStartEpochDay = today
                }
                closePastDays(database, challenge, today, events)
                if (challenge.isActive && challenge.currentDayStartEpochDay == today) {
                    materializeToday(database, challenge, today)
                }
            }
            dao.update(challenge)
        }
        return events
    }

    private fun closePastDays(
        database: AppDatabase,
        challenge: ChallengeModel,
        today: Long,
        events: ArrayList<Pair<Int, ChallengeModel>>,
    ) {
        while (challenge.isActive && challenge.currentDayStartEpochDay!! < today) {
            if (challenge.tasks!!.all { it.isCompleted }) {
                completePastDay(database, challenge, events)
            } else {
                failPastDay(database, challenge, events)
            }
        }
    }

    private fun completePastDay(
        database: AppDatabase,
        challenge: ChallengeModel,
        events: ArrayList<Pair<Int, ChallengeModel>>,
    ) {
        challenge.currentDay++
        challenge.currentDayStartEpochDay = challenge.currentDayStartEpochDay!! + 1
        resetCompleted(challenge)
        deleteCurrentTasks(database, challenge)
        if (challenge.currentDay >= challenge.needDays) {
            challenge.isActive = false
            challenge.currentDayStartEpochDay = null
            challenge.countCompletes++
            events.add(CHALLENGE_COMPLETED to challenge)
        } else {
            events.add(CHALLENGE_DAY_COMPLETED to challenge)
        }
    }

    private fun failPastDay(
        database: AppDatabase,
        challenge: ChallengeModel,
        events: ArrayList<Pair<Int, ChallengeModel>>,
    ) {
        challenge.isActive = false
        challenge.currentDayStartEpochDay = null
        challenge.countFails++
        resetCompleted(challenge)
        deleteCurrentTasks(database, challenge)
        events.add(CHALLENGE_FAILED to challenge)
    }

    fun notifyEvents(events: List<Pair<Int, ChallengeModel>>) {
        for ((event, challenge) in events) {
            notifyChallenge(observer, event, challenge)
        }
    }

    private fun notifyChallenge(
        observer: Observer<ChallengeModel>,
        event: Int,
        challenge: ChallengeModel,
    ) {
        observer.notify(event, challenge)
        val message = when (event) {
            CHALLENGE_DAY_COMPLETED -> R.string.the_day_is_completed_successfully
            CHALLENGE_COMPLETED -> R.string.challenge_completed_successfully
            CHALLENGE_FAILED -> R.string.the_challenge_is_a_failure
            else -> return
        }
        core.notificationsLogic.sendNotification(
            NotificationModel(
                challenge.id,
                challenge.title ?: "",
                getString(message),
                0,
            ),
        )
    }

    private fun prepareNewAttemptTasks(tasks: ArrayList<ChallengeTaskModel>): ArrayList<ChallengeTaskModel> {
        val newTasks = ArrayList<ChallengeTaskModel>()
        for (task in tasks) {
            task.id = statusRepository.nextIdInTransaction()
            task.isCompleted = false
            task.currentTask.id = -1
            newTasks.add(task)
        }
        return newTasks
    }

    private fun resetCompleted(challenge: ChallengeModel) {
        for (task in challenge.tasks!!) task.isCompleted = false
    }

    private fun materializeToday(
        database: AppDatabase,
        challenge: ChallengeModel,
        today: Long,
    ) {
        if (!challenge.isActive || challenge.currentDayStartEpochDay != today) return
        for (task in challenge.tasks!!) {
            if (!task.isCompleted) materializeTask(database, task, today)
        }
        val completedIds = challenge.tasks!!.filter { it.isCompleted }.map { it.id }
        if (completedIds.isNotEmpty()) {
            database.currentTasksDao().deleteBySources(
                CurrentTaskModel.SOURCE_CHALLENGE,
                completedIds,
            )
        }
        stampCurrentTaskTemplates(database, challenge)
    }

    private fun materializeTask(
        database: AppDatabase,
        task: ChallengeTaskModel,
        today: Long,
    ) {
        val currentDao = database.currentTasksDao()
        val completedDao = database.completedTasksDao()
        val exists =
            currentDao.findByOccurrence(CurrentTaskModel.SOURCE_CHALLENGE, task.id, today) != null ||
                completedDao.findByOccurrence(CurrentTaskModel.SOURCE_CHALLENGE, task.id, today) != null
        if (exists) return
        val currentTask = CurrentTaskModel(task.currentTask)
        currentTask.id = statusRepository.nextIdInTransaction()
        currentTask.sourceType = CurrentTaskModel.SOURCE_CHALLENGE
        currentTask.sourceId = task.id
        currentTask.occurrenceEpochDay = today
        currentTask.isDeleted = false
        currentTask.notificationIds = ArrayList()
        currentDao.insert(currentTask)
    }

    private fun validateChallenge(challenge: ChallengeModel) {
        require(challenge.needDays > 0 && !challenge.tasks.isNullOrEmpty()) {
            getString(R.string.challenge_validation_error)
        }
    }

    private fun stampCurrentTaskTemplates(
        database: AppDatabase,
        challenge: ChallengeModel,
    ) {
        val active = database.currentTasksDao().getActiveList()
        for (task in challenge.tasks!!) {
            val current = active.firstOrNull {
                it.sourceType == CurrentTaskModel.SOURCE_CHALLENGE && it.sourceId == task.id
            } ?: continue
            task.currentTask.id = current.id
        }
    }

    private fun syncActiveTasks(
        database: AppDatabase,
        challenge: ChallengeModel,
    ) {
        val currentDao = database.currentTasksDao()
        val active = currentDao.getActiveList()
        for (task in challenge.tasks!!) {
            val current = active.firstOrNull {
                it.sourceType == CurrentTaskModel.SOURCE_CHALLENGE && it.sourceId == task.id
            } ?: continue
            current.content = task.currentTask.content
            current.difficulty = task.currentTask.difficulty
            current.skillId = task.currentTask.skillId
            currentDao.update(current)
            task.currentTask.id = current.id
        }
    }

    private fun deleteCurrentTasks(
        database: AppDatabase,
        challenge: ChallengeModel,
    ) {
        val ids = challenge.tasks?.map { it.id }?.filter { it != -1 } ?: emptyList()
        if (ids.isNotEmpty()) {
            database.currentTasksDao().deleteBySources(CurrentTaskModel.SOURCE_CHALLENGE, ids)
        }
    }

    companion object {
        const val CHALLENGE_CHECK_DAY = 0
        const val CHALLENGE_DAY_COMPLETED = 1
        const val CHALLENGE_COMPLETED = 2
        const val CHALLENGE_FAILED = 3
        const val CHALLENGE_DELETED = 4
    }
}
