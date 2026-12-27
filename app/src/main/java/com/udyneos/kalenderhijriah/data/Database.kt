package com.udyneos.kalenderhijriah.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "hijri_days")
data class HijriDayEntity(
    @PrimaryKey val epochDay: Long,
    val day: Int,
    val month: Int,
    val year: Int,
)

@Dao
interface HijriDao {
    @Query("SELECT * FROM hijri_days")
    fun observeAll(): Flow<List<HijriDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(days: List<HijriDayEntity>)

    @Query("DELETE FROM hijri_days")
    suspend fun clear()
}

@Database(entities = [HijriDayEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun hijri(): HijriDao
}
