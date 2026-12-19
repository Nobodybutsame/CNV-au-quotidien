package fr.cnvquotidien.app

import fr.cnvquotidien.app.data.ExerciseCatalog
import fr.cnvquotidien.app.domain.Axis
import fr.cnvquotidien.app.domain.scheduler.HistoryItem
import fr.cnvquotidien.app.domain.scheduler.PlannedItem
import fr.cnvquotidien.app.domain.scheduler.PlannerExercise
import fr.cnvquotidien.app.domain.scheduler.PlannerSettings
import fr.cnvquotidien.app.domain.scheduler.WeekPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.random.Random

class WeekPlannerTest {
    private val catalog = ExerciseCatalog.all.map {
        PlannerExercise(it.id, Axis.valueOf(it.axis), it.category, it.level, it.minutes)
    }
    private val byId = catalog.associateBy { it.id }
    private val monday = LocalDate.of(2026, 11, 30)
    private val cycleOpening = monday.atTime(7, 0)
    private val seeds = 1..120

    private fun plan(
        seed: Int,
        settings: PlannerSettings = PlannerSettings(),
        now: LocalDateTime = cycleOpening,
        recent: List<HistoryItem> = emptyList(),
        existing: Map<LocalDate, Int> = emptyMap(),
        rework: Set<String> = emptySet(),
    ): List<PlannedItem> =
        WeekPlanner.plan(settings, catalog, monday, now, recent, existing, rework, Random(seed))

    @Test
    fun catalogueEstCoherent() {
        val all = ExerciseCatalog.all
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.size >= 59)
        assertTrue(all.all { it.level in 1..3 })
        assertTrue(all.all { it.axis == "SOI" || it.axis == "DIALOGUE" })
        assertTrue(all.all { it.instruction.isNotBlank() && it.title.isNotBlank() })
    }

    @Test
    fun seulsCertainsExercicesSurSoiOntUneDuree() {
        val all = ExerciseCatalog.all
        assertTrue(all.filter { it.axis == "DIALOGUE" }.all { it.minutes == 0 })
        assertTrue(all.filter { it.id in setOf("soi-02", "soi-06", "soi-07") }.all { it.minutes == 0 })
        assertTrue(all.count { it.minutes > 0 } >= 5)
    }

    @Test
    fun leNombreDExercicesSuitLeReglage() {
        val counts = seeds.map { plan(it).size }
        val mean = counts.average()
        // 7 par semaine sur 15 jours = 15 environ
        assertTrue("moyenne $mean", mean in 11.0..17.0)
        assertTrue(counts.all { it <= 30 })
    }

    @Test
    fun plusDExercicesQuandLeReglageAugmente() {
        val low = seeds.map { plan(it, PlannerSettings(exercisesPerWeek = 3)).size }.average()
        val high = seeds.map { plan(it, PlannerSettings(exercisesPerWeek = 14)).size }.average()
        assertTrue("faible $low, élevé $high", high > low * 2)
    }

    @Test
    fun maximumParJourRespecte() {
        for (s in seeds) {
            val perDay = plan(s).groupBy { it.at.toLocalDate() }.mapValues { it.value.size }
            assertTrue(perDay.values.all { it <= 2 })
        }
    }

    @Test
    fun horairesDansLaPlageAutorisee() {
        for (s in seeds) {
            assertTrue(plan(s).all { it.at.hour in 8..19 || (it.at.hour == 20 && it.at.minute == 0) })
        }
    }

    @Test
    fun joursInactifsRespectes() {
        val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        for (s in seeds) {
            assertTrue(plan(s, PlannerSettings(activeDays = weekdays)).all { it.at.dayOfWeek in weekdays })
        }
    }

    @Test
    fun rienAvantLeMomentPresent() {
        val now = monday.plusDays(4).atTime(15, 0)
        for (s in seeds) {
            assertTrue(plan(s, now = now).all { !it.at.isBefore(now.plusMinutes(30)) })
        }
    }

    @Test
    fun pasDeRattrapageEnFinDeCycle() {
        val now = monday.plusDays(14).atTime(18, 0)
        for (s in seeds) {
            assertTrue(plan(s, now = now).size <= 2)
        }
    }

    @Test
    fun pasDeRepetitionDansUnMemePlan() {
        for (s in seeds) {
            val ids = plan(s).map { it.exerciseId }
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    @Test
    fun auPlusUnExerciceATempsDedieParJourEtUnTiersDuTotal() {
        for (s in seeds) {
            val items = plan(s)
            val dedicated = items.filter { byId.getValue(it.exerciseId).dedicated }
            assertTrue(dedicated.groupBy { it.at.toLocalDate() }.values.all { it.size <= 1 })
            assertTrue(dedicated.size <= maxOf(1, ceil(items.size / 3.0).toInt()))
        }
    }

    @Test
    fun partTravailSurSoiAutourDeTrenteParCent() {
        var soi = 0
        var total = 0
        for (s in seeds) {
            for (item in plan(s)) {
                total++
                if (byId.getValue(item.exerciseId).axis == Axis.SOI) soi++
            }
        }
        val share = soi.toDouble() / total
        assertTrue("part sur soi $share", share in 0.15..0.45)
    }

    @Test
    fun exercicesDejaProposesCompteNtDansLeMaximumDuJour() {
        for (s in seeds) {
            val items = plan(s, existing = mapOf(monday to 2))
            assertFalse(items.any { it.at.toLocalDate() == monday })
        }
    }

    @Test
    fun sansImprevisibiliteLesHorairesSontRegulier() {
        val settings = PlannerSettings(unpredictability = 0.0, maxPerDay = 1)
        for (s in seeds) {
            assertTrue(plan(s, settings).all { it.at.hour == 14 && it.at.minute == 0 })
        }
    }

    @Test
    fun avecImprevisibiliteLesJoursSontInegaux() {
        val settings = PlannerSettings(unpredictability = 1.0)
        var sawTwoInADay = false
        var sawEmptyDay = false
        for (s in seeds) {
            val perDay = plan(s, settings).groupBy { it.at.toLocalDate() }.mapValues { it.value.size }
            if (perDay.values.any { it == 2 }) sawTwoInADay = true
            if (perDay.size < 15) sawEmptyDay = true
        }
        assertTrue(sawTwoInADay)
        assertTrue(sawEmptyDay)
    }

    @Test
    fun cycleDeQuinzeJoursCouvreToutLeCycle() {
        val end = monday.plusDays(15).atStartOfDay()
        var beyondWeek = false
        for (s in seeds) {
            val items = plan(s)
            assertTrue(items.all { it.at.isBefore(end) })
            if (items.any { it.at.toLocalDate().isAfter(monday.plusDays(7)) }) beyondWeek = true
        }
        assertTrue(beyondWeek)
    }

    @Test
    fun plagesPersonnellesRespectees() {
        val settings = PlannerSettings(windows = listOf(480 to 570, 720 to 810))
        for (seed in seeds) {
            for (item in plan(seed, settings)) {
                val m = item.at.hour * 60 + item.at.minute
                assertTrue("heure $m", m in 480..570 || m in 720..810)
            }
        }
    }
}
