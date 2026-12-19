package fr.cnvquotidien.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Programme les notifications avec AlarmManager, sans alarme exacte (pas de permission spéciale).
 * Programmer deux fois la même notification met simplement l'alarme à jour (pas de doublon).
 */
class ScheduleManager(context: Context) {
    private val ctx = context.applicationContext
    private val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun plannedIntent(id: Long, flags: Int): PendingIntent? {
        val intent = Intent(ctx, NotificationReceiver::class.java)
            .setAction(NotificationReceiver.ACTION_FIRE)
            .setData(Uri.parse("cnv://planned/$id"))
            .putExtra(NotificationReceiver.EXTRA_PLANNED_ID, id)
        return PendingIntent.getBroadcast(ctx, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun reminderIntent(id: Long, flags: Int): PendingIntent? {
        val intent = Intent(ctx, NotificationReceiver::class.java)
            .setAction(NotificationReceiver.ACTION_REMINDER)
            .setData(Uri.parse("cnv://reminder/$id"))
            .putExtra(NotificationReceiver.EXTRA_REMINDER_ID, id)
        return PendingIntent.getBroadcast(ctx, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(id: Long, atMillis: Long) {
        val pi = plannedIntent(id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
    }

    fun cancel(id: Long) {
        val pi = plannedIntent(id, PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    fun scheduleReminder(id: Long, atMillis: Long) {
        val pi = reminderIntent(id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
    }

    fun cancelReminder(id: Long) {
        val pi = reminderIntent(id, PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    /** Alarme unique au début du prochain cycle : prépare le nouveau planning sans tâche de fond. */
    fun scheduleRollover(atMillis: Long) {
        val intent = Intent(ctx, NotificationReceiver::class.java)
            .setAction(NotificationReceiver.ACTION_ROLLOVER)
            .setData(Uri.parse("cnv://rollover"))
        val pi = PendingIntent.getBroadcast(
            ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
    }

    private fun sortieIntent(flags: Int): PendingIntent? {
        val intent = Intent(ctx, NotificationReceiver::class.java)
            .setAction(NotificationReceiver.ACTION_SORTIE)
            .setData(Uri.parse("cnv://sortie"))
        return PendingIntent.getBroadcast(ctx, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleSortie(atMillis: Long) {
        val pi = sortieIntent(PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
    }

    fun cancelSortie() {
        val pi = sortieIntent(PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }
}
