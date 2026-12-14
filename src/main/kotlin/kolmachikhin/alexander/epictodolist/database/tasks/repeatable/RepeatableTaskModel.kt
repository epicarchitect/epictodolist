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

    var copyDays: ArrayList<Boolean>? = ArrayList()
    var copyTime: Long = 0
    var notCreateIfExists = true
    var nextOccurrenceEpochDay: Long? = null

    @Ignore
    constructor(
        id: Int,
        content: String,
        difficulty: Int,
        skillId: Int,
        copyDays: ArrayList<Boolean>,
        copyTime: Long,
        notCreateIfExists: Boolean,
    ) : super(id, content, difficulty, skillId) {
        this.copyTime = copyTime
        this.copyDays = copyDays
        this.notCreateIfExists = notCreateIfExists
        normalizeDays()
    }

    @Ignore
    constructor(task: TaskModel) : super(task) {
        normalizeDays()
    }

    constructor() {
        normalizeDays()
    }

    private fun normalizeDays() {
        while (copyDays!!.size < 7) copyDays!!.add(false)
    }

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

    fun firstOccurrenceAfter(
        now: Instant,
        zone: ZoneId,
    ): Long? = findOccurrence(now, zone, forward = true, includeNow = false)

    fun latestOccurrenceAtOrBefore(
        now: Instant,
        zone: ZoneId,
    ): Long? = findOccurrence(now, zone, forward = false, includeNow = true)

    fun nextOccurrenceAfter(epochDay: Long): Long? = (1L..7L)
        .map { epochDay + it }
        .firstOrNull { isSelected(it) }

    private fun findOccurrence(
        now: Instant,
        zone: ZoneId,
        forward: Boolean,
        includeNow: Boolean,
    ): Long? {
        if (copyDays == null) return null
        val today = now.atZone(zone).toLocalDate().toEpochDay()
        val offsets = if (forward) 0L..7L else 0L downTo -7L
        return offsets
            .map { today + it }
            .firstOrNull { candidate ->
                isSelected(candidate) && accepts(dueAt(candidate, zone), now, forward, includeNow)
            }
    }

    private fun isSelected(epochDay: Long): Boolean {
        val days = copyDays ?: return false
        return days[LocalDate.ofEpochDay(epochDay).dayOfWeek.value - 1]
    }

    private fun accepts(
        due: Instant,
        now: Instant,
        forward: Boolean,
        includeNow: Boolean,
    ): Boolean = when {
        forward && includeNow -> !due.isBefore(now)
        forward -> due.isAfter(now)
        includeNow -> !due.isAfter(now)
        else -> due.isBefore(now)
    }
}
