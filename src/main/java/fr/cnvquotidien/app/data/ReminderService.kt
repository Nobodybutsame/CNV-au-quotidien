package fr.cnvquotidien.app.data

import fr.cnvquotidien.app.notifications.ScheduleManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.LocalDateTime

/**
 * Rappels choisis par l'utilisateur pour un exercice ou une note : une fois, tous les jours,
 * ou chaque semaine. Une seule alarme est programmée à la fois par rappel (la prochaine échéance).
 */
class ReminderService(
    private val db: CnvDatabase,
    private val scheduler: ScheduleManager,
) {
    private val mutex = Mutex()

    suspend fun create(
        targetType: String,
        targetId: String,
        first: LocalDateTime,
        repeatMode: String,
        weekdays: Set<Int>,
    ): Long = mutex.withLock {
        val id = db.reminderDao().insert(
            ReminderEntity(
                targetType = targetType,
                targetId = targetId,
                repeatMode = repeatMode,
                weekdays = weekdays.sorted().joinToString(","),
                nextAt = TimeUtil.format(first),
            ),
        )
        scheduler.scheduleReminder(id, TimeUtil.toMillis(first))
        id
    }

    suspend fun delete(id: Long) {
        mutex.withLock {
            scheduler.cancelReminder(id)
            db.reminderDao().delete(id)
        }
    }

    /** Supprime les rappels d'une note (ou d'un exercice) et annule leurs alarmes. */
    suspend fun deleteForTarget(type: String, targetId: String) {
        mutex.withLock {
            for (r in db.reminderDao().forTarget(type, targetId)) {
                scheduler.cancelReminder(r.id)
                db.reminderDao().delete(r.id)
            }
        }
    }

    /** Après un redémarrage, un changement d'heure ou une mise à jour : on reprogramme tout. */
    suspend fun rescheduleAll() {
        mutex.withLock {
            val now = LocalDateTime.now()
            for (r in db.reminderDao().getAllActive()) {
                val at = TimeUtil.parse(r.nextAt)
                when {
                    at.isAfter(now) -> scheduler.scheduleReminder(r.id, TimeUtil.toMillis(at))
                    r.repeatMode != "ONCE" -> advanceAndSchedule(r, now)
                    Duration.between(at, now).toMinutes() <= 180 ->
                        scheduler.scheduleReminder(r.id, System.currentTimeMillis() + 5_000)
                    else -> db.reminderDao().update(r.copy(active = false))
                }
            }
        }
    }

    /** Appelé quand un rappel vient d'être affiché : désactive ou programme la prochaine échéance. */
    suspend fun afterFired(id: Long) {
        mutex.withLock {
            val r = db.reminderDao().getById(id) ?: return@withLock
            if (r.repeatMode == "ONCE") {
                db.reminderDao().update(r.copy(active = false))
            } else {
                advanceAndSchedule(r, LocalDateTime.now())
            }
        }
    }

    private suspend fun advanceAndSchedule(r: ReminderEntity, now: LocalDateTime) {
        val next = nextOccurrence(TimeUtil.parse(r.nextAt), r.repeatMode, r.weekdays, now)
        db.reminderDao().update(r.copy(nextAt = TimeUtil.format(next)))
        scheduler.scheduleReminder(r.id, TimeUtil.toMillis(next))
    }
}

/** Prochaine échéance strictement après « now », à partir de l'échéance précédente. */
fun nextOccurrence(from: LocalDateTime, mode: String, weekdays: String, now: LocalDateTime): LocalDateTime {
    if (mode == "DAILY") {
        var t = from.plusDays(1)
        while (!t.isAfter(now)) t = t.plusDays(1)
        return t
    }
    val days = weekdays.split(",").mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(from.dayOfWeek.value) }
    var t = from.plusDays(1)
    var guard = 0
    while ((t.dayOfWeek.value !in days || !t.isAfter(now)) && guard < 400) {
        t = t.plusDays(1)
        guard++
    }
    return t
}
