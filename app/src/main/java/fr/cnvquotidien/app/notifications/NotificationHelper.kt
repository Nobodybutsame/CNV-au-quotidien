package fr.cnvquotidien.app.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import fr.cnvquotidien.app.CnvApplication
import fr.cnvquotidien.app.MainActivity
import fr.cnvquotidien.app.R
import fr.cnvquotidien.app.data.DiscussionData
import fr.cnvquotidien.app.data.ExerciseEntity
import fr.cnvquotidien.app.data.ExerciseSessionEntity
import fr.cnvquotidien.app.domain.axisLabel

object NotificationHelper {
    const val CHANNEL_ID = "exercices"
    const val REMINDER_CHANNEL_ID = "rappels"
    const val SORTIE_CHANNEL_ID = "sortie"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Exercices de CNV", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Un exercice de pratique de la CNV, de temps en temps."
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
        val reminders = NotificationChannel(REMINDER_CHANNEL_ID, "Rappels", NotificationManager.IMPORTANCE_DEFAULT)
        reminders.description = "Les rappels que tu as choisis pour un exercice ou une note."
        manager.createNotificationChannel(reminders)
        val sortie = NotificationChannel(SORTIE_CHANNEL_ID, "Sortie CNV", NotificationManager.IMPORTANCE_DEFAULT)
        sortie.description = "Un rappel doux pour pratiquer la CNV avec quelqu’un, au jour que tu as choisi."
        manager.createNotificationChannel(sortie)
    }

    /** Appelé quand l'alarme se déclenche : enregistre la proposition puis affiche la notification. */
    suspend fun deliver(context: Context, plannedId: Long) {
        val c = (context.applicationContext as CnvApplication).container
        val planned = c.db.planDao().getPlanned(plannedId) ?: return
        if (planned.status != "PLANNED") return
        val exercise = c.db.exerciseDao().getById(planned.exerciseId) ?: return
        val sessionId = c.db.sessionDao().insert(
            ExerciseSessionEntity(
                exerciseId = exercise.id,
                plannedId = plannedId,
                proposedAt = System.currentTimeMillis(),
                deferCount = planned.deferCount,
                isTest = planned.kind == 2,
            ),
        )
        c.db.planDao().setStatus(plannedId, "SHOWN")
        val sessionMinutes = c.prefs.current().sessionMinutes
        post(context, exercise, planned.kind, sessionMinutes, sessionId, plannedId)
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, ex: ExerciseEntity, kind: Int, sessionMinutes: Int, sessionId: Long, plannedId: Long) {
        val manager = NotificationManagerCompat.from(context)
        // Notifications refusées : l'exercice reste consultable depuis l'accueil.
        if (!manager.areNotificationsEnabled()) return

        val tap = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("cnv://session/$sessionId")
            putExtra(MainActivity.EXTRA_EXERCISE_ID, ex.id)
            putExtra(MainActivity.EXTRA_SESSION_ID, sessionId)
        }
        val pi = PendingIntent.getActivity(
            context, 0, tap, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dedicated = ex.minutes > 0
        val lower = ex.title.replaceFirstChar { it.lowercase() }
        val title = when {
            kind == 2 -> "Test : $lower"
            kind == 1 -> "Reprends où tu en étais : $lower"
            dedicated -> "Aujourd’hui : $lower"
            else -> "Aujourd’hui, si l’occasion se présente : $lower"
        }
        val body = if (dedicated) {
            ex.instruction + "\n\nPrévois environ $sessionMinutes minutes. " + axisLabel(ex.axis) + "."
        } else {
            ex.instruction
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cnv)
            .setContentTitle(title)
            .setContentText(ex.instruction)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        manager.notify(plannedId.toInt(), notification)
    }

    /** Affiche un rappel choisi par l'utilisateur, puis programme la prochaine échéance s'il se répète. */
    @SuppressLint("MissingPermission")
    suspend fun deliverReminder(context: Context, reminderId: Long) {
        val c = (context.applicationContext as CnvApplication).container
        val r = c.db.reminderDao().getById(reminderId) ?: return
        if (!r.active) return

        val tap = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("cnv://reminder-open/$reminderId")
        }
        val title: String
        val text: String
        if (r.targetType == "EXERCISE") {
            val ex = c.db.exerciseDao().getById(r.targetId)
            if (ex == null) {
                c.reminderService.delete(reminderId)
                return
            }
            title = "Rappel : " + ex.title.replaceFirstChar { it.lowercase() }
            text = ex.instruction
            tap.putExtra(MainActivity.EXTRA_EXERCISE_ID, ex.id)
                .putExtra(MainActivity.EXTRA_SESSION_ID, -1L)
                .putExtra(MainActivity.EXTRA_MODE, 1)
        } else {
            val note = r.targetId.toLongOrNull()?.let { c.db.notebookDao().getById(it) }
            if (note == null) {
                c.reminderService.delete(reminderId)
                return
            }
            val first = listOf(note.title, note.body, note.observation, note.feeling, note.need, note.request)
                .firstOrNull { it.isNotBlank() }
                ?: DiscussionData.parse(note.data).firstOrNull { it.text.isNotBlank() }?.text
                ?: "Ta note"
            title = "Rappel : ta note"
            text = first.trim().lines().first().take(120)
            tap.putExtra(MainActivity.EXTRA_NOTE_ID, note.id)
                .putExtra(MainActivity.EXTRA_NOTE_TYPE, note.type)
        }

        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) {
            val pi = PendingIntent.getActivity(
                context, 0, tap, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_cnv)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .build()
            manager.notify((2_000_000 + reminderId).toInt(), notification)
        }
        c.reminderService.afterFired(reminderId)
    }

    /** Rappel « Sortie CNV » : une invitation, sans obligation. Reprogramme ensuite la prochaine occurrence. */
    @SuppressLint("MissingPermission")
    suspend fun deliverSortie(context: Context) {
        val c = (context.applicationContext as CnvApplication).container
        val p = c.prefs.current()
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) {
            val tap = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = Uri.parse("cnv://sortie-open")
            }
            val pi = PendingIntent.getActivity(
                context, 0, tap, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val isRandom = p.sortieMode == "RANDOM"
            val title = if (isRandom) "Sortie CNV" else "Une sortie CNV, si tu en as envie"
            val text = if (isRandom) {
                "Cette semaine, organise une sortie CNV : un moment pour pratiquer avec quelqu’un, sans obligation."
            } else {
                "Un moment pour pratiquer la CNV avec quelqu’un : un échange à préparer, un événement. " +
                    "C’est une invitation, sans obligation."
            }
            val notification = NotificationCompat.Builder(context, SORTIE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_cnv)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .build()
            manager.notify(3_000_001, notification)
        }
        c.sortieService.afterFired()
    }
}
