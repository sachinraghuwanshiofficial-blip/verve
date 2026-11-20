package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_sessions WHERE date = :date ORDER BY startTime DESC")
    fun getWorkoutsForDate(date: LocalDate): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout_sessions WHERE date = :date ORDER BY startTime DESC")
    suspend fun getWorkoutsForDateSync(date: LocalDate): List<WorkoutEntity>

    @Query("SELECT * FROM workout_sessions ORDER BY startTime DESC LIMIT :limit")
    fun getRecentWorkouts(limit: Int = 20): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout_sessions ORDER BY startTime DESC LIMIT :limit")
    suspend fun getRecentWorkoutsSync(limit: Int = 60): List<WorkoutEntity>

    @Query("SELECT * FROM workout_sessions WHERE id = :id LIMIT 1")
    suspend fun getWorkoutByIdSync(id: String): WorkoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkouts(entities: List<WorkoutEntity>)

    @Query("DELETE FROM workout_sessions WHERE id LIKE 'workout_%'")
    suspend fun deleteSampleWorkouts()

    @Query("DELETE FROM workout_sessions WHERE id IN (:ids)")
    suspend fun deleteWorkoutsByIds(ids: List<String>)

    @Query("DELETE FROM workout_sessions WHERE id = :id")
    suspend fun deleteWorkoutById(id: String)

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAll()
}
