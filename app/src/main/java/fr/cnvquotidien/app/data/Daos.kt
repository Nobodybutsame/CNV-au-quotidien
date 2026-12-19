package fr.cnvquotidien.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY title")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observeById(id: String): Flow<ExerciseEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<ExerciseEntity>)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(s: ExerciseSessionEntity): Long

    @Update
    suspend fun update(s: ExerciseSessionEntity)

    @Query("SELECT * FROM exercise_sessions WHERE id = :id")
    suspend fun getById(id: Long): ExerciseSessionEntity?

    @Query("SELECT * FROM exercise_sessions ORDER BY proposedAt DESC")
    fun observeAll(): Flow<List<ExerciseSessionEntity>>

    @Query("SELECT * FROM exercise_sessions WHERE proposedAt >= :since ORDER BY proposedAt DESC")
    suspend fun since(since: Long): List<ExerciseSessionEntity>

    @Query("UPDATE exercise_sessions SET unfinished = 0 WHERE exerciseId = :exerciseId AND unfinished = 1")
    suspend fun clearUnfinished(exerciseId: String)
}

@Dao
interface ReflectionDao {
    @Insert
    suspend fun insert(r: ReflectionEntity): Long

    @Query("SELECT * FROM reflections WHERE exerciseId = :exerciseId ORDER BY createdAt DESC")
    fun observeFor(exerciseId: String): Flow<List<ReflectionEntity>>
}

@Dao
interface NotebookDao {
    @Query("SELECT * FROM notebook_entries ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<NotebookEntryEntity>>

    @Query("SELECT * FROM notebook_entries WHERE id = :id")
    suspend fun getById(id: Long): NotebookEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(e: NotebookEntryEntity): Long

    @Insert
    suspend fun insertAll(list: List<NotebookEntryEntity>)

    @Query("SELECT * FROM notebook_entries")
    suspend fun getAllOnce(): List<NotebookEntryEntity>

    @Query("SELECT * FROM notebook_entries WHERE exerciseId = :exerciseId ORDER BY updatedAt DESC")
    fun observeByExercise(exerciseId: String): Flow<List<NotebookEntryEntity>>

    @Query("DELETE FROM notebook_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notebook_entries WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<Long>)
}

@Dao
interface PlanDao {
    @Insert
    suspend fun insertPlan(p: WeeklyPlanEntity): Long

    @Query("SELECT * FROM weekly_plans ORDER BY id DESC LIMIT 1")
    suspend fun latestPlan(): WeeklyPlanEntity?

    @Insert
    suspend fun insertPlanned(items: List<PlannedNotificationEntity>): List<Long>

    @Query("SELECT * FROM planned_notifications WHERE status = 'PLANNED' AND kind = 0 AND localAt > :nowLocal ORDER BY localAt")
    suspend fun futurePlanned(nowLocal: String): List<PlannedNotificationEntity>

    @Query("SELECT * FROM planned_notifications WHERE status = 'PLANNED' ORDER BY localAt")
    suspend fun allPending(): List<PlannedNotificationEntity>

    @Query("SELECT * FROM planned_notifications WHERE status = 'PLANNED' ORDER BY localAt")
    fun observePending(): Flow<List<PlannedNotificationEntity>>

    @Query("SELECT * FROM planned_notifications WHERE id = :id")
    suspend fun getPlanned(id: Long): PlannedNotificationEntity?

    @Query("SELECT * FROM planned_notifications WHERE planId = :planId")
    suspend fun inPlan(planId: Long): List<PlannedNotificationEntity>

    @Query("UPDATE planned_notifications SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Query("DELETE FROM planned_notifications WHERE status = 'PLANNED' AND kind = 0 AND localAt > :nowLocal")
    suspend fun deleteFuture(nowLocal: String)
}

@Dao
interface ReminderDao {
    @Insert
    suspend fun insert(r: ReminderEntity): Long

    @Update
    suspend fun update(r: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE active = 1 ORDER BY nextAt")
    fun observeActive(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE active = 1")
    suspend fun getAllActive(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE targetType = :type AND targetId = :targetId")
    suspend fun forTarget(type: String, targetId: String): List<ReminderEntity>
}
