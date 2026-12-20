package kolmachikhin.alexander.epictodolist.database.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kolmachikhin.alexander.epictodolist.database.BoolListConverter
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequency
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequencyCodec

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        createNewTable(db)
        copyRows(db)
        db.execSQL("DROP TABLE `repeatable_tasks`")
        db.execSQL("ALTER TABLE `repeatable_tasks_new` RENAME TO `repeatable_tasks`")
    }

    private fun createNewTable(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
                CREATE TABLE IF NOT EXISTS `repeatable_tasks_new` (
                    `frequency` TEXT,
                    `copyTime` INTEGER NOT NULL,
                    `notCreateIfExists` INTEGER NOT NULL,
                    `startEpochDay` INTEGER,
                    `content` TEXT,
                    `difficulty` INTEGER NOT NULL,
                    `skillId` INTEGER NOT NULL,
                    `id` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent(),
        )
    }

    private fun copyRows(db: SupportSQLiteDatabase) {
        val daysConverter = BoolListConverter()
        db.query(
            """
                SELECT
                    `id`,
                    `content`,
                    `difficulty`,
                    `skillId`,
                    `copyDays`,
                    `copyTime`,
                    `notCreateIfExists`,
                    `startEpochDay`
                FROM `repeatable_tasks`
            """.trimIndent(),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                insertRow(db, cursor, daysConverter)
            }
        }
    }

    private fun insertRow(
        db: SupportSQLiteDatabase,
        cursor: android.database.Cursor,
        daysConverter: BoolListConverter,
    ) {
        val frequency = RecurrenceFrequency.fromLegacyDays(
            daysConverter.fromList(cursor.getString(4)),
        )
        db.execSQL(
            """
                INSERT INTO `repeatable_tasks_new` (
                    `frequency`,
                    `copyTime`,
                    `notCreateIfExists`,
                    `startEpochDay`,
                    `content`,
                    `difficulty`,
                    `skillId`,
                    `id`
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any?>(
                RecurrenceFrequencyCodec.encode(frequency),
                cursor.getLong(5),
                cursor.getInt(6),
                if (cursor.isNull(7)) null else cursor.getLong(7),
                cursor.getString(1),
                cursor.getInt(2),
                cursor.getInt(3),
                cursor.getInt(0),
            ),
        )
    }
}
