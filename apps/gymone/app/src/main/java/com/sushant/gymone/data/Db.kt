package com.sushant.gymone.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** One exercise on one weekday of the repeating plan. rest 0 = the default for its type. */
@Serializable
@Entity(tableName = "plan_items", indices = [Index("day")])
data class PlanItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Int, val exerciseId: String, val pos: Int,
    val sets: Int, val repsMin: Int, val repsMax: Int, val rest: Int = 0,
)

object WorkoutStatus {
    const val ACTIVE = 0
    const val DONE = 1
    const val PARTIAL = 2
    const val MISSED = 3
}

@Serializable
@Entity(tableName = "workouts", indices = [Index("date")])
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** epoch day */
    val date: Long,
    /** weekday (1–7) of the plan this workout came from */
    val planDay: Int,
    val title: String, val startedAt: Long, val endedAt: Long = 0,
    val status: Int = WorkoutStatus.ACTIVE, val cardioSec: Int = 0, val noGym: Boolean = false,
)

@Serializable
@Entity(tableName = "workout_items", indices = [Index("workoutId")])
data class WorkoutItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long, val exerciseId: String, val pos: Int,
    val sets: Int, val repsMin: Int, val repsMax: Int, val rest: Int,
)

/** weight 0 for reps-only and timed sets; [reps] holds seconds for timed sets. */
@Serializable
@Entity(tableName = "set_logs", indices = [Index("workoutId"), Index("itemId"), Index("exerciseId")])
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long, val itemId: Long, val exerciseId: String,
    val setNo: Int, val weight: Double, val reps: Int, val at: Long,
)

@Serializable
@Entity(tableName = "body_weights")
data class BodyWeight(@PrimaryKey val date: Long, val kg: Double)

@Serializable
@Entity(tableName = "body_sizes")
data class BodySize(@PrimaryKey val date: Long, val arm: Double, val chest: Double, val waist: Double)

@Serializable
@Entity(tableName = "favourites")
data class Favourite(@PrimaryKey val exerciseId: String)

/** A date that doesn't follow the weekly plan: another weekday's workout, a skipped day, or a no-gym day. */
@Serializable
@Entity(tableName = "day_overrides")
data class DayOverride(@PrimaryKey val date: Long, val planDay: Int, val noGym: Boolean = false, val skipped: Boolean = false)

/** One exercise's sets in one finished workout (for history, suggestions and graphs). */
data class HistoryRow(val workoutId: Long, val date: Long, val exerciseId: String, val setNo: Int, val weight: Double, val reps: Int)

@Dao
interface GymDao {
    // plan
    @Query("SELECT * FROM plan_items ORDER BY day, pos, id")
    fun plan(): Flow<List<PlanItem>>

    @Query("SELECT * FROM plan_items ORDER BY day, pos, id")
    suspend fun planNow(): List<PlanItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putPlan(items: List<PlanItem>)

    @Query("DELETE FROM plan_items WHERE id = :id")
    suspend fun deletePlan(id: Long)

    // workouts
    @Query("SELECT * FROM workouts ORDER BY date DESC, id DESC")
    fun workouts(): Flow<List<Workout>>

    @Query("SELECT * FROM workouts ORDER BY date, id")
    suspend fun workoutsNow(): List<Workout>

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun workout(id: Long): Workout?

    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observeWorkout(id: Long): Flow<Workout?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putWorkout(w: Workout): Long

    @Update
    suspend fun updateWorkout(w: Workout)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkoutRow(id: Long)

    @Query("DELETE FROM workout_items WHERE workoutId = :id")
    suspend fun deleteItemsOf(id: Long)

    @Query("DELETE FROM set_logs WHERE workoutId = :id")
    suspend fun deleteSetsOf(id: Long)

    @Transaction
    suspend fun deleteWorkout(id: Long) {
        deleteSetsOf(id)
        deleteItemsOf(id)
        deleteWorkoutRow(id)
    }

    // items and sets
    @Query("SELECT * FROM workout_items WHERE workoutId = :id ORDER BY pos, id")
    fun observeItems(id: Long): Flow<List<WorkoutItem>>

    @Query("SELECT * FROM workout_items WHERE workoutId = :id ORDER BY pos, id")
    suspend fun items(id: Long): List<WorkoutItem>

    @Query("SELECT * FROM workout_items ORDER BY id")
    suspend fun allItems(): List<WorkoutItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putItems(items: List<WorkoutItem>): List<Long>

    @Update
    suspend fun updateItem(item: WorkoutItem)

    @Query("SELECT * FROM set_logs WHERE workoutId = :id ORDER BY itemId, setNo")
    fun observeSets(id: Long): Flow<List<SetLog>>

    @Query("SELECT * FROM set_logs WHERE workoutId = :id ORDER BY itemId, setNo")
    suspend fun sets(id: Long): List<SetLog>

    @Query("SELECT * FROM set_logs ORDER BY id")
    suspend fun allSets(): List<SetLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSets(sets: List<SetLog>)

    @Query("DELETE FROM set_logs WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query(
        "SELECT s.workoutId, w.date, s.exerciseId, s.setNo, s.weight, s.reps FROM set_logs s JOIN workouts w ON w.id = s.workoutId " +
            "WHERE w.status != 0 ORDER BY w.date, w.id, s.setNo",
    )
    fun history(): Flow<List<HistoryRow>>

    // body
    @Query("SELECT * FROM body_weights ORDER BY date")
    fun weights(): Flow<List<BodyWeight>>

    @Query("SELECT * FROM body_weights ORDER BY date")
    suspend fun weightsNow(): List<BodyWeight>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putWeights(w: List<BodyWeight>)

    @Query("SELECT * FROM body_sizes ORDER BY date")
    fun sizes(): Flow<List<BodySize>>

    @Query("SELECT * FROM body_sizes ORDER BY date")
    suspend fun sizesNow(): List<BodySize>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSizes(s: List<BodySize>)

    // favourites
    @Query("SELECT exerciseId FROM favourites")
    fun favourites(): Flow<List<String>>

    @Query("SELECT * FROM favourites")
    suspend fun favouritesNow(): List<Favourite>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putFavourites(f: List<Favourite>)

    @Query("DELETE FROM favourites WHERE exerciseId = :id")
    suspend fun removeFavourite(id: String)

    // overrides
    @Query("SELECT * FROM day_overrides")
    fun overrides(): Flow<List<DayOverride>>

    @Query("SELECT * FROM day_overrides")
    suspend fun overridesNow(): List<DayOverride>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putOverrides(o: List<DayOverride>)

    @Query("DELETE FROM day_overrides WHERE date = :date")
    suspend fun removeOverride(date: Long)
}

@Database(
    entities = [
        PlanItem::class, Workout::class, WorkoutItem::class, SetLog::class,
        BodyWeight::class, BodySize::class, Favourite::class, DayOverride::class,
    ],
    version = 1, exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun gym(): GymDao

    companion object {
        const val NAME = "app.db"
        fun open(context: Context): AppDb = Room.databaseBuilder(context, AppDb::class.java, NAME).build()
    }
}
