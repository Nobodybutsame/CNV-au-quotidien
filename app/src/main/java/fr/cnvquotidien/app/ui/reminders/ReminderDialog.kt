package fr.cnvquotidien.app.ui.reminders

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.cnvquotidien.app.ui.ChoiceChips
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** « Me le rappeler » : date, heure, et répétition (une fois, tous les jours, chaque semaine). */
@Composable
fun ReminderDialog(
    onDismiss: () -> Unit,
    onConfirm: (first: LocalDateTime, repeatMode: String, weekdays: Set<Int>) -> Unit,
) {
    val ctx = LocalContext.current
    val start = remember { LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0) }
    var date by remember { mutableStateOf(start.toLocalDate()) }
    var time by remember { mutableStateOf(start.toLocalTime()) }
    var repeat by remember { mutableStateOf("ONCE") }
    var days by remember { mutableStateOf(setOf(start.dayOfWeek.value)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Me le rappeler") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        DatePickerDialog(
                            ctx,
                            { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth,
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(date.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH))) }
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            ctx,
                            { _, h, min -> time = LocalTime.of(h, min) },
                            time.hour, time.minute, true,
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("%d h %02d".format(time.hour, time.minute)) }
                Text("Répétition", style = MaterialTheme.typography.labelLarge)
                ChoiceChips(
                    options = listOf("ONCE" to "Une seule fois", "DAILY" to "Tous les jours", "WEEKLY" to "Chaque semaine"),
                    selected = repeat,
                    onSelect = { repeat = it },
                )
                if (repeat == "WEEKLY") DayPicker(days) { days = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val chosen = if (days.isEmpty()) setOf(date.dayOfWeek.value) else days
                var d = date
                if (repeat == "WEEKLY") {
                    var guard = 0
                    while (d.dayOfWeek.value !in chosen && guard < 7) {
                        d = d.plusDays(1)
                        guard++
                    }
                }
                val at = LocalDateTime.of(d, time)
                if (!at.isAfter(LocalDateTime.now())) {
                    Toast.makeText(ctx, "Choisis un moment à venir", Toast.LENGTH_LONG).show()
                } else {
                    onConfirm(at, repeat, chosen)
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun DayPicker(selected: Set<Int>, onChange: (Set<Int>) -> Unit) {
    val names = listOf("L", "M", "M", "J", "V", "S", "D")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (d in 1..7) {
            val on = d in selected
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable {
                        val next = if (on) selected - d else selected + d
                        if (next.isNotEmpty()) onChange(next)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    names[d - 1],
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
