package fr.cnvquotidien.app.ui.notebook

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.cnvquotidien.app.data.Turn
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint

/**
 * « Revoir un échange » : on note la discussion telle qu'elle a eu lieu, réplique par réplique.
 * Pour mes répliques, un guide aide à les refaire en CNV ; pour celles de l'autre, un guide aide à
 * se mettre à sa place.
 */
@Composable
fun DiscussionEditorScreen(noteId: Long, onBack: () -> Unit) {
    val vm: DiscussionEditorViewModel = viewModel()
    val ctx = LocalContext.current
    LaunchedEffect(noteId) { vm.load(noteId) }
    DisposableEffect(Unit) { onDispose { vm.flush() } }

    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val e = vm.entry

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Revoir un échange",
            onBack = {
                vm.flush()
                onBack()
            },
            actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Supprimer")
                }
            },
        )
        if (e == null) {
            Text("Chargement…", modifier = Modifier.padding(20.dp))
            return@Column
        }
        Box(Modifier.weight(1f)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Note l’échange comme il a eu lieu, réplique par réplique. Un guide t’aide ensuite à le refaire en CNV et à te mettre à la place de l’autre.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                GroupBlock("NEUTRAL", "Titre") {
                    NoteTextField(e.title, { v -> vm.editEntry { it.copy(title = v) } }, "Titre (facultatif)", minLines = 1, capitalize = true)
                }

                vm.turns.forEachIndexed { index, turn ->
                    TurnCard(
                        index = index,
                        turn = turn,
                        onChange = { t -> vm.editTurn(index) { t } },
                        onRemove = { vm.removeTurn(index) },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { vm.addTurn(true) }, modifier = Modifier.weight(1f)) { Text("+ Ma réplique") }
                    OutlinedButton(onClick = { vm.addTurn(false) }, modifier = Modifier.weight(1f)) { Text("+ Sa réplique") }
                }

                GroupBlock("NEUTRAL", "Ce que j’en retiens") {
                    NoteTextField(
                        e.body,
                        { v -> vm.editEntry { it.copy(body = v) } },
                        "Ce que j’ai compris, ce que je ferai autrement",
                        minLines = 3,
                    )
                }
                Text("Enregistrement automatique. Cet échange reste sur ton téléphone.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(16.dp))
            }
            ScrollHint(scroll.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
        Button(
            onClick = {
                vm.saveNow { saved ->
                    Toast.makeText(ctx, if (saved) "Enregistré" else "Rien à enregistrer", Toast.LENGTH_SHORT).show()
                    onBack()
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        ) { Text("Enregistrer") }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer cet échange ?") },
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

@Composable
private fun TurnCard(index: Int, turn: Turn, onChange: (Turn) -> Unit, onRemove: () -> Unit) {
    val hasGuide = listOf(turn.obs, turn.feel, turn.need, turn.req, turn.rewrite, turn.oFeel, turn.oNeed, turn.oReq)
        .any { it.isNotBlank() }
    var open by rememberSaveable(index) { mutableStateOf(hasGuide) }
    val accent = if (turn.me) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (turn.me) "MOI" else "L’AUTRE",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRemove) { Text("Retirer") }
        }
        OutlinedTextField(
            value = turn.text,
            onValueChange = { onChange(turn.copy(text = it)) },
            label = { Text(if (turn.me) "Ce que j’ai dit" else "Ce que l’autre a dit") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { open = !open }) {
            Text((if (turn.me) "Comment j’aurais pu le dire en CNV" else "Me mettre à sa place") + if (open) "  ▴" else "  ▾")
        }
        if (open) {
            if (turn.me) {
                GroupBlock("OBS", "Observation") {
                    NoteTextField(turn.obs, { onChange(turn.copy(obs = it)) }, "Le fait, sans jugement")
                }
                GroupBlock("FEEL", "Sentiments") {
                    NoteTextField(turn.feel, { onChange(turn.copy(feel = it)) }, "Ce que je ressentais")
                }
                GroupBlock("NEED", "Besoins") {
                    NoteTextField(turn.need, { onChange(turn.copy(need = it)) }, "Ce dont j’avais besoin")
                }
                GroupBlock("REQ", "Demande") {
                    NoteTextField(turn.req, { onChange(turn.copy(req = it)) }, "Ce que j’aurais pu demander")
                }
                GroupBlock("NEUTRAL", "Ma phrase en CNV") {
                    NoteTextField(turn.rewrite, { onChange(turn.copy(rewrite = it)) }, "Ce que j’aurais pu dire", minLines = 3)
                }
            } else {
                GroupBlock("NEUTRAL", "Il ou elle ressentait peut-être…") {
                    NoteTextField(turn.oFeel, { onChange(turn.copy(oFeel = it)) }, "Un sentiment possible")
                }
                GroupBlock("NEUTRAL", "Il ou elle avait peut-être besoin de…") {
                    NoteTextField(turn.oNeed, { onChange(turn.copy(oNeed = it)) }, "Un besoin possible")
                }
                GroupBlock("NEUTRAL", "Il ou elle demandait peut-être…") {
                    NoteTextField(turn.oReq, { onChange(turn.copy(oReq = it)) }, "Une demande cachée possible")
                }
            }
        }
    }
}
