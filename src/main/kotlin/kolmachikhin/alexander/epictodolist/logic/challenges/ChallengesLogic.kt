package kolmachikhin.alexander.epictodolist.logic.challenges

import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.Model.Companion.isVoid
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeTaskModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengesRepository
import kolmachikhin.alexander.epictodolist.database.notifications.NotificationModel
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.Observer
import java.time.LocalDate
import java.util.concurrent.Callable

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
        database.runInTransaction {
            challenge.id = statusRepository.nextIdInTransaction()
            challenge.isActive = true
            challenge.currentDay = 0
            challenge.currentDayStartEpochDay = today
            challenge.tasks = prepareNewAttemptTasks(challenge.tasks!!)
            database.challengesDao().insert(challenge)
        }
        reload()
        core.currentTasksLogic.reload()
        observer.notify(CHALLENGE_CHECK_DAY, challenge)
        return challenge
    }

    fun update(challenge: ChallengeModel): ChallengeModel {
        validateChallenge(challenge)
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
                    task.isCompleted = original.isCompleted
                    task.currentTask.id = original.currentTask.id
                }
                stored.title = challenge.title
                stored.iconId = challenge.iconId
                stored.tasks = challenge.tasks
                database.challengesDao().update(stored)
                challenge.currentDay = stored.currentDay
                challenge.currentDayStartEpochDay = stored.currentDayStartEpochDay
                challenge.isActive = stored.isActive
            } else {
                database.challengesDao().update(challenge)
            }
        }
        reload()
        core.currentTasksLogic.reload()
        observer.notify(CHALLENGE_CHECK_DAY, challenge)
        return challenge
    }

    fun delete(challenge: ChallengeModel) {
        database.runInTransaction {
            database.challengesDao().deleteById(challenge.id)
        }
        reload()
        core.currentTasksLogic.reload()
        observer.notify(CHALLENGE_DELETED, challenge)
    }

    fun fail(challenge: ChallengeModel) {
        var changed = false
        database.runInTransaction {
            val fresh = database.challengesDao().getById(challenge.id)
            if (fresh != null && fresh.isActive) {
                fresh.isActive = false
                fresh.countFails++
                fresh.currentDayStartEpochDay = null
                resetCompleted(fresh)
                database.challengesDao().update(fresh)
                changed = true
            }
        }
        if (!changed) return
        reload()
        core.currentTasksLogic.reload()
        notifyChallenge(observer, CHALLENGE_FAILED, challenge)
    }

    fun restart(challenge: ChallengeModel) {
        val today = LocalDate.now().toEpochDay()
        var restarted = false
        database.runInTransaction {
            val fresh = database.challengesDao().getById(challenge.id)
            if (fresh != null) {
                fresh.isActive = true
                fresh.currentDay = 0
                fresh.currentDayStartEpochDay = today
                fresh.tasks = prepareNewAttemptTasks(fresh.tasks!!)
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
        core.currentTasksLogic.reload()
        observer.notify(CHALLENGE_CHECK_DAY, challenge)
    }

    fun check(callback: () -> Unit = {}) {
        App.runOnBackgroundThread {
            try {
                val today = LocalDate.now().toEpochDay()
                val events = database.runInTransaction(Callable { checkDays(database, today) })
                App.runOnMainThread {
                    reload()
                    core.currentTasksLogic.reload()
                    notifyEvents(events)
                    callback()
                }
            } catch (expected: Throwable) {
                App.runOnMainThread { throw IllegalStateException("Challenge check failed", expected) }
            }
        }
    }

    private fun checkDays(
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
                closePastDays(challenge, today, events)
            }
            dao.update(challenge)
        }
        return events
    }

    private fun closePastDays(
        challenge: ChallengeModel,
        today: Long,
        events: ArrayList<Pair<Int, ChallengeModel>>,
    ) {
        while (challenge.isActive && challenge.currentDayStartEpochDay!! < today) {
            if (challenge.tasks!!.all { it.isCompleted }) {
                completePastDay(challenge, events)
            } else {
                failPastDay(challenge, events)
            }
        }
    }

    private fun completePastDay(
        challenge: ChallengeModel,
        events: ArrayList<Pair<Int, ChallengeModel>>,
    ) {
        challenge.currentDay++
        challenge.currentDayStartEpochDay = challenge.currentDayStartEpochDay!! + 1
        resetCompleted(challenge)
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
        challenge: ChallengeModel,
        events: ArrayList<Pair<Int, ChallengeModel>>,
    ) {
        challenge.isActive = false
        challenge.currentDayStartEpochDay = null
        challenge.countFails++
        resetCompleted(challenge)
        events.add(CHALLENGE_FAILED to challenge)
    }

    private fun notifyEvents(events: List<Pair<Int, ChallengeModel>>) {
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

    private fun validateChallenge(challenge: ChallengeModel) {
        require(challenge.needDays > 0 && !challenge.tasks.isNullOrEmpty()) {
            getString(R.string.challenge_validation_error)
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
