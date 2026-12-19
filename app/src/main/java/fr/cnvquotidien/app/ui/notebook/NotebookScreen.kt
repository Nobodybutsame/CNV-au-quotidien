package fr.cnvquotidien.app.ui.notebook

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.cnvquotidien.app.data.NotebookTransfer
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.SelectChip
import fr.cnvquotidien.app.ui.dateLabel
import fr.cnvquotidien.app.ui.rememberContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = Modifier.height(36.dp),
    ) { Text(label, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
}

/**
 * Page du carnet : « Créer une note » et « Revoir un échange » en haut à gauche, loupe à droite.
 * Un appui long sur une note active la sélection multiple, pour supprimer plusieurs notes d'un coup.
 */
@Composable
fun NotebookScreen(onOpen: (Long, String) -> Unit, onNew: (String) -> Unit, onNewDiscussion: () -> Unit) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries by remember { c.db.notebookDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val listState = rememberLazyListState()

    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") } // "" = toutes ; À relire, En parler en CNV ou Revoir un échange
    var categoryMenu by remember { mutableStateOf(false) }
    var order by rememberSaveable { mutableStateOf("ALL") } // ALL, RECENT, OLDEST : toujours tous les types
    var confirmExport by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()

    BackHandler(enabled = selecting) { selected = emptySet() }

    val filtered = remember(entries, query, category, order) {
        val q = query.trim().lowercase()
        val list = entries.filter { e ->
            (category.isEmpty() || e.effectiveCategory() == category) &&
                (
                    q.isEmpty() ||
                        listOf(e.title, e.body, e.observation, e.feeling, e.need, e.request, e.category)
                            .any { it.lowercase().contains(q) }
                    )
        }
        if (order == "OLDEST") list.sortedBy { it.updatedAt } else list.sortedByDescending { it.updatedAt }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = NotebookTransfer.export(c.db)
                        ctx.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    }.isSuccess
                }
                Toast.makeText(ctx, if (ok) "Carnet exporté" else "Export impossible", Toast.LENGTH_LONG).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val message = withContext(Dispatchers.IO) {
                    try {
                        val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                        val r = NotebookTransfer.import(c.db, text)
                        val added = if (r.added > 1) "${r.added} notes ajoutées" else "${r.added} note ajoutée"
                        val skipped = if (r.skipped > 1) "${r.skipped} déjà présentes ignorées" else "${r.skipped} déjà présente ignorée"
                        "$added, $skipped"
                    } catch (e: NotebookTransfer.InvalidFileException) {
                        "Ce fichier n’est pas un export du carnet CNV."
                    } catch (e: Exception) {
                        "Impossible de lire ce fichier."
                    }
                }
                Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (selecting) {
            // Barre de sélection : nombre de notes, suppression, sortie du mode.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { selected = emptySet() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Quitter la sélection")
                }
                Text(
                    if (selected.size > 1) "${selected.size} notes sélectionnées" else "1 note sélectionnée",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Supprimer les notes sélectionnées")
                }
            }
        } else {
            ScreenHeader(title = "Mon carnet CNV")
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            // Sur un écran étroit, la loupe passe sur la ligne des petits carrés.
            val narrow = maxWidth < 340.dp
            val search: @Composable () -> Unit = {
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                }) {
                    Icon(Icons.Filled.Search, contentDescription = "Rechercher dans le carnet")
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Créer une note") { onNew("LIBRE") }
                        PillButton("Revoir un échange") { onNewDiscussion() }
                    }
                    if (!narrow) search()
                }
                if (searchOpen) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Rechercher") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectChip(selected = order == "ALL", onClick = { order = "ALL" }, label = "Toutes les notes", small = true)
                        SelectChip(selected = order == "RECENT", onClick = { order = "RECENT" }, label = "Plus récentes", small = true)
                        SelectChip(selected = order == "OLDEST", onClick = { order = "OLDEST" }, label = "Plus anciennes", small = true)
                    }
                    if (narrow) search()
                }
                Box {
                    PillButton(if (category.isEmpty()) "Catégorie" else "Catégorie : $category") { categoryMenu = true }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        DropdownMenuItem(text = { Text("Toutes les catégories") }, onClick = { category = ""; categoryMenu = false })
                        NoteCategories.all.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; categoryMenu = false })
                        }
                        DropdownMenuItem(
                            text = { Text(NoteCategories.ECHANGE) },
                            onClick = { category = NoteCategories.ECHANGE; categoryMenu = false },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            Text(
                if (entries.isEmpty()) "Ton carnet est vide. Tout ce que tu écris reste uniquement sur ton téléphone."
                else "Aucune note ne correspond.",
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { e ->
                    CnvCard(
                        selected = e.id in selected,
                        onClick = {
                            if (selecting) {
                                selected = if (e.id in selected) selected - e.id else selected + e.id
                            } else {
                                onOpen(e.id, e.type)
                            }
                        },
                        onLongClick = { selected = if (e.id in selected) selected - e.id else selected + e.id },
                    ) {
                        Text(e.previewText(), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        // Catégorie à gauche (colorée), date tout à droite.
                        val cat = e.effectiveCategory()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (cat.isNotEmpty()) {
                                Text(
                                    cat,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = categoryColor(cat),
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Text(
                                dateLabel(e.updatedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
            ScrollHint(listState.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.weight(1f),
            ) { Text("Importer") }
            OutlinedButton(onClick = { confirmExport = true }, modifier = Modifier.weight(1f)) { Text("Exporter") }
        }
    }

    if (confirmDelete) {
        val count = selected.size
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (count > 1) "Supprimer $count notes ?" else "Supprimer 1 note ?") },
            text = { Text("Cette action est définitive. Seules les notes sélectionnées sont supprimées.") },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selected.toList()
                    confirmDelete = false
                    selected = emptySet()
                    c.appScope.launch {
                        ids.forEach { c.reminderService.deleteForTarget("NOTE", it.toString()) }
                        c.db.notebookDao().deleteMany(ids)
                    }
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } },
        )
    }

    if (confirmExport) {
        AlertDialog(
            onDismissRequest = { confirmExport = false },
            title = { Text("Exporter toutes les notes") },
            text = {
                Text(
                    "Le fichier n’est pas chiffré : toute personne qui l’ouvre peut lire tes notes. " +
                        "Garde-le dans un endroit sûr. Toutes les notes sont exportées, quel que soit le filtre affiché.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExport = false
                    exportLauncher.launch("cnv-carnet-${LocalDate.now()}.json")
                }) { Text("Exporter") }
            },
            dismissButton = { TextButton(onClick = { confirmExport = false }) { Text("Annuler") } },
        )
    }
}
