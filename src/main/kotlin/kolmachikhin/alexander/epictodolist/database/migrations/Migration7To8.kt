package kolmachikhin.alexander.epictodolist.database.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
                CREATE TABLE IF NOT EXISTS `repeatable_tasks_new` (
                    `copyDays` TEXT,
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
        // nextOccurrenceEpochDay is the next legacy occurrence; start one weekly cycle earlier.
        db.execSQL(
            """
                INSERT INTO `repeatable_tasks_new` (
                    `copyDays`,
                    `copyTime`,
                    `notCreateIfExists`,
                    `startEpochDay`,
                    `content`,
                    `difficulty`,
                    `skillId`,
                    `id`
                )
                SELECT
                    `copyDays`,
                    `copyTime`,
                    `notCreateIfExists`,
                    `nextOccurrenceEpochDay` - 7,
                    `content`,
                    `difficulty`,
                    `skillId`,
                    `id`
                FROM `repeatable_tasks`
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE `repeatable_tasks`")
        db.execSQL("ALTER TABLE `repeatable_tasks_new` RENAME TO `repeatable_tasks`")
    }
}
