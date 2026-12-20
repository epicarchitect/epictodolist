package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import androidx.room.Entity
import androidx.room.Ignore
import kolmachikhin.alexander.epictodolist.database.tasks.TaskModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Entity(tableName = "repeatable_tasks")
class RepeatableTaskModel : TaskModel {

    var frequency: RecurrenceFrequency? = null
    var copyTime: Long = 0
    var notCreateIfExists = true
    var startEpochDay: Long? = null

    @Ignore
    constructor(
        id: Int,
        content: String,
        difficulty: Int,
        skillId: Int,
        frequency: RecurrenceFrequency?,
        copyTime: Long,
        notCreateIfExists: Boolean,
    ) : super(id, content, difficulty, skillId) {
        this.frequency = frequency
        this.copyTime = copyTime
        this.notCreateIfExists = notCreateIfExists
    }

    @Ignore
    constructor(task: TaskModel) : super(task)

    constructor()

    fun copyHour() = (copyTime / 1000 / 60 / 60).toInt()

    fun copyMinute() = (copyTime / 1000 / 60 % 60).toInt()

    fun dueAt(
        epochDay: Long,
        zone: ZoneId,
    ): Instant {
        val date = LocalDate.ofEpochDay(epochDay)
        val time = LocalTime.of(copyHour(), copyMinute())
        return date.atTime(time).atZone(zone).toInstant()
    }

    fun latestOccurrenceAtOrBefore(
        now: Instant,
        zone: ZoneId,
    ): Long? {
        val startDay = startEpochDay
        val recurrence = frequency
        val date = if (startDay == null || recurrence == null) {
            null
        } else {
            val startDate = LocalDate.ofEpochDay(startDay)
            val today = now.atZone(zone).toLocalDate()
            if (today < startDate) {
                null
            } else {
                recurrence.previousOccurrenceOnOrBefore(today, startDate)
            }
        }
        return date?.toEpochDay()
    }

    fun firstOccurrenceAfter(
        now: Instant,
        zone: ZoneId,
    ): Long? {
        val startDay = startEpochDay
        val recurrence = frequency
        val date = if (startDay == null || recurrence == null) {
            null
        } else {
            val startDate = LocalDate.ofEpochDay(startDay)
            val nowDate = now.atZone(zone).toLocalDate()
            val dueToday = dueAt(nowDate.toEpochDay(), zone)
            val firstDate = if (dueToday.isAfter(now)) nowDate else nowDate.plusDays(1)
            recurrence.nextOccurrenceOnOrAfter(maxOf(firstDate, startDate), startDate)
        }
        return date?.toEpochDay()
    }
}
