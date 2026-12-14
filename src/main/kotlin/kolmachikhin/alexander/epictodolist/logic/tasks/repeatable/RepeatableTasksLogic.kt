package kolmachikhin.alexander.epictodolist.logic.tasks.repeatable

import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTasksRepository
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.Observer
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Callable

class RepeatableTasksLogic(core: Core) : Logic(core) {

    private val repository by lazy { RepeatableTasksRepository.getInstance(context) }
    private val database by lazy { AppDatabase.getInstance(context) }
    private val statusRepository by lazy { StatusRepository.getInstance(context) }
    private var tasks = ArrayList<RepeatableTaskModel>()
    val observer = Observer<RepeatableTaskModel>()

    var repeatableTasks: ArrayList<RepeatableTaskModel>
        get() = ArrayList(tasks)
        set(list) {
            tasks = list
            sort(tasks, true)
            ready()
        }

    override fun postInit() {}

    override fun attachRef() {
        repository.liveList.observeForever { list ->
            repeatableTasks = list
        }
    }

    fun reload() {
        repeatableTasks = ArrayList(database.repeatableTasksDao().getList())
    }

    fun findById(id: Int) = findModel(tasks, id) ?: RepeatableTaskModel()

    fun create(task: RepeatableTaskModel): RepeatableTaskModel {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        task.nextOccurrenceEpochDay = task.firstOccurrenceAfter(now, zone)
        database.runInTransaction {
            task.id = statusRepository.nextIdInTransaction()
            database.repeatableTasksDao().insert(task)
        }
        reload()
        observer.notify(CREATE, task)
        MainActivity.rescheduleReconcileTimer()
        return task
    }

    fun update(task: RepeatableTaskModel): RepeatableTaskModel {
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        database.runInTransaction {
            val stored = database.repeatableTasksDao().getById(task.id)
            val scheduleChanged =
                stored == null ||
                    stored.copyDays != task.copyDays ||
                    stored.copyTime != task.copyTime
            if (scheduleChanged) {
                task.nextOccurrenceEpochDay = task.firstOccurrenceAfter(now, zone)
            } else {
                task.nextOccurrenceEpochDay = stored!!.nextOccurrenceEpochDay
            }
            database.repeatableTasksDao().update(task)
        }
        reload()
        observer.notify(UPDATE, task)
        MainActivity.rescheduleReconcileTimer()
        return task
    }

    fun delete(task: RepeatableTaskModel): RepeatableTaskModel {
        database.runInTransaction {
            database.repeatableTasksDao().deleteById(task.id)
        }
        reload()
        observer.notify(DELETE, task)
        MainActivity.rescheduleReconcileTimer()
        return task
    }

    fun reconcile(
        now: Instant,
        zone: ZoneId,
    ): ArrayList<CurrentTaskModel> = database.runInTransaction(
        Callable { reconcileSession(database, now, zone) },
    )

    fun reconcileSession(
        database: AppDatabase,
        now: Instant,
        zone: ZoneId,
    ): ArrayList<CurrentTaskModel> {
        val created = ArrayList<CurrentTaskModel>()
        val rules = database.repeatableTasksDao().getList().sortedBy { it.id }
        for (rule in rules) processRule(database, rule, now, zone, created)
        return created
    }

    private fun processRule(
        database: AppDatabase,
        rule: RepeatableTaskModel,
        now: Instant,
        zone: ZoneId,
        created: ArrayList<CurrentTaskModel>,
    ) {
        val cursor = rule.nextOccurrenceEpochDay
        val latest = rule.latestOccurrenceAtOrBefore(now, zone)
        if (cursor == null || latest == null || latest < cursor) return
        val currentDao = database.currentTasksDao()
        val completedDao = database.completedTasksDao()
        val sourceId = rule.id
        val exists =
            currentDao.findByOccurrence(
                CurrentTaskModel.SOURCE_REPEATABLE,
                sourceId,
                latest,
            ) != null ||
                completedDao.findByOccurrence(
                    CurrentTaskModel.SOURCE_REPEATABLE,
                    sourceId,
                    latest,
                ) != null
        val blocked = rule.notCreateIfExists && currentDao.hasActiveTask(rule.content, rule.skillId)
        if (!exists && !blocked) {
            val currentTask = CurrentTaskModel(rule)
            currentTask.id = statusRepository.nextIdInTransaction()
            currentTask.sourceType = CurrentTaskModel.SOURCE_REPEATABLE
            currentTask.sourceId = sourceId
            currentTask.occurrenceEpochDay = latest
            currentTask.isDeleted = false
            currentDao.insert(currentTask)
            created.add(currentTask)
        }
        rule.nextOccurrenceEpochDay = rule.nextOccurrenceAfter(latest)
        database.repeatableTasksDao().update(rule)
    }

    fun getNextDateCreate(task: RepeatableTaskModel): Long {
        val epochDay = task.nextOccurrenceEpochDay ?: return -1
        return task.dueAt(epochDay, ZoneId.systemDefault()).toEpochMilli()
    }

    companion object {
        const val CREATE = 0
        const val UPDATE = 1
        const val DELETE = 2
    }
}
