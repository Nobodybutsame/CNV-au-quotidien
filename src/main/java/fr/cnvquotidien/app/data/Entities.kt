package fr.cnvquotidien.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Bibliothèque d'exercices (contenu intégré à l'application). */
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val axis: String, // "SOI" ou "DIALOGUE"
    val category: String,
    val objective: String,
    val instruction: String,
    val minutes: Int, // 0 = sans durée ; > 0 = temps dédié (exercice sur soi)
    val level: Int, // 1 débutant, 2 intermédiaire, 3 avancé
    val context: String,
    val examples: String, // une formulation par ligne
    val tips: String,
    val mistakes: String,
    val reflection: String,
)

/** Exercice proposé (notification affichée) ou ouvert/terminé par l'utilisateur. */
@Entity(tableName = "exercise_sessions")
data class ExerciseSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val plannedId: Long? = null,
    val proposedAt: Long,
    val doneMinutes: Int? = null, // facultatif : temps réellement effectué
    val done: Boolean = false,
    val postponed: Boolean = false,
    @ColumnInfo(defaultValue = "0") val unfinished: Boolean = false, // « à finir plus tard »
    @ColumnInfo(defaultValue = "0") val deferCount: Int = 0, // nombre de reports déjà faits
    @ColumnInfo(defaultValue = "0") val isTest: Boolean = false, // proposé par l'option développeur
    @ColumnInfo(defaultValue = "0") val isFree: Boolean = false, // exercice libre : ne compte pas dans le décompte
    @ColumnInfo(defaultValue = "0") val swapped: Boolean = false, // remplacé par « Changer d'exercice »
)

/** Réflexion facultative liée à un exercice. */
@Entity(tableName = "reflections")
data class ReflectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String,
    val text: String,
    val createdAt: Long,
)

/** Note du carnet : texte libre ou fiche guidée CNV. */
@Entity(tableName = "notebook_entries")
data class NotebookEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = "LIBRE", // "LIBRE", "GUIDEE" ou "DISCUSSION"
    val title: String = "",
    val body: String = "",
    val observation: String = "",
    val feeling: String = "",
    val need: String = "",
    val request: String = "",
    val category: String = "",
    val exerciseId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val uid: String? = null, // identifiant stable, sert à éviter les doublons à l'import
    val data: String? = null, // contenu structuré (répliques d'une discussion, au format JSON)
)

/** Un cycle de planification (7 ou 15 jours). */
@Entity(tableName = "weekly_plans")
data class WeeklyPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycleStartEpochDay: Long,
    val cycleLengthDays: Int,
    val frontRatio: Double, // part du budget prévue en début de cycle
    val createdAt: Long,
)

/** Une notification prévue. status : PLANNED, SHOWN, IGNORE. kind : 0 normale, 1 reprise, 2 test. */
@Entity(tableName = "planned_notifications")
data class PlannedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val exerciseId: String,
    val localAt: String, // AAAA-MM-JJTHH:mm, voir TimeUtil
    val minutes: Int,
    val status: String = "PLANNED",
    @ColumnInfo(defaultValue = "0") val kind: Int = 0, // 0 normale, 1 reprise, 2 test
    @ColumnInfo(defaultValue = "0") val deferCount: Int = 0,
)

/** Rappel créé par l'utilisateur pour un exercice ou une note. */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetType: String, // "EXERCISE" ou "NOTE"
    val targetId: String, // identifiant de l'exercice, ou numéro de la note
    val repeatMode: String, // "ONCE", "DAILY" ou "WEEKLY"
    val weekdays: String, // jours (1 = lundi ... 7 = dimanche) séparés par des virgules, pour WEEKLY
    val nextAt: String, // prochaine échéance, heure locale (voir TimeUtil)
    val active: Boolean = true,
)
