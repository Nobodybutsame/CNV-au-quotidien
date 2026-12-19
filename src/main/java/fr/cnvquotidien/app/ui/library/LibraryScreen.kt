package fr.cnvquotidien.app.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.cnvquotidien.app.data.Prefs
import fr.cnvquotidien.app.domain.axisLabel
import fr.cnvquotidien.app.ui.ChoiceChips
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.SelectChip
import fr.cnvquotidien.app.ui.rememberContainer

@Composable
fun LibraryScreen(onOpen: (String) -> Unit) {
    val c = rememberContainer()
    val all by remember { c.db.exerciseDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by remember { c.prefs.flow }.collectAsStateWithLifecycle(initialValue = Prefs())
    val listState = rememberLazyListState()

    var query by rememberSaveable { mutableStateOf("") }
    var axis by rememberSaveable { mutableStateOf("") }
    var categoryPick by rememberSaveable { mutableStateOf("") } // catégories cochées, séparées par |
    var reworkOnly by rememberSaveable { mutableStateOf(false) }

    val categories = remember(all) { all.map { it.category }.distinct().sorted() }
    val selectedCategories = categoryPick.split("|").filter { it.isNotEmpty() }.toSet()
    val filtered = remember(all, query, axis, categoryPick, reworkOnly, prefs.retravailler) {
        val picked = categoryPick.split("|").filter { it.isNotEmpty() }.toSet()
        val q = query.trim().lowercase()
        all.filter { e ->
            (axis.isEmpty() || e.axis == axis) &&
                (picked.isEmpty() || e.category in picked) &&
                (!reworkOnly || e.id in prefs.retravailler) &&
                (
                    q.isEmpty() ||
                        e.title.lowercase().contains(q) ||
                        e.description.lowercase().contains(q) ||
                        e.category.lowercase().contains(q) ||
                        e.objective.lowercase().contains(q)
                    )
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Exercices")
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Rechercher") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            ChoiceChips(
                options = listOf("" to "Tous les axes", "SOI" to "Sur soi", "DIALOGUE" to "Relationnel"),
                selected = axis,
                onSelect = { axis = it },
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectChip(
                    selected = selectedCategories.isEmpty(),
                    onClick = { categoryPick = "" },
                    label = "Toutes catégories",
                )
                categories.forEach { cat ->
                    SelectChip(
                        selected = cat in selectedCategories,
                        onClick = {
                            val next = if (cat in selectedCategories) selectedCategories - cat else selectedCategories + cat
                            categoryPick = next.joinToString("|")
                        },
                        label = cat,
                    )
                }
            }
            ChoiceChips(
                options = listOf(false to "Tous", true to "À retravailler"),
                selected = reworkOnly,
                onSelect = { reworkOnly = it },
            )
        }
        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            Text(
                "Aucun exercice ne correspond.",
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
                    CnvCard(onClick = { onOpen(e.id) }) {
                        Text(e.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${axisLabel(e.axis)} · ${e.category}" + if (e.minutes > 0) " · temps dédié" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            ScrollHint(listState.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
    }
}
