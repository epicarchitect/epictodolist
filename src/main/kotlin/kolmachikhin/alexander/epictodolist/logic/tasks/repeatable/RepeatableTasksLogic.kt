package kolmachikhin.alexander.epictodolist.logic.tasks.repeatable

import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTasksRepository
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.logic.Observer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
        val zone = ZoneId.systemDefault()
        task.startEpochDay = LocalDate.now(zone).toEpochDay()
        database.runInTransaction {
            task.id = statusRepository.nextIdInTransaction()
            database.repeatableTasksDao().insert(task)
        }
        reload()
        core.currentTasksLogic.reload()
        observer.notify(CREATE, task)
        return task
    }

    fun update(task: RepeatableTaskModel): RepeatableTaskModel {
        val zone = ZoneId.systemDefault()
        var changed = false
        database.runInTransaction {
            val stored = database.repeatableTasksDao().getById(task.id)
            if (stored != null) {
                val scheduleChanged =
                    stored.frequency != task.frequency ||
                        stored.copyTime != task.copyTime
                if (scheduleChanged) {
                    task.startEpochDay = LocalDate.now(zone).toEpochDay()
                } else {
                    task.startEpochDay = stored.startEpochDay
                }
                changed = database.repeatableTasksDao().update(task) == 1
            }
        }
        if (!changed) return task
        reload()
        core.currentTasksLogic.reload()
        observer.notify(UPDATE, task)
        return task
    }

    fun delete(task: RepeatableTaskModel): RepeatableTaskModel {
        database.runInTransaction {
            database.repeatableTasksDao().deleteById(task.id)
        }
        reload()
        core.currentTasksLogic.reload()
        observer.notify(DELETE, task)
        return task
    }

    fun getNextDateCreate(task: RepeatableTaskModel): Long {
        val zone = ZoneId.systemDefault()
        val epochDay = task.firstOccurrenceAfter(Instant.now(), zone) ?: return -1
        return task.dueAt(epochDay, zone).toEpochMilli()
    }

    companion object {
        const val CREATE = 0
        const val UPDATE = 1
        const val DELETE = 2
    }
}
