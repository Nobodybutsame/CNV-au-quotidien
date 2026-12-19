package fr.cnvquotidien.app.domain.scheduler

import fr.cnvquotidien.app.domain.Axis
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

/** minutes = 0 : exercice sans durée (à pratiquer quand l'occasion se présente). minutes > 0 : temps dédié. */
data class PlannerExercise(
    val id: String,
    val axis: Axis,
    val category: String,
    val level: Int,
    val minutes: Int,
) {
    val dedicated: Boolean get() = minutes > 0
}

data class PlannerSettings(
    val exercisesPerWeek: Int = 7,
    val maxPerDay: Int = 2,
    val startHour: Int = 8,
    val endHour: Int = 20,
    val unpredictability: Double = 0.7,
    val activeDays: Set<DayOfWeek> = DayOfWeek.values().toSet(),
    val maxLevel: Int = 3, // le niveau n'est plus un réglage : tous les exercices sont éligibles
    val soiShare: Double = 0.30,
    val cycleLengthDays: Int = 15,
    val windows: List<Pair<Int, Int>> = emptyList(), // plages personnelles (minutes depuis minuit) ; vide = mode aléatoire
)

data class PlannedItem(val exerciseId: String, val at: LocalDateTime, val minutes: Int)

/** Une proposition passée, la plus récente en premier dans la liste. */
data class HistoryItem(val exerciseId: String, val category: String, val axis: Axis)

/**
 * Moteur de planification : fonction pure, sans Android, testable seule.
 *
 *  - le nombre d'exercices est celui du réglage « par semaine », ramené à un cycle de 15 jours ;
 *  - on ne planifie que le temps restant du cycle : un exercice ignoré ne crée aucune dette ;
 *  - pas de règle « plus en début de cycle » : la répartition est aléatoire ;
 *  - jours inégaux (parfois 0, parfois 2) et horaires variables, selon l'imprévisibilité ;
 *  - au plus un exercice à temps dédié par jour, et au plus un tiers de la sélection ;
 *  - un exercice ne revient qu'après que les autres sont passés (le moins récent d'abord) ;
 *  - les exercices « à retravailler » reviennent un peu plus souvent ;
 *  - équilibre sur soi / relationnel autour du réglage, pas deux fois la même catégorie de suite.
 */
object WeekPlanner {
    private const val MIN_GAP_MINUTES = 120L
    private const val MIN_SLICE_MINUTES = 30L
    private const val REWORK_PROBABILITY = 0.25

    private class Slice(val date: LocalDate, val from: LocalDateTime, val to: LocalDateTime)
    private class Placed(val at: LocalDateTime)

    private fun key(t: LocalDateTime): Long = t.toEpochSecond(ZoneOffset.UTC)

    fun plan(
        settings: PlannerSettings,
        exercises: List<PlannerExercise>,
        cycleStart: LocalDate,
        now: LocalDateTime,
        recent: List<HistoryItem>,
        existingPerDay: Map<LocalDate, Int>,
        rework: Set<String>,
        rng: Random,
    ): List<PlannedItem> {
        val len = settings.cycleLengthDays
        val cycleStartTime = cycleStart.atStartOfDay()
        val cycleEnd = cycleStart.plusDays(len.toLong()).atStartOfDay()
        val startHour = settings.startHour.coerceIn(0, 22)
        val endHour = settings.endHour.coerceIn(startHour + 1, 23)
        val earliest = now.plusMinutes(30)
        val custom = settings.windows.isNotEmpty()
        // Mode « plages » : l'imprévisibilité n'existe plus, l'heure est tirée au hasard dans chaque plage.
        val u = if (custom) 0.7 else settings.unpredictability.coerceIn(0.0, 1.0)

        // 1. Jours éligibles, avec quelques jours sans exercice selon l'imprévisibilité.
        var dates = (0 until len).map { cycleStart.plusDays(it.toLong()) }
            .filter { it.dayOfWeek in settings.activeDays }
        val kept = dates.filter { rng.nextDouble() >= 0.12 * u }
        if (kept.size >= minOf(3, dates.size)) dates = kept

        // 2. Un créneau par jour : de l'heure de début à l'heure de fin (ou de maintenant à l'heure de fin).
        val slices = ArrayList<Slice>()
        for (date in dates) {
            if (custom) {
                for ((a, b) in settings.windows) {
                    val from = date.atStartOfDay().plusMinutes(a.toLong())
                    val to = date.atStartOfDay().plusMinutes(b.toLong())
                    val lo = if (earliest.isAfter(from)) earliest else from
                    if (Duration.between(lo, to).toMinutes() >= MIN_SLICE_MINUTES) slices.add(Slice(date, lo, to))
                }
            } else {
                val dayStart = date.atTime(startHour, 0)
                val dayEnd = date.atTime(endHour, 0)
                val lo = if (earliest.isAfter(dayStart)) earliest else dayStart
                if (Duration.between(lo, dayEnd).toMinutes() >= MIN_SLICE_MINUTES) slices.add(Slice(date, lo, dayEnd))
            }
        }

        // 3. Nombre d'exercices : proportionnel au temps restant du cycle (aucune dette).
        val totalMinutes = Duration.between(cycleStartTime, cycleEnd).toMinutes().toDouble()
        val from = if (now.isAfter(cycleStartTime)) now else cycleStartTime
        val remainingMinutes = maxOf(0L, Duration.between(from, cycleEnd).toMinutes()).toDouble()
        val expected = settings.exercisesPerWeek * len / 7.0 * (remainingMinutes / totalMinutes)
        val whole = expected.toInt()
        val target = whole + if (rng.nextDouble() < expected - whole) 1 else 0

        // 4. Placement : jour le moins chargé d'abord, plus ou moins de hasard selon l'imprévisibilité.
        val dayCount = HashMap<LocalDate, Int>(existingPerDay)
        val dayTimes = HashMap<LocalDate, MutableList<LocalDateTime>>()
        val placed = ArrayList<Placed>()
        repeat(target) {
            val ordered = slices
                .filter { (dayCount[it.date] ?: 0) < settings.maxPerDay }
                .map { it to ((dayCount[it.date] ?: 0) + u * 3.0 * rng.nextDouble()) }
                .sortedBy { it.second }
                .map { it.first }
            var done = false
            for (slice in ordered) {
                if (done) break
                val span = Duration.between(slice.from, slice.to).toMinutes()
                val others = dayTimes[slice.date] ?: emptyList<LocalDateTime>()
                for (attempt in 0 until 20) {
                    val amplitude = if (attempt == 0 && !custom) u else 1.0
                    val frac = (0.5 + (rng.nextDouble() - 0.5) * amplitude).coerceIn(0.05, 0.95)
                    val at = slice.from.plusMinutes((span * frac).toLong())
                    if (others.all { abs(Duration.between(it, at).toMinutes()) >= MIN_GAP_MINUTES }) {
                        dayCount[slice.date] = (dayCount[slice.date] ?: 0) + 1
                        dayTimes.getOrPut(slice.date) { ArrayList() }.add(at)
                        placed.add(Placed(at))
                        done = true
                        break
                    }
                }
            }
        }

        // 5. Choix des exercices.
        val base = exercises.filter { it.level <= settings.maxLevel }
        val lastSeen = HashMap<String, Int>()
        recent.forEachIndexed { i, h -> if (h.exerciseId !in lastSeen) lastSeen[h.exerciseId] = i }
        val usedIds = HashSet<String>()
        val recentEight = recent.take(8).map { it.exerciseId }.toSet()
        var soiCount = recent.take(40).count { it.axis == Axis.SOI }.toDouble()
        var totalCount = recent.take(40).size.toDouble()
        var lastCategory: String? = recent.firstOrNull()?.category
        val dedicatedCap = maxOf(1, ceil(placed.size / 3.0).toInt())
        var dedicatedCount = 0
        val dedicatedDays = HashSet<LocalDate>()
        val result = ArrayList<PlannedItem>()

        for (p in placed.sortedBy { key(it.at) }) {
            val canDedicated = dedicatedCount < dedicatedCap && p.at.toLocalDate() !in dedicatedDays
            val allowed = base.filter { canDedicated || !it.dedicated }

            val share = if (totalCount > 0) soiCount / totalCount else settings.soiShare
            val pSoi = (settings.soiShare + (settings.soiShare - share) * 1.5).coerceIn(0.05, 0.8)
            val axis = if (rng.nextDouble() < pSoi) Axis.SOI else Axis.DIALOGUE

            var candidates = allowed.filter { it.axis == axis && it.id !in usedIds }
            if (candidates.isEmpty()) candidates = allowed.filter { it.id !in usedIds }
            if (candidates.isEmpty()) candidates = allowed
            if (candidates.isEmpty()) continue

            val otherCategory = candidates.filter { it.category != lastCategory }
            if (otherCategory.isNotEmpty()) candidates = otherCategory

            val reworkPool = candidates.filter { it.id in rework && it.id !in recentEight }
            val chosen = if (reworkPool.isNotEmpty() && rng.nextDouble() < REWORK_PROBABILITY) {
                reworkPool[rng.nextInt(reworkPool.size)]
            } else {
                // Les exercices jamais proposés d'abord, puis les plus anciennement proposés.
                val ranked = candidates.sortedByDescending { lastSeen[it.id] ?: 100_000 }.take(5)
                ranked[rng.nextInt(ranked.size)]
            }

            usedIds.add(chosen.id)
            lastCategory = chosen.category
            totalCount += 1
            if (chosen.axis == Axis.SOI) soiCount += 1
            if (chosen.dedicated) {
                dedicatedCount++
                dedicatedDays.add(p.at.toLocalDate())
            }
            result.add(PlannedItem(chosen.id, p.at, chosen.minutes))
        }
        return result.sortedBy { key(it.at) }
    }
}
