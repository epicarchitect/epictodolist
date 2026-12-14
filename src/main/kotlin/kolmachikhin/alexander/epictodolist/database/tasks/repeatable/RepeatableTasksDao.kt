package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface RepeatableTasksDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(model: RepeatableTaskModel): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertList(list: List<RepeatableTaskModel>)

    @Update
    fun update(model: RepeatableTaskModel): Int

    @Query("DELETE FROM repeatable_tasks WHERE id = :id")
    fun deleteById(id: Int): Int

    @Query("DELETE FROM repeatable_tasks")
    fun clear()

    @Query("SELECT * FROM repeatable_tasks")
    fun getLiveList(): LiveData<List<RepeatableTaskModel>>

    @Query("SELECT * FROM repeatable_tasks")
    fun getList(): List<RepeatableTaskModel>

    @Query("SELECT * FROM repeatable_tasks WHERE id = :id")
    fun getById(id: Int): RepeatableTaskModel?
}
