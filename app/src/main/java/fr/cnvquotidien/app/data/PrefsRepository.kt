package fr.cnvquotidien.app.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Durée d'un cycle de planification : fixe, non réglable. */
const val CYCLE_LENGTH_DAYS = 15

/** Réglages de l'utilisateur. */
data class Prefs(
    val exercisesPerWeek: Int = 7,
    val maxPerDay: Int = 2,
    val sessionMinutes: Int = 15, // temps par séance, affiché pour les exercices sur soi à temps dédié
    val startHour: Int = 8,
    val endHour: Int = 20,
    val unpredictability: Int = 70, // 0 à 100
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // 1 = lundi ... 7 = dimanche
    val soiPercent: Int = 30,
    val themeMode: String = "auto", // auto, clair, sombre
    val cycleStartEpochDay: Long = -1L,
    val retravailler: Set<String> = emptySet(),
    val notifAsked: Boolean = false,
    val onboardingDone: Boolean = false,
    val onboardingVersion: Int = 0,
    val scheduleMode: String = "RANDOM", // RANDOM : début, fin, imprévisibilité ; CUSTOM : plages personnelles
    val windows: List<Pair<Int, Int>> = emptyList(), // plages en minutes depuis minuit
    val sortieEnabled: Boolean = false, // rappel « Sortie CNV », désactivé par défaut
    val sortieMode: String = "RANDOM", // RANDOM (« Autour de… ») ou REGULAR (à date / rythme fixe)
    val sortieDay: Int = 6, // conservé pour compatibilité ; voir sortieDays
    val sortieDays: Set<Int> = setOf(6), // jours choisis en mode régulier par semaines
    val sortieMinutes: Int = 600, // heure en minutes depuis minuit (mode régulier)
    val sortieRepeat: String = "WEEKLY", // conservé pour compatibilité
    val sortieRegularKind: String = "REPEAT", // ONCE ou REPEAT
    val sortieEvery: Int = 1, // fréquence du mode régulier
    val sortieUnit: String = "WEEKS", // DAYS, WEEKS ou MONTHS
    val sortieAnchorEpochDay: Long = -1L, // date de départ en mode régulier
    val sortieRandomEvery: Int = 2, // durée moyenne du mode aléatoire (« Autour de… »)
    val sortieRandomUnit: String = "WEEKS", // DAYS, WEEKS ou MONTHS
    val sortieScheduledAt: String = "", // prochaine échéance déjà tirée en mode aléatoire (yyyy-MM-dd'T'HH:mm)
)

private val Context.cnvDataStore by preferencesDataStore(name = "cnv_prefs")

private object K {
    val PER_WEEK = intPreferencesKey("exercises_per_week")
    val PER_DAY = intPreferencesKey("max_per_day")
    val SESSION_MIN = intPreferencesKey("session_minutes")
    val START = intPreferencesKey("start_hour")
    val END = intPreferencesKey("end_hour")
    val UNPRED = intPreferencesKey("unpredictability")
    val DAYS = stringSetPreferencesKey("active_days")
    val SOI = intPreferencesKey("soi_percent")
    val THEME = stringPreferencesKey("theme_mode")
    val CYCLE_START = longPreferencesKey("cycle_start")
    val REWORK = stringSetPreferencesKey("retravailler")
    val ASKED = booleanPreferencesKey("notif_asked")
    val ONBOARDING = booleanPreferencesKey("onboarding_done")
    val ONBOARDING_VER = intPreferencesKey("onboarding_version")
    val SCHEDULE_MODE = stringPreferencesKey("schedule_mode")
    val WINDOWS = stringPreferencesKey("windows")
    val SORTIE_ON = booleanPreferencesKey("sortie_on")
    val SORTIE_MODE = stringPreferencesKey("sortie_mode")
    val SORTIE_DAY = intPreferencesKey("sortie_day")
    val SORTIE_DAYS = stringSetPreferencesKey("sortie_days")
    val SORTIE_MIN = intPreferencesKey("sortie_minutes")
    val SORTIE_REPEAT = stringPreferencesKey("sortie_repeat")
    val SORTIE_REG_KIND = stringPreferencesKey("sortie_regular_kind")
    val SORTIE_EVERY = intPreferencesKey("sortie_every")
    val SORTIE_UNIT = stringPreferencesKey("sortie_unit")
    val SORTIE_ANCHOR = longPreferencesKey("sortie_anchor")
    val SORTIE_RND_EVERY = intPreferencesKey("sortie_random_every")
    val SORTIE_RND_UNIT = stringPreferencesKey("sortie_random_unit")
    val SORTIE_SCHEDULED = stringPreferencesKey("sortie_scheduled_at")
}

private fun parseWindows(s: String?): List<Pair<Int, Int>> =
    s.orEmpty().split(";").mapNotNull { part ->
        val ab = part.split("-")
        val a = ab.getOrNull(0)?.toIntOrNull()
        val b = ab.getOrNull(1)?.toIntOrNull()
        if (a != null && b != null) a to b else null
    }

private fun Preferences.toPrefs(): Prefs {
    val d = Prefs()
    val obDone = this[K.ONBOARDING] ?: (this[K.CYCLE_START] != null)
    val legacyRepeat = this[K.SORTIE_REPEAT] ?: d.sortieRepeat
    val legacyEvery = when (legacyRepeat) {
        "BIWEEKLY" -> 2
        else -> 1
    }
    val legacyUnit = when (legacyRepeat) {
        "MONTHLY" -> "MONTHS"
        else -> "WEEKS"
    }
    val legacyDay = this[K.SORTIE_DAY] ?: d.sortieDay
    val days = this[K.SORTIE_DAYS]?.mapNotNull { it.toIntOrNull() }?.toSet()?.takeIf { it.isNotEmpty() }
        ?: setOf(legacyDay)
    return Prefs(
        exercisesPerWeek = this[K.PER_WEEK] ?: d.exercisesPerWeek,
        maxPerDay = this[K.PER_DAY] ?: d.maxPerDay,
        sessionMinutes = this[K.SESSION_MIN] ?: d.sessionMinutes,
        startHour = this[K.START] ?: d.startHour,
        endHour = this[K.END] ?: d.endHour,
        unpredictability = this[K.UNPRED] ?: d.unpredictability,
        activeDays = this[K.DAYS]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: d.activeDays,
        soiPercent = this[K.SOI] ?: d.soiPercent,
        themeMode = this[K.THEME] ?: d.themeMode,
        cycleStartEpochDay = this[K.CYCLE_START] ?: d.cycleStartEpochDay,
        retravailler = this[K.REWORK] ?: d.retravailler,
        notifAsked = this[K.ASKED] ?: d.notifAsked,
        // Une installation déjà utilisée (cycle commencé) avait vu l'ancienne présentation (version 1).
        onboardingDone = obDone,
        onboardingVersion = this[K.ONBOARDING_VER] ?: if (obDone) 1 else 0,
        scheduleMode = this[K.SCHEDULE_MODE] ?: d.scheduleMode,
        windows = parseWindows(this[K.WINDOWS]),
        sortieEnabled = this[K.SORTIE_ON] ?: d.sortieEnabled,
        sortieMode = this[K.SORTIE_MODE] ?: if (this[K.SORTIE_ON] == true) "REGULAR" else d.sortieMode,
        sortieDay = legacyDay,
        sortieDays = days,
        sortieMinutes = this[K.SORTIE_MIN] ?: d.sortieMinutes,
        sortieRepeat = legacyRepeat,
        sortieRegularKind = this[K.SORTIE_REG_KIND] ?: d.sortieRegularKind,
        sortieEvery = this[K.SORTIE_EVERY] ?: legacyEvery,
        sortieUnit = this[K.SORTIE_UNIT] ?: legacyUnit,
        sortieAnchorEpochDay = this[K.SORTIE_ANCHOR] ?: d.sortieAnchorEpochDay,
        sortieRandomEvery = this[K.SORTIE_RND_EVERY] ?: d.sortieRandomEvery,
        sortieRandomUnit = this[K.SORTIE_RND_UNIT] ?: d.sortieRandomUnit,
        sortieScheduledAt = this[K.SORTIE_SCHEDULED] ?: d.sortieScheduledAt,
    )
}

private fun MutablePreferences.write(p: Prefs) {
    this[K.PER_WEEK] = p.exercisesPerWeek
    this[K.PER_DAY] = p.maxPerDay
    this[K.SESSION_MIN] = p.sessionMinutes
    this[K.START] = p.startHour
    this[K.END] = p.endHour
    this[K.UNPRED] = p.unpredictability
    this[K.DAYS] = p.activeDays.map { it.toString() }.toSet()
    this[K.SOI] = p.soiPercent
    this[K.THEME] = p.themeMode
    this[K.CYCLE_START] = p.cycleStartEpochDay
    this[K.REWORK] = p.retravailler
    this[K.ASKED] = p.notifAsked
    this[K.ONBOARDING] = p.onboardingDone
    this[K.ONBOARDING_VER] = p.onboardingVersion
    this[K.SCHEDULE_MODE] = p.scheduleMode
    this[K.WINDOWS] = p.windows.joinToString(";") { "${it.first}-${it.second}" }
    this[K.SORTIE_ON] = p.sortieEnabled
    this[K.SORTIE_MODE] = p.sortieMode
    this[K.SORTIE_DAY] = p.sortieDays.firstOrNull() ?: p.sortieDay
    this[K.SORTIE_DAYS] = p.sortieDays.map { it.toString() }.toSet()
    this[K.SORTIE_MIN] = p.sortieMinutes
    this[K.SORTIE_REPEAT] = p.sortieRepeat
    this[K.SORTIE_REG_KIND] = p.sortieRegularKind
    this[K.SORTIE_EVERY] = p.sortieEvery
    this[K.SORTIE_UNIT] = p.sortieUnit
    this[K.SORTIE_ANCHOR] = p.sortieAnchorEpochDay
    this[K.SORTIE_RND_EVERY] = p.sortieRandomEvery
    this[K.SORTIE_RND_UNIT] = p.sortieRandomUnit
    this[K.SORTIE_SCHEDULED] = p.sortieScheduledAt
}

class PrefsRepository(context: Context) {
    private val ds = context.applicationContext.cnvDataStore

    val flow: Flow<Prefs> = ds.data.map { it.toPrefs() }

    suspend fun current(): Prefs = flow.first()

    /** Modification atomique : lit, transforme, réécrit. */
    suspend fun update(transform: (Prefs) -> Prefs) {
        ds.edit { prefs -> prefs.write(transform(prefs.toPrefs())) }
    }
}
