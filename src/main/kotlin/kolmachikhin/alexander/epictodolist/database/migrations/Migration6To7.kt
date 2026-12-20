package kolmachikhin.alexander.epictodolist.database.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kolmachikhin.alexander.epictodolist.database.BoolListConverter
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeTaskListConverter
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequency
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        addColumns(db)
        val now = Instant.ofEpochMilli(System.currentTimeMillis())
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate().toEpochDay()
        val maxRepeatableId = migrateRepeatables(db, now, zone)
        val maxChallengeId = migrateChallenges(db, today)
        val maxEntityId = findMaxEntityIds(db)
        createIndexes(db)
        val maxId = maxOf(maxRepeatableId, maxChallengeId, maxEntityId)
        db.execSQL("UPDATE status SET idCounter = MAX(idCounter, $maxId) WHERE id = 0")
        db.execSQL(
            """
            INSERT INTO status (id, idCounter, wastedCoins, wastedCrystals, earnedCoins, earnedCrystals, timeInApp)
            SELECT 0, $maxId, 0, 0, 0, 0, 0
            WHERE NOT EXISTS (SELECT 1 FROM status WHERE id = 0)
            """.trimIndent(),
        )
    }

    private fun addColumns(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE repeatable_tasks ADD COLUMN nextOccurrenceEpochDay INTEGER")
        db.execSQL("ALTER TABLE challenges ADD COLUMN currentDayStartEpochDay INTEGER")
        db.execSQL("ALTER TABLE current_tasks ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE current_tasks ADD COLUMN sourceType INTEGER")
        db.execSQL("ALTER TABLE current_tasks ADD COLUMN sourceId INTEGER")
        db.execSQL("ALTER TABLE current_tasks ADD COLUMN occurrenceEpochDay INTEGER")
        db.execSQL("ALTER TABLE completed_tasks ADD COLUMN sourceType INTEGER")
        db.execSQL("ALTER TABLE completed_tasks ADD COLUMN sourceId INTEGER")
        db.execSQL("ALTER TABLE completed_tasks ADD COLUMN occurrenceEpochDay INTEGER")
    }

    private fun migrateRepeatables(
        db: SupportSQLiteDatabase,
        now: Instant,
        zone: ZoneId,
    ): Int {
        var maxId = 0
        val daysConverter = BoolListConverter()
        db.query(
            "SELECT id, content, difficulty, skillId, copyDays, copyTime, notCreateIfExists FROM repeatable_tasks",
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val rule = RepeatableTaskModel(
                    cursor.getInt(0),
                    cursor.getString(1),
                    cursor.getInt(2),
                    cursor.getInt(3),
                    RecurrenceFrequency.fromLegacyDays(daysConverter.fromList(cursor.getString(4))),
                    cursor.getLong(5),
                    cursor.getInt(6) != 0,
                ).apply {
                    startEpochDay = LocalDate.now(zone).toEpochDay()
                }
                maxId = maxOf(maxId, rule.id)
                val next = if (rule.frequency == null) null else rule.firstOccurrenceAfter(now, zone)
                db.execSQL(
                    "UPDATE repeatable_tasks SET nextOccurrenceEpochDay = ? WHERE id = ?",
                    arrayOf<Any?>(next, rule.id),
                )
            }
        }
        return maxId
    }

    private fun migrateChallenges(
        db: SupportSQLiteDatabase,
        today: Long,
    ): Int {
        var maxId = 0
        val tasksConverter = ChallengeTaskListConverter()
        db.query("SELECT id, tasks, isActive FROM challenges").use { cursor ->
            while (cursor.moveToNext()) {
                maxId = maxOf(maxId, migrateChallengeRow(db, cursor, today, tasksConverter))
            }
        }
        return maxId
    }

    private fun migrateChallengeRow(
        db: SupportSQLiteDatabase,
        cursor: android.database.Cursor,
        today: Long,
        tasksConverter: ChallengeTaskListConverter,
    ): Int {
        val challengeId = cursor.getInt(0)
        var maxId = challengeId
        val isActive = cursor.getInt(2) != 0
        if (isActive) {
            db.execSQL(
                "UPDATE challenges SET currentDayStartEpochDay = ? WHERE id = ?",
                arrayOf<Any?>(today, challengeId),
            )
        }
        val tasks = tasksConverter.fromJson(cursor.getString(1)) ?: emptyList()
        for (task in tasks) {
            maxId = maxOf(maxId, task.id, task.currentTask.id)
            if (isActive) linkActiveTask(db, task.id, task.currentTask.id, today)
        }
        return maxId
    }

    private fun linkActiveTask(
        db: SupportSQLiteDatabase,
        taskId: Int,
        currentTaskId: Int,
        today: Long,
    ) {
        db.execSQL(
            """
            UPDATE current_tasks
            SET sourceType = ?, sourceId = ?, occurrenceEpochDay = ?
            WHERE id = ?
            """.trimIndent(),
            arrayOf<Any?>(CurrentTaskModel.SOURCE_CHALLENGE, taskId, today, currentTaskId),
        )
    }

    private fun findMaxEntityIds(db: SupportSQLiteDatabase): Int {
        var maxId = 0
        db.query(
            "SELECT id FROM current_tasks UNION ALL SELECT id FROM completed_tasks " +
                "UNION ALL SELECT id FROM notifications UNION ALL SELECT id FROM skills " +
                "UNION ALL SELECT id FROM incomplete_achievements " +
                "UNION ALL SELECT id FROM incomplete_products",
        ).use { cursor ->
            while (cursor.moveToNext()) maxId = maxOf(maxId, cursor.getInt(0))
        }
        return maxId
    }

    private fun createIndexes(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS index_current_tasks_sourceType_sourceId_occurrenceEpochDay
            ON current_tasks (sourceType, sourceId, occurrenceEpochDay)
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS index_completed_tasks_sourceType_sourceId_occurrenceEpochDay
            ON completed_tasks (sourceType, sourceId, occurrenceEpochDay)
            """.trimIndent(),
        )
    }
}
