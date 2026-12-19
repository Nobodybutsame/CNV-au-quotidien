package fr.cnvquotidien.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 4. Pour toute évolution du schéma : incrémenter la version ET écrire une Migration
 * (ne jamais utiliser fallbackToDestructiveMigration, les notes de l'utilisateur seraient perdues).
 */
@Database(
    entities = [
        ExerciseEntity::class,
        ExerciseSessionEntity::class,
        ReflectionEntity::class,
        NotebookEntryEntity::class,
        WeeklyPlanEntity::class,
        PlannedNotificationEntity::class,
        ReminderEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class CnvDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun sessionDao(): SessionDao
    abstract fun reflectionDao(): ReflectionDao
    abstract fun notebookDao(): NotebookDao
    abstract fun planDao(): PlanDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        /** 0.6 vers 0.7 : rappels, et contenu structuré des discussions. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notebook_entries ADD COLUMN data TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`targetType` TEXT NOT NULL, `targetId` TEXT NOT NULL, `repeatMode` TEXT NOT NULL, " +
                        "`weekdays` TEXT NOT NULL, `nextAt` TEXT NOT NULL, `active` INTEGER NOT NULL)",
                )
            }
        }

        /** 0.3 vers 0.4 : exercices libres (non comptés) et exercices changés. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sessions ADD COLUMN isFree INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercise_sessions ADD COLUMN swapped INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** 0.2 vers 0.3 : « à finir plus tard », tests développeur, identifiants de notes (import/export). */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sessions ADD COLUMN unfinished INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercise_sessions ADD COLUMN deferCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE exercise_sessions ADD COLUMN isTest INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE planned_notifications ADD COLUMN kind INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE planned_notifications ADD COLUMN deferCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE notebook_entries ADD COLUMN uid TEXT")
                db.execSQL("UPDATE notebook_entries SET uid = lower(hex(randomblob(16))) WHERE uid IS NULL")
            }
        }
    }
}
