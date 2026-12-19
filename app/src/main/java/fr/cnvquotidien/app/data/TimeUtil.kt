package fr.cnvquotidien.app.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Les horaires planifiés sont stockés en "heure du mur" (texte AAAA-MM-JJTHH:mm).
 * On les convertit en instant absolu au moment de programmer l'alarme : ainsi un changement
 * d'heure ou de fuseau ne décale pas l'horaire vécu par l'utilisateur.
 */
object TimeUtil {
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    fun format(t: LocalDateTime): String = t.format(fmt)
    fun parse(s: String): LocalDateTime = LocalDateTime.parse(s, fmt)
    fun toMillis(t: LocalDateTime): Long = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    fun fromMillis(ms: Long): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())
}
