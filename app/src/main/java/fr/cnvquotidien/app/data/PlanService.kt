package fr.cnvquotidien.app.data

import fr.cnvquotidien.app.domain.Axis
import fr.cnvquotidien.app.domain.scheduler.HistoryItem
import fr.cnvquotidien.app.domain.scheduler.PlannerExercise
import fr.cnvquotidien.app.domain.scheduler.PlannerSettings
import fr.cnvquotidien.app.domain.scheduler.WeekPlanner
import fr.cnvquotidien.app.notifications.ScheduleManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random

/** Types de notification prévue. */
object PlannedKind {
    const val NORMAL = 0
    const val REPRISE = 1
    const val TEST = 2
}

/**
 * Fait le lien entre le moteur (pur), la base Room et les alarmes Android.
 * Toutes les opérations de planification passent par un verrou : pas de doublons.
 */
class PlanService(
    private val db: CnvDatabase,
    private val prefs: PrefsRepository,
    private val scheduler: ScheduleManager,
) {
    private val mutex = Mutex()

    /**
     * S'assure qu'un plan existe pour le cycle en cours (15 jours) et que les alarmes sont programmées.
     * force = true : reconstruit les propositions à venir (réglages modifiés, etc.).
     */
    suspend fun ensurePlan(force: Boolean = false) {
        mutex.withLock { doEnsure(force) }
    }

    private suspend fun doEnsure(force: Boolean) {
        val p = prefs.current()
        val now = LocalDateTime.now()
        val today = now.toLocalDate()

        var startEpoch = p.cycleStartEpochDay
        if (startEpoch < 0) {
            // Première ouverture : le premier cycle commence aujourd'hui.
            startEpoch = today.toEpochDay()
            prefs.update { it.copy(cycleStartEpochDay = startEpoch) }
        }
        val len = CYCLE_LENGTH_DAYS
        val idx = Math.floorDiv(today.toEpochDay() - startEpoch, len.toLong())
        val curStart = LocalDate.ofEpochDay(startEpoch + idx * len)

        // Une seule alarme prévue au changement de cycle : plus de tâche de fond régulière.
        val nextCycleStart = LocalDate.ofEpochDay(startEpoch + (idx + 1) * len).atTime(0, 10)
        scheduler.scheduleRollover(TimeUtil.toMillis(nextCycleStart))

        val latest = db.planDao().latestPlan()
        val sameCycle = latest != null &&
            latest.cycleStartEpochDay == curStart.toEpochDay() &&
            latest.cycleLengthDays == len

        if (sameCycle && !force) {
            scheduleAll(now)
            return
        }

        val exercises = db.exerciseDao().getAll()
        if (exercises.isEmpty()) return

        val planId = if (sameCycle) {
            latest!!.id
        } else {
            db.planDao().insertPlan(
                WeeklyPlanEntity(
                    cycleStartEpochDay = curStart.toEpochDay(),
                    cycleLengthDays = len,
                    frontRatio = 0.0, // colonne conservée, plus utilisée
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }

        // On retire les propositions normales à venir (et leurs alarmes), puis on les recalcule.
        // Les reprises et les tests ne sont jamais touchés.
        val nowLocal = TimeUtil.format(now)
        db.planDao().futurePlanned(nowLocal).forEach { scheduler.cancel(it.id) }
        db.planDao().deleteFuture(nowLocal)

        val existing = db.planDao().inPlan(planId)
            .filter { it.kind != PlannedKind.TEST }
            .groupBy { TimeUtil.parse(it.localAt).toLocalDate() }
            .mapValues { it.value.size }

        val items = WeekPlanner.plan(
            settings = p.toPlannerSettings(),
            exercises = exercises.map { it.toPlanner() },
            cycleStart = curStart,
            now = now,
            recent = recentHistory(exercises),
            existingPerDay = existing,
            rework = p.retravailler,
            rng = Random.Default,
        )
        db.planDao().insertPlanned(
            items.map {
                PlannedNotificationEntity(
                    planId = planId,
                    exerciseId = it.exerciseId,
                    localAt = TimeUtil.format(it.at),
                    minutes = it.minutes,
                )
            },
        )
        scheduleAll(now)
    }

    /** Programme (idempotent) toutes les alarmes en attente. */
    private suspend fun scheduleAll(now: LocalDateTime) {
        for (item in db.planDao().allPending()) {
            val at = TimeUtil.parse(item.localAt)
            if (at.isAfter(now)) {
                scheduler.schedule(item.id, TimeUtil.toMillis(at))
            } else if (Duration.between(at, now).toMinutes() <= 180) {
                // Légèrement en retard (téléphone éteint, etc.) : on propose quand même.
                scheduler.schedule(item.id, System.currentTimeMillis() + 5_000)
            } else {
                // Trop tard : on abandonne sans rattrapage.
                db.planDao().setStatus(item.id, "IGNORE")
            }
        }
    }

    /** Propositions réelles des 45 derniers jours, la plus récente en premier (les tests sont exclus). */
    private suspend fun recentHistory(exercises: List<ExerciseEntity>): List<HistoryItem> {
        val byId = exercises.associateBy { it.id }
        val since = System.currentTimeMillis() - 45L * 24 * 3600 * 1000
        return db.sessionDao().since(since).filter { !it.isTest && !it.isFree }.mapNotNull { s ->
            byId[s.exerciseId]?.let { HistoryItem(it.id, it.category, Axis.valueOf(it.axis)) }
        }
    }

    /** « Plus tard » : reporte la proposition de quelques heures, sans rattrapage. */
    suspend fun postpone(exerciseId: String, sessionId: Long) {
        mutex.withLock {
            if (sessionId >= 0) {
                db.sessionDao().getById(sessionId)?.let { db.sessionDao().update(it.copy(postponed = true)) }
            }
            val p = prefs.current()
            val plan = db.planDao().latestPlan() ?: return@withLock
            val ex = db.exerciseDao().getById(exerciseId) ?: return@withLock
            val now = LocalDateTime.now()
            var target = now.plusHours(3)
            val start = p.startHour.coerceIn(0, 22)
            val jitter = (0..90).random().toLong()
            if (target.hour >= p.endHour) {
                target = now.toLocalDate().plusDays(1).atTime(start, 0).plusMinutes(jitter)
            } else if (target.hour < start) {
                target = target.toLocalDate().atTime(start, 0).plusMinutes(jitter)
            }
            val id = db.planDao().insertPlanned(
                listOf(
                    PlannedNotificationEntity(
                        planId = plan.id,
                        exerciseId = ex.id,
                        localAt = TimeUtil.format(target),
                        minutes = ex.minutes,
                    ),
                ),
            ).first()
            scheduler.schedule(id, TimeUtil.toMillis(target))
        }
    }

    /**
     * « À finir plus tard » : l'exercice est reproposé UNE fois dans 2 à 5 jours, à la place d'une
     * proposition normale (il ne s'ajoute pas). Après deux reports, renvoie false : l'interface
     * demande alors à l'utilisateur de le terminer ou de le laisser de côté.
     */
    suspend fun deferResume(exerciseId: String, sessionId: Long): Boolean = mutex.withLock {
        val session = if (sessionId >= 0) db.sessionDao().getById(sessionId) else null
        val previous = session?.deferCount ?: 0
        if (previous >= 2) return@withLock false

        if (session != null) {
            db.sessionDao().update(session.copy(unfinished = true, done = false, postponed = false))
        } else {
            db.sessionDao().insert(
                ExerciseSessionEntity(
                    exerciseId = exerciseId,
                    proposedAt = System.currentTimeMillis(),
                    unfinished = true,
                ),
            )
        }

        val p = prefs.current()
        val plan = db.planDao().latestPlan() ?: return@withLock true
        val ex = db.exerciseDao().getById(exerciseId) ?: return@withLock true
        val now = LocalDateTime.now()

        val activeDays = p.activeDays.map { DayOfWeek.of(it) }.toSet()
        val dayOffsets = (2..5).filter { now.toLocalDate().plusDays(it.toLong()).dayOfWeek in activeDays }
            .ifEmpty { (2..5).toList() }
        val start = p.startHour.coerceIn(0, 22)
        val end = p.endHour.coerceIn(start + 1, 23)
        val minuteOfDay = (start * 60..(end * 60 - 30)).random()
        val target = now.toLocalDate().plusDays(dayOffsets.random().toLong())
            .atTime(minuteOfDay / 60, minuteOfDay % 60)

        // À la place d'une proposition normale : on en retire une au hasard.
        val replaceable = db.planDao().futurePlanned(TimeUtil.format(now))
        replaceable.randomOrNull()?.let {
            scheduler.cancel(it.id)
            db.planDao().setStatus(it.id, "IGNORE")
        }

        val id = db.planDao().insertPlanned(
            listOf(
                PlannedNotificationEntity(
                    planId = plan.id,
                    exerciseId = ex.id,
                    localAt = TimeUtil.format(target),
                    minutes = ex.minutes,
                    kind = PlannedKind.REPRISE,
                    deferCount = previous + 1,
                ),
            ),
        ).first()
        scheduler.schedule(id, TimeUtil.toMillis(target))
        true
    }

    /**
     * Tire un exercice au hasard (exercice libre, ou remplacement d'un exercice proposé).
     * Mêmes principes que la planification : part sur soi / relationnel, on évite ce qui a été vu récemment.
     */
    suspend fun suggestNow(exclude: String? = null): String? {
        val p = prefs.current()
        val all = db.exerciseDao().getAll().filter { it.id != exclude }
        if (all.isEmpty()) return null
        val recentIds = db.sessionDao().since(System.currentTimeMillis() - 14L * 24 * 3600 * 1000)
            .filter { !it.isTest && !it.isFree }.map { it.exerciseId }.toSet()
        val axis = if (Random.nextDouble() < p.soiPercent / 100.0) "SOI" else "DIALOGUE"
        val pool = all.filter { it.axis == axis && it.id !in recentIds }
            .ifEmpty { all.filter { it.axis == axis } }
            .ifEmpty { all }
        return pool.random().id
    }

    /**
     * « Changer d'exercice » : l'exercice proposé est laissé de côté (ni compté, ni considéré comme ignoré,
     * il reviendra plus tard dans la rotation) et un autre est tiré au hasard.
     * Renvoie (identifiant du nouvel exercice, identifiant de la nouvelle séance).
     */
    suspend fun swapProposal(exerciseId: String, sessionId: Long): Pair<String, Long>? {
        val newId = suggestNow(exclude = exerciseId) ?: return null
        val old = if (sessionId >= 0) db.sessionDao().getById(sessionId) else null
        if (old != null) db.sessionDao().update(old.copy(swapped = true, postponed = false))
        val newSession = db.sessionDao().insert(
            ExerciseSessionEntity(
                exerciseId = newId,
                plannedId = old?.plannedId,
                proposedAt = System.currentTimeMillis(),
                isTest = old?.isTest ?: false,
            ),
        )
        return newId to newSession
    }
}

private fun Prefs.toPlannerSettings() = PlannerSettings(
    exercisesPerWeek = exercisesPerWeek,
    maxPerDay = maxPerDay,
    startHour = startHour,
    endHour = endHour,
    unpredictability = unpredictability / 100.0,
    activeDays = activeDays.map { DayOfWeek.of(it) }.toSet(),
    maxLevel = 3,
    soiShare = soiPercent / 100.0,
    cycleLengthDays = CYCLE_LENGTH_DAYS,
    windows = if (scheduleMode == "CUSTOM") windows else emptyList(),
)

private fun ExerciseEntity.toPlanner() =
    PlannerExercise(id, Axis.valueOf(axis), category, level, minutes)
