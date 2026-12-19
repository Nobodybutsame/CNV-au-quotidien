package fr.cnvquotidien.app.ui.notebook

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.reminders.ReminderDialog
import fr.cnvquotidien.app.ui.rememberContainer
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(
    noteId: Long,
    type: String,
    exerciseId: String?,
    onBack: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenLexicon: () -> Unit,
) {
    val vm: NoteEditorViewModel = viewModel()
    val c = rememberContainer()
    val ctx = LocalContext.current
    LaunchedEffect(noteId, type, exerciseId) { vm.load(noteId, type, exerciseId) }
    DisposableEffect(Unit) { onDispose { vm.flush() } }

    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showReminder by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val e = vm.entry

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Note",
            onBack = {
                vm.flush()
                onBack()
            },
            actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Supprimer la note")
                }
            },
        )
        if (e == null) {
            Text("Chargement…", modifier = Modifier.padding(20.dp))
            return@Column
        }

        val linkedId = e.exerciseId
        val linkedFlow = remember(linkedId) {
            if (linkedId != null) c.db.exerciseDao().observeById(linkedId) else flowOf(null)
        }
        val linked by linkedFlow.collectAsStateWithLifecycle(initialValue = null)

        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Changer le type de note : le texte déjà écrit est conservé.
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (e.type == "LIBRE") {
                        Button(onClick = { vm.edit { it.copy(type = "LIBRE") } }, modifier = Modifier.weight(1f)) { Text("Note libre") }
                        OutlinedButton(onClick = { vm.edit { it.copy(type = "GUIDEE") } }, modifier = Modifier.weight(1f)) { Text("Note guidée") }
                    } else {
                        OutlinedButton(onClick = { vm.edit { it.copy(type = "LIBRE") } }, modifier = Modifier.weight(1f)) { Text("Note libre") }
                        Button(onClick = { vm.edit { it.copy(type = "GUIDEE") } }, modifier = Modifier.weight(1f)) { Text("Note guidée") }
                    }
                }

                // Rappel de la consigne de l'exercice, lisible pendant qu'on écrit.
                val l = linked
                if (l != null) {
                    CnvCard(onClick = { onOpenExercise(l.id) }) {
                        Text(l.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            l.instruction,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Toucher pour ouvrir la fiche de l’exercice",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }

                GroupBlock("NEUTRAL", "Titre") {
                    NoteTextField(e.title, { v -> vm.edit { it.copy(title = v) } }, "Titre (facultatif)", minLines = 1, capitalize = true)
                }
                if (e.type == "GUIDEE") {
                    GroupBlock("OBS", "Observation") {
                        NoteTextField(e.observation, { v -> vm.edit { it.copy(observation = v) } }, "Ce qui s’est passé, sans jugement")
                    }
                    GroupBlock("FEEL", "Sentiments") {
                        NoteTextField(e.feeling, { v -> vm.edit { it.copy(feeling = v) } }, "Ce que je ressens")
                    }
                    GroupBlock("NEED", "Besoins") {
                        NoteTextField(e.need, { v -> vm.edit { it.copy(need = v) } }, "Ce qui est important pour moi")
                    }
                    GroupBlock("REQ", "Demande") {
                        NoteTextField(e.request, { v -> vm.edit { it.copy(request = v) } }, "Concrète, réalisable, qui laisse le choix")
                    }
                }
                GroupBlock("NEUTRAL", if (e.type == "GUIDEE") "Notes complémentaires" else "Mon texte") {
                    NoteTextField(
                        e.body,
                        { v -> vm.edit { it.copy(body = v) } },
                        if (e.type == "GUIDEE") "Pour compléter" else "Écris ici",
                        minLines = if (e.type == "GUIDEE") 3 else 10,
                    )
                }
                CategoryField(e.category) { v -> vm.edit { it.copy(category = v) } }

                OutlinedButton(
                    onClick = { showReminder = true },
                    enabled = e.id != 0L,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (e.id != 0L) "Me le rappeler" else "Me le rappeler (écris d’abord quelque chose)") }
                OutlinedButton(onClick = onOpenLexicon, modifier = Modifier.fillMaxWidth()) {
                    Text("Lexique des sentiments")
                }
                Text(
                    "Enregistrement automatique. Cette note reste sur ton téléphone.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(16.dp))
            }
            ScrollHint(scroll.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
        Button(
            onClick = {
                vm.saveNow { saved ->
                    Toast.makeText(
                        ctx,
                        if (saved) "Note enregistrée" else "Note vide : rien n’a été enregistré",
                        Toast.LENGTH_SHORT,
                    ).show()
                    onBack()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        ) { Text("Enregistrer") }
    }

    if (showReminder) {
        ReminderDialog(
            onDismiss = { showReminder = false },
            onConfirm = { first, mode, days ->
                showReminder = false
                val id = vm.entry?.id ?: 0L
                if (id != 0L) {
                    c.appScope.launch { c.reminderService.create("NOTE", id.toString(), first, mode, days) }
                    Toast.makeText(ctx, "Rappel enregistré", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer cette note ?") },
            text = { Text("Cette action est définitive.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.delete(onDone = onBack)
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }
}
