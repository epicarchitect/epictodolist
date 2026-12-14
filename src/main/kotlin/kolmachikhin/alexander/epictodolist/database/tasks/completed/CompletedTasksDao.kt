package kolmachikhin.alexander.epictodolist.database.tasks.completed

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface CompletedTasksDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(model: CompletedTaskModel): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertList(list: List<CompletedTaskModel>)

    @Update
    fun update(model: CompletedTaskModel): Int

    @Query("DELETE FROM completed_tasks")
    fun clear()

    @Query("SELECT * FROM completed_tasks")
    fun getLiveList(): LiveData<List<CompletedTaskModel>>

    @Query("SELECT * FROM completed_tasks")
    fun getList(): List<CompletedTaskModel>

    @Query("SELECT * FROM completed_tasks WHERE id = :id")
    fun getById(id: Int): CompletedTaskModel?

    @Query(
        """
        SELECT * FROM completed_tasks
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
    ): CompletedTaskModel?
}
