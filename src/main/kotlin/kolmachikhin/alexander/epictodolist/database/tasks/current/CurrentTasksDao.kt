package kolmachikhin.alexander.epictodolist.database.tasks.current

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Suppress("TooManyFunctions")
@Dao
interface CurrentTasksDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(model: CurrentTaskModel): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertList(list: List<CurrentTaskModel>)

    @Update
    fun update(model: CurrentTaskModel): Int

    @Query("DELETE FROM current_tasks")
    fun clear()

    @Query("SELECT * FROM current_tasks WHERE isDeleted = 0")
    fun getLiveList(): LiveData<List<CurrentTaskModel>>

    @Query("SELECT * FROM current_tasks WHERE isDeleted = 0")
    fun getActiveList(): List<CurrentTaskModel>

    @Query("SELECT * FROM current_tasks")
    fun getListIncludingDeleted(): List<CurrentTaskModel>

    @Query("SELECT * FROM current_tasks WHERE id = :id")
    fun getById(id: Int): CurrentTaskModel?

    @Query(
        """
        SELECT * FROM current_tasks
        WHERE sourceType = :sourceType
          AND sourceId = :sourceId
          AND occurrenceEpochDay = :occurrenceEpochDay
        LIMIT 1
        """,
    )
    fun findByOccurrence(
        sourceType: Int,
        sourceId: Int,
        occurrenceEpochDay: Long,
    ): CurrentTaskModel?

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM current_tasks
            WHERE isDeleted = 0 AND content = :content AND skillId = :skillId
        )
        """,
    )
    fun hasActiveTask(
        content: String?,
        skillId: Int,
    ): Boolean

    @Query("DELETE FROM current_tasks WHERE id = :id AND isDeleted = 0")
    fun deleteActiveById(id: Int): Int

    @Query(
        """
        DELETE FROM current_tasks
        WHERE sourceType = :sourceType AND sourceId IN (:sourceIds)
        """,
    )
    fun deleteBySources(
        sourceType: Int,
        sourceIds: List<Int>,
    ): Int
}
