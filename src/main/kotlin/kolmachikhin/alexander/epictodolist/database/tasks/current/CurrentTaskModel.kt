package kolmachikhin.alexander.epictodolist.database.tasks.current

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import kolmachikhin.alexander.epictodolist.database.tasks.TaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.completed.CompletedTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel

@Entity(
    tableName = "current_tasks",
    indices = [
        Index(
            value = ["sourceType", "sourceId", "occurrenceEpochDay"],
            unique = true,
        ),
    ],
)
class CurrentTaskModel : TaskModel {

    var notificationIds: ArrayList<Int>? = ArrayList()

    @ColumnInfo(defaultValue = "0")
    var isDeleted = false
    var sourceType: Int? = null
    var sourceId: Int? = null
    var occurrenceEpochDay: Long? = null

    @Ignore
    constructor(
        id: Int,
        content: String,
        difficulty: Int,
        skillId: Int,
        notificationIds: ArrayList<Int>,
    ) : super(id, content, difficulty, skillId) {
        this.notificationIds = notificationIds
    }

    @Ignore
    constructor(task: RepeatableTaskModel) : super(task)

    @Ignore
    constructor(task: CompletedTaskModel) : super(task)

    @Ignore
    constructor(task: CurrentTaskModel) : super(task) {
        notificationIds = ArrayList(task.notificationIds ?: emptyList())
        isDeleted = task.isDeleted
        sourceType = task.sourceType
        sourceId = task.sourceId
        occurrenceEpochDay = task.occurrenceEpochDay
    }

    constructor()

    companion object {
        const val SOURCE_REPEATABLE = 1
        const val SOURCE_CHALLENGE = 2
    }
}
