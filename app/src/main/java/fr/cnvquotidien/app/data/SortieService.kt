package fr.cnvquotidien.app.data

import fr.cnvquotidien.app.notifications.ScheduleManager
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Rappel « Sortie CNV » : un moment pour pratiquer la CNV avec quelqu'un.
 * Deux modes :
 *  - RANDOM (« Autour de X jours/semaines/mois ») : délai aléatoire autour de la durée choisie ;
 *  - REGULAR : date précise, une fois ou tous les X jours/semaines/mois.
 */
class SortieService(
    private val prefs: PrefsRepository,
    private val scheduler: ScheduleManager,
) {
    suspend fun reschedule(forceNewRandom: Boolean = false) {
        val p = prefs.current()
        if (!p.sortieEnabled) {
            scheduler.cancelSortie()
            return
        }
        val now = LocalDateTime.now()
        if (p.sortieMode == "RANDOM") {
            val existing = if (forceNewRandom || p.sortieScheduledAt.isBlank()) {
                null
            } else {
                runCatching { TimeUtil.parse(p.sortieScheduledAt) }.getOrNull()?.takeIf { it.isAfter(now) }
            }
            val next = existing ?: nextRandomSortie(p.sortieRandomEvery, p.sortieRandomUnit, p, now).also { chosen ->
                val formatted = TimeUtil.format(chosen)
                prefs.update { it.copy(sortieScheduledAt = formatted) }
            }
            scheduler.scheduleSortie(TimeUtil.toMillis(next))
            return
        }

        val anchor = if (p.sortieAnchorEpochDay >= 0) {
            p.sortieAnchorEpochDay
        } else {
            firstOccurrenceDate(p.sortieDays.firstOrNull() ?: p.sortieDay, p.sortieMinutes, now).toEpochDay()
        }
        val next = nextRegularSortie(
            kind = p.sortieRegularKind,
            days = p.sortieDays,
            minutes = p.sortieMinutes,
            every = p.sortieEvery,
            unit = p.sortieUnit,
            anchorEpochDay = anchor,
            now = now,
        )
        if (next == null) {
            prefs.update { it.copy(sortieEnabled = false) }
            scheduler.cancelSortie()
        } else {
            scheduler.scheduleSortie(TimeUtil.toMillis(next))
        }
    }

    suspend fun afterFired() {
        reschedule(forceNewRandom = true)
    }
}

/** Première date, à partir d'aujourd'hui, qui tombe le bon jour de la semaine à l'heure choisie. */
fun firstOccurrenceDate(day: Int, minutes: Int, now: LocalDateTime): LocalDate {
    val time = LocalTime.of(minutes / 60, minutes % 60)
    var d = now.toLocalDate()
    var guard = 0
    while ((d.dayOfWeek.value != day || !d.atTime(time).isAfter(now)) && guard < 15) {
        d = d.plusDays(1)
        guard++
    }
    return d
}

/** Fourchette (minJours, maxJours) autour de la durée moyenne choisie (± 25 % environ). */
fun sortieRandomRangeDays(every: Int, unit: String): Pair<Int, Int> {
    val n = every.coerceAtLeast(1)
    val avg = when (unit) {
        "DAYS" -> n.toDouble()
        "MONTHS" -> n * 30.0
        else -> n * 7.0
    }
    val center = avg.roundToInt().coerceAtLeast(1)
    val spread = (avg * 0.25).roundToInt()
    val minDays = (center - spread).coerceAtLeast(1)
    val maxDays = (center + spread).coerceAtLeast(minDays)
    return minDays to maxDays
}

/** Tire une date et une heure au hasard autour de la durée choisie, dans les horaires habituels. */
fun nextRandomSortie(
    every: Int,
    unit: String,
    prefs: Prefs,
    now: LocalDateTime,
    rng: Random = Random.Default,
): LocalDateTime {
    val (minDays, maxDays) = sortieRandomRangeDays(every, unit)
    val days = if (maxDays > minDays) rng.nextInt(minDays, maxDays + 1) else minDays
    val date = now.toLocalDate().plusDays(days.toLong())
    val minuteOfDay = pickRandomMinute(prefs, rng)
    return date.atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
}

private fun pickRandomMinute(prefs: Prefs, rng: Random): Int {
    if (prefs.scheduleMode == "CUSTOM" && prefs.windows.isNotEmpty()) {
        val (a, b) = prefs.windows[rng.nextInt(prefs.windows.size)]
        val lo = a.coerceIn(0, 23 * 60 + 59)
        val hi = b.coerceIn(lo, 23 * 60 + 59)
        return if (hi > lo) rng.nextInt(lo, hi + 1) else lo
    }
    val lo = (prefs.startHour * 60).coerceIn(0, 23 * 60 + 59)
    val hi = (prefs.endHour * 60).coerceIn(lo, 23 * 60 + 59)
    return if (hi > lo) rng.nextInt(lo, hi + 1) else lo
}

/**
 * Prochaine sortie en mode régulier après « now », ou null si une sortie « ONCE » est passée.
 *  - ONCE : uniquement à la date d'ancrage ;
 *  - DAYS : tous les [every] jours à partir de la date d'ancrage ;
 *  - WEEKS : toutes les [every] semaines sur les jours [days] cochés ;
 *  - MONTHS : tous les [every] mois, le même jour du mois que l'ancrage (borné à la fin du mois).
 */
fun nextRegularSortie(
    kind: String,
    days: Set<Int>,
    minutes: Int,
    every: Int,
    unit: String,
    anchorEpochDay: Long,
    now: LocalDateTime,
): LocalDateTime? {
    val time = LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
    val anchor = LocalDate.ofEpochDay(anchorEpochDay)
    if (kind == "ONCE") {
        val at = anchor.atTime(time)
        return if (at.isAfter(now)) at else null
    }
    val step = every.coerceAtLeast(1)
    return when (unit) {
        "DAYS" -> {
            var d = anchor
            val today = now.toLocalDate()
            if (d.isBefore(today)) {
                val diff = ChronoUnit.DAYS.between(d, today)
                val jumps = diff / step
                d = d.plusDays(jumps * step)
            }
            var guard = 0
            while (!d.atTime(time).isAfter(now) && guard < 5000) {
                d = d.plusDays(step.toLong())
                guard++
            }
            d.atTime(time)
        }
        "MONTHS" -> {
            var ym = YearMonth.from(anchor)
            val targetDay = anchor.dayOfMonth
            for (i in 0 until 240) {
                val d = ym.atDay(targetDay.coerceAtMost(ym.lengthOfMonth()))
                if (!d.isBefore(anchor) && d.atTime(time).isAfter(now)) return d.atTime(time)
                ym = ym.plusMonths(step.toLong())
            }
            now.plusMonths(step.toLong())
        }
        else -> {
            val chosen = days.ifEmpty { setOf(anchor.dayOfWeek.value) }
            val anchorMonday = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            var d = if (anchor.isAfter(now.toLocalDate())) anchor else now.toLocalDate()
            for (i in 0 until 3660) {
                val dMonday = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val weeksBetween = ChronoUnit.DAYS.between(anchorMonday, dMonday) / 7
                if (weeksBetween >= 0 && weeksBetween % step == 0L && d.dayOfWeek.value in chosen && d.atTime(time).isAfter(now)) {
                    return d.atTime(time)
                }
                d = d.plusDays(1)
            }
            now.plusWeeks(step.toLong())
        }
    }
}

/** Compatibilité avec les appels existants (tests). */
fun nextSortie(day: Int, minutes: Int, mode: String, anchorEpochDay: Long, now: LocalDateTime): LocalDateTime {
    val time = LocalTime.of(minutes / 60, minutes % 60)
    if (mode == "BIWEEKLY") {
        return nextRegularSortie("REPEAT", setOf(day), minutes, 2, "WEEKS", anchorEpochDay, now)!!
    }
    if (mode == "MONTHLY") {
        val anchor = LocalDate.ofEpochDay(anchorEpochDay)
        val dow = DayOfWeek.of(day)
        val ordinal = (anchor.dayOfMonth - 1) / 7 + 1
        var ym = YearMonth.from(anchor)
        for (i in 0 until 48) {
            val date = if (ordinal >= 5) {
                ym.atEndOfMonth().with(TemporalAdjusters.lastInMonth(dow))
            } else {
                ym.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dow))
            }
            if (date.atTime(time).isAfter(now)) return date.atTime(time)
            ym = ym.plusMonths(1)
        }
        return now.plusMonths(1)
    }
    return firstOccurrenceDate(day, minutes, now).atTime(time)
}
