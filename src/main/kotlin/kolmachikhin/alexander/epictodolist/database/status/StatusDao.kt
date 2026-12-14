package kolmachikhin.alexander.epictodolist.database.status

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface StatusDao {

    @Query("SELECT * FROM status LIMIT 1")
    fun get(): StatusModel?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun save(status: StatusModel)

    @Query("UPDATE status SET idCounter = idCounter + 1 WHERE id = 0")
    fun incrementIdCounter(): Int

    @Query(
        """
        UPDATE status SET
            wastedCoins = :wastedCoins,
            earnedCoins = :earnedCoins,
            wastedCrystals = :wastedCrystals,
            earnedCrystals = :earnedCrystals,
            timeInApp = :timeInApp
        WHERE id = 0
        """,
    )
    fun updateValues(
        wastedCoins: Int,
        earnedCoins: Int,
        wastedCrystals: Int,
        earnedCrystals: Int,
        timeInApp: Long,
    ): Int

    @Query("DELETE FROM status")
    fun clear()
}
