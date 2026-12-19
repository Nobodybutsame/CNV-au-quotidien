package fr.cnvquotidien.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.cnvquotidien.app.data.ExerciseCatalog
import fr.cnvquotidien.app.data.Prefs
import fr.cnvquotidien.app.ui.navigation.CnvApp
import fr.cnvquotidien.app.ui.onboarding.ONBOARDING_VERSION
import fr.cnvquotidien.app.ui.onboarding.OnboardingScreen
import fr.cnvquotidien.app.ui.theme.CnvTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var openExercise by mutableStateOf<String?>(null)
    private var openSession by mutableLongStateOf(-1L)
    private var openMode by mutableIntStateOf(0)
    private var openNote by mutableLongStateOf(-1L)
    private var openNoteType by mutableStateOf("LIBRE")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readIntent(intent)
        val container = (application as CnvApplication).container
        container.appScope.launch {
            // Les exercices sont intégrés à l'application : on les (re)charge à l'ouverture.
            container.db.exerciseDao().upsertAll(ExerciseCatalog.all)
            container.planService.ensurePlan()
            container.reminderService.rescheduleAll()
            container.sortieService.reschedule()
        }
        setContent {
            // null tant que les réglages ne sont pas lus : évite d'afficher la présentation par erreur.
            var prefs by remember { mutableStateOf<Prefs?>(null) }
            LaunchedEffect(Unit) { container.prefs.flow.collect { prefs = it } }
            val system = isSystemInDarkTheme()
            val dark = when (prefs?.themeMode) {
                "sombre" -> true
                "clair" -> false
                else -> system
            }
            CnvTheme(sombre = dark) {
                val p = prefs
                when {
                    p == null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                    p.onboardingVersion < ONBOARDING_VERSION -> OnboardingScreen(
                        onFinish = { asked ->
                            container.appScope.launch {
                                container.prefs.update {
                                    it.copy(
                                        onboardingDone = true,
                                        onboardingVersion = ONBOARDING_VERSION,
                                        notifAsked = it.notifAsked || asked,
                                    )
                                }
                            }
                        },
                    )
                    else -> CnvApp(
                        openExercise = openExercise,
                        openSession = openSession,
                        openMode = openMode,
                        openNote = openNote,
                        openNoteType = openNoteType,
                        onConsumed = {
                            openExercise = null
                            openNote = -1L
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        val i = intent ?: return
        val noteId = i.getLongExtra(EXTRA_NOTE_ID, -1L)
        if (noteId >= 0) {
            openNoteType = i.getStringExtra(EXTRA_NOTE_TYPE) ?: "LIBRE"
            openNote = noteId
            return
        }
        val id = i.getStringExtra(EXTRA_EXERCISE_ID) ?: return
        openSession = i.getLongExtra(EXTRA_SESSION_ID, -1L)
        openMode = i.getIntExtra(EXTRA_MODE, 0)
        openExercise = id
    }

    companion object {
        const val EXTRA_EXERCISE_ID = "exercise_id"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_MODE = "mode"
        const val EXTRA_NOTE_ID = "note_id"
        const val EXTRA_NOTE_TYPE = "note_type"
    }
}
