package fr.cnvquotidien.app

import fr.cnvquotidien.app.data.Prefs
import fr.cnvquotidien.app.data.nextRandomSortie
import fr.cnvquotidien.app.data.nextRegularSortie
import fr.cnvquotidien.app.data.nextSortie
import fr.cnvquotidien.app.data.sortieRandomRangeDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random

class SortieTest {
    // Le 12 décembre 2026 est un samedi, le deuxième du mois.
    private val samedi = LocalDate.of(2026, 12, 12)

    @Test
    fun chaqueSemaine() {
        val now = LocalDateTime.of(2026, 12, 12, 9, 0)
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 0), nextSortie(6, 600, "WEEKLY", 0, now))
        val apres = LocalDateTime.of(2026, 12, 12, 11, 0)
        assertEquals(LocalDateTime.of(2026, 12, 19, 10, 0), nextSortie(6, 600, "WEEKLY", 0, apres))
    }

    @Test
    fun toutesLesDeuxSemaines() {
        val now = LocalDateTime.of(2026, 12, 13, 9, 0)
        assertEquals(
            LocalDateTime.of(2026, 12, 26, 10, 0),
            nextSortie(6, 600, "BIWEEKLY", samedi.toEpochDay(), now),
        )
    }

    @Test
    fun chaqueMoisLeMemeRang() {
        val now = LocalDateTime.of(2026, 12, 13, 9, 0)
        // Deuxième samedi de janvier 2027 : le 9
        assertEquals(
            LocalDateTime.of(2027, 1, 9, 10, 0),
            nextSortie(6, 600, "MONTHLY", samedi.toEpochDay(), now),
        )
    }

    @Test
    fun regulierUneFoisEtJoursEtMois() {
        val now = LocalDateTime.of(2026, 12, 13, 9, 0)
        assertNull(nextRegularSortie("ONCE", setOf(6), 600, 1, "WEEKS", samedi.toEpochDay(), now))
        assertEquals(
            LocalDateTime.of(2026, 12, 15, 10, 0),
            nextRegularSortie("REPEAT", setOf(6), 600, 3, "DAYS", samedi.toEpochDay(), now),
        )
        assertEquals(
            LocalDateTime.of(2027, 1, 12, 10, 0),
            nextRegularSortie("REPEAT", setOf(6), 600, 1, "MONTHS", samedi.toEpochDay(), now),
        )
        // Plusieurs jours (mardi = 2, samedi = 6) toutes les 2 semaines à partir de la semaine du 12 déc.
        assertEquals(
            LocalDateTime.of(2026, 12, 22, 10, 0),
            nextRegularSortie("REPEAT", setOf(2, 6), 600, 2, "WEEKS", samedi.toEpochDay(), now),
        )
    }

    @Test
    fun aleatoireAutourDe() {
        assertEquals(10 to 18, sortieRandomRangeDays(2, "WEEKS"))
        assertEquals(22 to 38, sortieRandomRangeDays(1, "MONTHS"))
        val now = LocalDateTime.of(2026, 12, 13, 9, 0)
        val p = Prefs(startHour = 8, endHour = 20)
        val rng = Random(42)
        repeat(20) {
            val next = nextRandomSortie(2, "WEEKS", p, now, rng)
            val days = ChronoUnit.DAYS.between(now.toLocalDate(), next.toLocalDate())
            assertTrue(days in 10L..18L)
            assertTrue(next.hour in 8..20)
        }
    }
}
