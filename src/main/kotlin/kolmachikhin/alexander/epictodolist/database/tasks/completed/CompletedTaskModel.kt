package kolmachikhin.alexander.epictodolist.database.tasks.completed

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import kolmachikhin.alexander.epictodolist.database.tasks.TaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.util.time.TimeMaster

@Entity(
    tableName = "completed_tasks",
    indices = [
        Index(
            value = ["sourceType", "sourceId", "occurrenceEpochDay"],
            unique = true,
        ),
    ],
)
class CompletedTaskModel : TaskModel {

    var completionDate: Long = -1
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
        completionDate: Long,
        isDeleted: Boolean,
    ) : super(
        id,
        content,
        difficulty,
        skillId,
    ) {
        this.completionDate = completionDate
        this.isDeleted = isDeleted
    }

    @Ignore
    constructor(
        id: Int,
        content: String,
        difficulty: Int,
        skillId: Int,
        completionDate: Long,
    ) : super(id, content, difficulty, skillId) {
        this.completionDate = completionDate
    }

    @Ignore
    constructor(task: CurrentTaskModel) : super(task) {
        completionDate = TimeMaster.currentTimeInMillis
        sourceType = task.sourceType
        sourceId = task.sourceId
        occurrenceEpochDay = task.occurrenceEpochDay
    }

    constructor()

    fun completionYear(): Int {
        val timeMaster = TimeMaster()
        timeMaster.timeInMillis = completionDate
        return timeMaster.year
    }

    fun completionMonth(): Int {
        val timeMaster = TimeMaster()
        timeMaster.timeInMillis = completionDate
        return timeMaster.month
    }

    fun completionDay(): Int {
        val timeMaster = TimeMaster()
        timeMaster.timeInMillis = completionDate
        return timeMaster.day
    }

    fun completionDateInString(): String {
        val timeMaster = TimeMaster()
        timeMaster.timeInMillis = completionDate
        return timeMaster.timeDateText
    }
}
