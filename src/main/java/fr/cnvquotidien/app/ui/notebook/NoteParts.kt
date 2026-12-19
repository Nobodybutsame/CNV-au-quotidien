package fr.cnvquotidien.app.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.cnvquotidien.app.data.DiscussionData
import fr.cnvquotidien.app.data.NotebookEntryEntity

/** Catégories rapides des notes. « Aucune » est la valeur par défaut (texte vide). */
object NoteCategories {
    const val RELIRE = "À relire"
    const val PARLER = "En parler en CNV"
    const val ECHANGE = "Revoir un échange" // catégorie propre aux notes de type DISCUSSION
    val all = listOf(RELIRE, PARLER)
}

class GroupColor(val bg: Color, val accent: Color, val label: Color)

/**
 * Couleurs des blocs d'une note : OBS (observation), FEEL (sentiments), NEED (besoins), REQ (demande),
 * NEUTRAL (titre, notes complémentaires, catégorie : teinte bleutée neutre).
 */
@Composable
fun groupColor(kind: String): GroupColor {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (!dark) {
        when (kind) {
            "OBS" -> GroupColor(Color(0xFFD4E4F0), Color(0xFF3F7FA8), Color(0xFF2A5C7D))
            "FEEL" -> GroupColor(Color(0xFFE3DCF0), Color(0xFF7A62A8), Color(0xFF57437F))
            "NEED" -> GroupColor(Color(0xFFD3EBDD), Color(0xFF3C8A62), Color(0xFF25613F))
            "REQ" -> GroupColor(Color(0xFFF3E1D0), Color(0xFFB8733A), Color(0xFF86521F))
            else -> GroupColor(Color(0xFFE4E7EA), Color(0xFF6F7C8A), Color(0xFF4A5560))
        }
    } else {
        when (kind) {
            "OBS" -> GroupColor(Color(0xFF22323C), Color(0xFF6FB0D6), Color(0xFF9CCBE6))
            "FEEL" -> GroupColor(Color(0xFF2E283C), Color(0xFF9C86C8), Color(0xFFC3B3E6))
            "NEED" -> GroupColor(Color(0xFF223A2E), Color(0xFF62B58A), Color(0xFF9ED8B8))
            "REQ" -> GroupColor(Color(0xFF3C2E22), Color(0xFFD89A62), Color(0xFFEBBF98))
            else -> GroupColor(Color(0xFF2B3036), Color(0xFF8C98A4), Color(0xFFB7C1CB))
        }
    }
}

/** Bloc coloré avec une barre à gauche, un titre et son contenu. */
@Composable
fun GroupBlock(
    kind: String,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val color = groupColor(kind)
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(color.bg)
            .height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(color.accent))
        Column(Modifier.weight(1f).padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color.label)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
fun NoteTextField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    minLines: Int = 2,
    capitalize: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(hint, style = MaterialTheme.typography.bodySmall) },
        minLines = minLines,
        singleLine = minLines == 1,
        keyboardOptions = KeyboardOptions(
            capitalization = if (capitalize) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        ),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

/** Choix de la catégorie : menu déroulant, « Aucune » par défaut. */
@Composable
fun CategoryField(current: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    GroupBlock("NEUTRAL", "Catégorie") {
        Box {
            OutlinedButton(onClick = { open = true }) { Text(current.ifBlank { "Aucune" }) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("Aucune") }, onClick = { onSelect(""); open = false })
                NoteCategories.all.forEach { cat ->
                    DropdownMenuItem(text = { Text(cat) }, onClick = { onSelect(cat); open = false })
                }
            }
        }
    }
}

fun NotebookEntryEntity.previewText(): String {
    val first = listOf(title, body, observation, feeling, need, request).firstOrNull { it.isNotBlank() }
        ?: DiscussionData.parse(data).firstOrNull { it.text.isNotBlank() }?.text
        ?: if (type == "DISCUSSION") "Échange sans titre" else "Note vide"
    val line = first.trim().lines().first()
    return if (line.length > 70) line.take(70) + "…" else line
}

/** Catégorie affichée : une note « Revoir un échange » n'a pas d'autre catégorie. */
fun NotebookEntryEntity.effectiveCategory(): String =
    if (type == "DISCUSSION") NoteCategories.ECHANGE else category.trim()

/** Titre enregistré avec une majuscule, même si le clavier ne l'a pas mise. */
fun String.withCapital(): String {
    val t = trim()
    return if (t.isEmpty()) "" else t.replaceFirstChar { it.uppercase() }
}

/** Couleur du nom de la catégorie : orange, bleu ou violet, plus claires en thème sombre. */
@Composable
fun categoryColor(category: String): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when (category) {
        NoteCategories.RELIRE -> if (dark) Color(0xFFF2A65A) else Color(0xFFB45309)
        NoteCategories.PARLER -> if (dark) Color(0xFF8EC1F0) else Color(0xFF1F5F9E)
        NoteCategories.ECHANGE -> if (dark) Color(0xFFC4A6EE) else Color(0xFF6B3FA0)
        else -> MaterialTheme.colorScheme.secondary
    }
}
