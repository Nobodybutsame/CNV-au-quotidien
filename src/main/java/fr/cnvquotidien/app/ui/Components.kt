@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package fr.cnvquotidien.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.cnvquotidien.app.CnvApplication
import fr.cnvquotidien.app.data.AppContainer
import fr.cnvquotidien.app.data.TimeUtil
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun rememberContainer(): AppContainer =
    (LocalContext.current.applicationContext as CnvApplication).container

@Composable
fun CnvCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickable = if (onClick != null) {
        Modifier.clip(MaterialTheme.shapes.large).combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier
    }
    Card(
        modifier = modifier.fillMaxWidth().then(clickable),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 20.dp, bottom = 6.dp),
    )
}

/** Bouton qui répète son action tant qu'on le maintient appuyé, de plus en plus vite. */
@Composable
private fun RepeatButton(text: String, description: String, onStep: () -> Unit) {
    val scope = rememberCoroutineScope()
    val latest = rememberUpdatedState(onStep)
    Box(
        Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        latest.value()
                        val job = scope.launch {
                            delay(450)
                            var interval = 160L
                            var count = 0
                            while (true) {
                                latest.value()
                                count++
                                if (count % 6 == 0 && interval > 40L) interval -= 20L
                                delay(interval)
                            }
                        }
                        try {
                            tryAwaitRelease()
                        } finally {
                            job.cancel()
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge)
    }
}

/**
 * Réglage numérique : plus et moins (l'appui long fait défiler), ou appui sur la valeur pour la taper.
 * La valeur n'est enregistrée qu'une demi-seconde après la dernière modification.
 */
@Composable
fun StepperRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    min: Int,
    max: Int,
    step: Int = 1,
    suffix: String = "",
    onLabelClick: (() -> Unit)? = null,
) {
    var shown by remember(value) { mutableIntStateOf(value) }
    var editing by remember { mutableStateOf(false) }

    LaunchedEffect(shown) {
        if (shown != value) {
            delay(500)
            onChange(shown)
        }
    }

    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        val labelModifier = if (onLabelClick != null) {
            Modifier.weight(1f).clickable(onClick = onLabelClick)
        } else {
            Modifier.weight(1f)
        }
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (onLabelClick != null) TextDecoration.Underline else null,
            modifier = labelModifier,
        )
        RepeatButton("−", "Diminuer") { shown = (shown - step).coerceIn(min, max) }
        Text(
            "$shown$suffix",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.widthIn(min = 64.dp).clickable { editing = true },
        )
        RepeatButton("+", "Augmenter") { shown = (shown + step).coerceIn(min, max) }
    }

    if (editing) {
        var text by remember { mutableStateOf(shown.toString()) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Entre $min et $max$suffix") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    text.toIntOrNull()?.let { shown = it.coerceIn(min, max) }
                    editing = false
                }) { Text("Valider") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Annuler") } },
        )
    }
}

/** Élément de sélection : cadre vert-bleu et fond vert pâle quand il est choisi. */
@Composable
fun SelectChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    small: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    val scheme = MaterialTheme.colorScheme
    val border = if (selected) BorderStroke(2.dp, scheme.primary) else BorderStroke(1.dp, scheme.outline)
    Box(
        modifier
            .clip(shape)
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .border(border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (selected) 12.dp else 13.dp, vertical = if (selected) 6.dp else 7.dp),
    ) {
        Text(
            label,
            style = if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        )
    }
}

@Composable
fun <T> ChoiceChips(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            SelectChip(selected = value == selected, onClick = { onSelect(value) }, label = label)
        }
    }
}

/**
 * Double flèche en bas d'un écran qui peut encore défiler. Pas de fond : un léger ombrage décalé,
 * de la couleur du fond de l'application, derrière chaque flèche. Apparition et disparition en fondu,
 * aucune animation en continu (pour ne pas consommer de batterie).
 */
@Composable
fun ScrollHint(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(Modifier.padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HintArrow(description = "Faire défiler vers le bas")
            HintArrow(Modifier.offset(y = (-12).dp))
        }
    }
}

@Composable
private fun HintArrow(modifier: Modifier = Modifier, description: String? = null) {
    Box(modifier) {
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(22.dp).offset(x = 1.5.dp, y = 1.5.dp),
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

// ----------------------------------------------------------------- formats de date

fun whenLabel(at: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): String {
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), at.toLocalDate())
    val day = when (days) {
        0L -> "aujourd’hui"
        1L -> "demain"
        else -> at.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH)
    }
    val minutes = if (at.minute == 0) "" else " " + "%02d".format(at.minute)
    return "$day vers ${at.hour} h$minutes"
}

fun dateLabel(epochMillis: Long): String =
    TimeUtil.fromMillis(epochMillis).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))
