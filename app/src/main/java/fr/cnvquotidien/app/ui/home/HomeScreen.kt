package fr.cnvquotidien.app.ui.home

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.cnvquotidien.app.data.AppContainer
import fr.cnvquotidien.app.data.TimeUtil
import fr.cnvquotidien.app.ui.notebook.previewText
import fr.cnvquotidien.app.ui.whenLabel
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.rememberContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class HomeState(
    val lastSessionId: Long = -1L,
    val lastExerciseId: String? = null,
    val lastTitle: String = "",
    val doneCount: Int = 0,
    val goalCount: Int = 7,
    val unfinished: List<Pair<String, String>> = emptyList(), // (identifiant, titre) des exercices à finir
)

private fun homeFlow(c: AppContainer): Flow<HomeState> = combine(
    c.db.sessionDao().observeAll(),
    c.db.exerciseDao().observeAll(),
    c.prefs.flow,
) { sessions, exercises, prefs ->
    val byId = exercises.associateBy { it.id }
    val nowMs = System.currentTimeMillis()
    // Les tests et les exercices libres ne comptent pas.
    val real = sessions.filter { !it.isTest && !it.isFree }
    val last = real.firstOrNull {
        !it.done && !it.postponed && !it.unfinished && !it.swapped && nowMs - it.proposedAt < 12L * 3600 * 1000
    }
    val week = real.filter { it.done && nowMs - it.proposedAt < 7L * 24 * 3600 * 1000 }
    val toFinish = real.filter { it.unfinished && !it.done }
        .distinctBy { it.exerciseId }
        .mapNotNull { s -> byId[s.exerciseId]?.let { s.exerciseId to it.title } }
    HomeState(
        lastSessionId = last?.id ?: -1L,
        lastExerciseId = last?.exerciseId,
        lastTitle = last?.let { byId[it.exerciseId]?.title } ?: "",
        doneCount = week.size,
        goalCount = prefs.exercisesPerWeek,
        unfinished = toFinish,
    )
}

@Composable
fun HomeScreen(
    onOpenExercise: (String, Long, Int) -> Unit,
    onOpenLexicon: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenNote: (Long, String) -> Unit,
) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by remember { homeFlow(c) }.collectAsStateWithLifecycle(initialValue = HomeState())
    val scroll = rememberScrollState()

    // Notifications : on demande l'autorisation une seule fois, l'application reste utilisable sans.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val notificationsOk = remember(tick) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !notificationsOk) {
            val p = c.prefs.current()
            if (!p.notifAsked) {
                c.prefs.update { it.copy(notifAsked = true) }
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("CNV au quotidien", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                "De petits exercices pour s’entraîner à la Communication non violente, à ton rythme.",
                style = MaterialTheme.typography.bodyLarge,
            )

            if (!notificationsOk) {
                CnvCard {
                    Text("Notifications désactivées", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Tu ne recevras pas les exercices. Tu peux les activer, ou simplement ouvrir l’application quand tu veux.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                        )
                    }) { Text("Ouvrir les réglages Android") }
                }
            }

            val lastId = state.lastExerciseId
            if (lastId != null) {
                CnvCard(onClick = { onOpenExercise(lastId, state.lastSessionId, 0) }) {
                    Text("Dernier exercice proposé", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(state.lastTitle, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(4.dp))
                    Text("Ouvre la fiche quand tu veux le pratiquer.", style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (state.unfinished.isNotEmpty()) {
                CnvCard {
                    Text("À reprendre", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    state.unfinished.take(3).forEach { (id, title) ->
                        TextButton(onClick = { onOpenExercise(id, -1L, 1) }) { Text(title) }
                    }
                }
            }

            RemindersCard(c, onOpenExercise, onOpenNote)

            CnvCard {
                Text("Exercice libre", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Un exercice tiré au hasard pour t’entraîner quand tu veux. Il ne compte pas dans ton décompte.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    scope.launch { c.planService.suggestNow()?.let { onOpenExercise(it, -1L, 2) } }
                }) { Text("Tirer un exercice") }
            }

            CnvCard(onClick = onOpenProgress) {
                Text("Ces 7 derniers jours", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                val plural = if (state.doneCount > 1) "exercices terminés" else "exercice terminé"
                Text("${state.doneCount} $plural sur ${state.goalCount} par semaine", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (state.doneCount.toFloat() / state.goalCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Seuls les exercices proposés et terminés sont comptés. Pas de pression : c’est un repère. Touche ici pour voir ta progression.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            CnvCard(onClick = onOpenLexicon) {
                Text("Lexique des sentiments et émotions", style = MaterialTheme.typography.titleMedium)
                Text("Des mots pour nommer ce que je ressens.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        ScrollHint(scroll.canScrollForward, Modifier.align(Alignment.BottomCenter))
    }
}

/** Les rappels choisis par l'utilisateur : visible seulement s'il y en a au moins un. */
@Composable
private fun RemindersCard(
    c: AppContainer,
    onOpenExercise: (String, Long, Int) -> Unit,
    onOpenNote: (Long, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val reminders by remember { c.db.reminderDao().observeActive() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by remember { c.db.exerciseDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val notes by remember { c.db.notebookDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    if (reminders.isEmpty()) return

    CnvCard {
        Text("Mes rappels", style = MaterialTheme.typography.titleMedium)
        reminders.forEach { r ->
            val exercise = if (r.targetType == "EXERCISE") exercises.firstOrNull { it.id == r.targetId } else null
            val note = if (r.targetType == "NOTE") notes.firstOrNull { it.id.toString() == r.targetId } else null
            val title = exercise?.title ?: note?.previewText() ?: "Rappel"
            val repeatLabel = when (r.repeatMode) {
                "DAILY" -> "tous les jours"
                "WEEKLY" -> "chaque semaine"
                else -> "une seule fois"
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .clickable {
                            if (exercise != null) onOpenExercise(exercise.id, -1L, 1)
                            else if (note != null) onOpenNote(note.id, note.type)
                        },
                ) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "${whenLabel(TimeUtil.parse(r.nextAt))} · $repeatLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                TextButton(onClick = { scope.launch { c.reminderService.delete(r.id) } }) { Text("Retirer") }
            }
        }
    }
}
