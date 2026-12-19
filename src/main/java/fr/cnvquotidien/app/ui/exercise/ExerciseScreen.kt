package fr.cnvquotidien.app.ui.exercise

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.cnvquotidien.app.data.Prefs
import fr.cnvquotidien.app.domain.axisLabel
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.SectionTitle
import fr.cnvquotidien.app.ui.SelectChip
import fr.cnvquotidien.app.ui.reminders.ReminderDialog
import kotlinx.coroutines.launch
import fr.cnvquotidien.app.ui.rememberContainer

/**
 * mode : 0 = exercice proposé (compte), 1 = consultation libre, 2 = exercice libre tiré au hasard.
 * onLeave : quitte la fiche (retour à l'écran précédent, ou à l'accueil si ouverte depuis une notification).
 */
@Composable
fun ExerciseScreen(
    exerciseId: String,
    sessionId: Long,
    mode: Int,
    onLeave: () -> Unit,
    onWriteNote: (String) -> Unit,
    onOpenNote: (Long) -> Unit,
    onReplace: (String, Long, Int) -> Unit,
    onOpenLexicon: () -> Unit,
) {
    val vm: ExerciseViewModel = viewModel()
    val c = rememberContainer()
    LaunchedEffect(exerciseId, sessionId) { vm.load(exerciseId, sessionId) }
    val exercise by vm.exercise.collectAsStateWithLifecycle()
    val reflections by vm.reflections.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val rework by vm.toRework.collectAsStateWithLifecycle()
    val prefs by remember { c.prefs.flow }.collectAsStateWithLifecycle(initialValue = Prefs())

    var reflectionText by rememberSaveable { mutableStateOf("") }
    var showLimit by rememberSaveable { mutableStateOf(false) }
    var showReminder by rememberSaveable { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scroll = rememberScrollState()
    val free = mode != 0

    val ex = exercise
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Fiche d’exercice", onBack = onLeave)
        if (ex == null) {
            Text("Chargement…", modifier = Modifier.padding(20.dp))
            return@Column
        }
        val dedicated = ex.minutes > 0
        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp),
            ) {
                Text(ex.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${axisLabel(ex.axis)} · ${ex.category}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    if (dedicated) "À faire avec un temps dédié : prévois environ ${prefs.sessionMinutes} min (réglable)."
                    else "À pratiquer quand l’occasion se présente, sans durée précise.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (free) {
                    Text(
                        "Exercice libre : il apparaît dans ton historique mais ne compte pas dans ton décompte.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    SelectChip(
                        selected = rework,
                        onClick = { vm.toggleRework() },
                        label = if (rework) "À retravailler (ajouté)" else "Marquer à retravailler",
                    )
                }

                SectionTitle("Objectif")
                Text(ex.objective, style = MaterialTheme.typography.bodyLarge)

                SectionTitle("Explication")
                Text(ex.description, style = MaterialTheme.typography.bodyLarge)

                SectionTitle("Consigne")
                CnvCard {
                    Text(ex.instruction, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Text("Contexte : ${ex.context}", style = MaterialTheme.typography.bodySmall)
                }

                if (notes.isNotEmpty()) {
                    SectionTitle("Mes notes sur cet exercice")
                    notes.take(3).forEach { n ->
                        val first = listOf(n.title, n.body, n.observation, n.feeling, n.need, n.request)
                            .firstOrNull { it.isNotBlank() } ?: "Note vide"
                        val line = first.trim().lines().first().let { if (it.length > 60) it.take(60) + "…" else it }
                        TextButton(onClick = { onOpenNote(n.id) }) { Text(line) }
                    }
                }

                SectionTitle("Formulations possibles")
                ex.examples.split("\n").filter { it.isNotBlank() }.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 4.dp))
                }

                SectionTitle("Conseil")
                Text(ex.tips, style = MaterialTheme.typography.bodyLarge)

                SectionTitle("Erreur fréquente")
                Text(ex.mistakes, style = MaterialTheme.typography.bodyLarge)

                SectionTitle("Pour aller plus loin (facultatif)")
                Text(ex.reflection, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = reflectionText,
                    onValueChange = { reflectionText = it },
                    label = { Text("Ma réflexion") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = {
                        vm.saveReflection(reflectionText)
                        reflectionText = ""
                    },
                    enabled = reflectionText.isNotBlank(),
                ) { Text("Enregistrer ma réflexion") }
                reflections.take(3).forEach {
                    Text("• ${it.text}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 4.dp))
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showReminder = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Me le rappeler")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenLexicon, modifier = Modifier.fillMaxWidth()) {
                    Text("Lexique des sentiments")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onWriteNote(ex.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Écrire une note dans mon carnet")
                }
                Spacer(Modifier.height(24.dp))
            }
            ScrollHint(scroll.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    vm.finish(free)
                    onLeave()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Terminé") }

            if (!free) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (dedicated) {
                        OutlinedButton(
                            onClick = { vm.deferLater { ok -> if (ok) onLeave() else showLimit = true } },
                            modifier = Modifier.weight(1f),
                        ) { Text("À finir plus tard") }
                    }
                    if (sessionId >= 0) {
                        OutlinedButton(
                            onClick = {
                                vm.postpone()
                                onLeave()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Plus tard") }
                    }
                }
                if (sessionId >= 0) {
                    OutlinedButton(
                        onClick = { vm.swap { newId, newSession -> onReplace(newId, newSession, 0) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Changer d’exercice") }
                }
            }
            if (mode == 2) {
                OutlinedButton(
                    onClick = { vm.drawAnother { newId -> onReplace(newId, -1L, 2) } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Tirer un autre exercice") }
            }
        }
    }

    if (showReminder && ex != null) {
        ReminderDialog(
            onDismiss = { showReminder = false },
            onConfirm = { first, mode, days ->
                showReminder = false
                c.appScope.launch { c.reminderService.create("EXERCISE", ex.id, first, mode, days) }
                Toast.makeText(ctx, "Rappel enregistré", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showLimit) {
        AlertDialog(
            onDismissRequest = { showLimit = false },
            title = { Text("Déjà reporté deux fois") },
            text = { Text("Tu peux le marquer comme terminé, ou le laisser de côté : il ne te sera plus reproposé en reprise.") },
            confirmButton = {
                TextButton(onClick = {
                    showLimit = false
                    vm.finish(false)
                    onLeave()
                }) { Text("Le terminer") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLimit = false
                    vm.leaveAside()
                    onLeave()
                }) { Text("Le laisser de côté") }
            },
        )
    }
}
