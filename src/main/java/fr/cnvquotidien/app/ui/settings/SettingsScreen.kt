package fr.cnvquotidien.app.ui.settings

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.cnvquotidien.app.data.Prefs
import fr.cnvquotidien.app.data.firstOccurrenceDate
import fr.cnvquotidien.app.data.nextRegularSortie
import fr.cnvquotidien.app.data.sortieRandomRangeDays
import fr.cnvquotidien.app.ui.ChoiceChips
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.SectionTitle
import fr.cnvquotidien.app.ui.StepperRow
import fr.cnvquotidien.app.ui.rememberContainer
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen() {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val prefs by remember { c.prefs.flow }.collectAsStateWithLifecycle(initialValue = Prefs())
    var showUnpredictability by rememberSaveable { mutableStateOf(false) }
    var showSoi by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    /** Modifie un réglage puis, si besoin, reconstruit les propositions à venir. */
    fun change(replan: Boolean = true, transform: (Prefs) -> Prefs) {
        c.appScope.launch {
            c.prefs.update(transform)
            if (replan) c.planService.ensurePlan(force = true)
        }
    }

    /** Modifie la « Sortie CNV » puis reprogramme l'alarme. */
    fun changeSortie(resetRandom: Boolean = false, transform: (Prefs) -> Prefs) {
        c.appScope.launch {
            c.prefs.update { p ->
                val n = transform(p)
                val anchor = if (n.sortieAnchorEpochDay >= 0) {
                    n.sortieAnchorEpochDay
                } else {
                    firstOccurrenceDate(n.sortieDays.firstOrNull() ?: n.sortieDay, n.sortieMinutes, LocalDateTime.now()).toEpochDay()
                }
                n.copy(
                    sortieAnchorEpochDay = anchor,
                    sortieScheduledAt = if (resetRandom) "" else n.sortieScheduledAt,
                )
            }
            c.sortieService.reschedule()
        }
    }

    fun pickSortieDate(currentAnchorEpochDay: Long) {
        val base = if (currentAnchorEpochDay >= 0) LocalDate.ofEpochDay(currentAnchorEpochDay) else LocalDate.now()
        DatePickerDialog(
            ctx,
            { _, y, m, d ->
                val chosen = LocalDate.of(y, m + 1, d)
                changeSortie { p ->
                    val nextDays = if (p.sortieDays.size <= 1) setOf(chosen.dayOfWeek.value) else p.sortieDays
                    p.copy(sortieAnchorEpochDay = chosen.toEpochDay(), sortieDays = nextDays)
                }
            },
            base.year, base.monthValue - 1, base.dayOfMonth,
        ).show()
    }

    fun pickSortieTime() {
        TimePickerDialog(
            ctx,
            { _, h, m -> changeSortie { it.copy(sortieMinutes = h * 60 + m) } },
            prefs.sortieMinutes / 60, prefs.sortieMinutes % 60, true,
        ).show()
    }

    /** Ajoute une plage horaire personnelle : début, puis fin (au moins 30 minutes, sans chevauchement). */
    fun pickWindow() {
        val existing = prefs.windows
        TimePickerDialog(
            ctx,
            { _, h1, m1 ->
                TimePickerDialog(
                    ctx,
                    { _, h2, m2 ->
                        val a = h1 * 60 + m1
                        val b = h2 * 60 + m2
                        when {
                            b - a < 30 -> Toast.makeText(ctx, "Une plage dure au moins 30 minutes", Toast.LENGTH_LONG).show()
                            existing.any { a < it.second && b > it.first } ->
                                Toast.makeText(ctx, "Cette plage chevauche une autre plage", Toast.LENGTH_LONG).show()
                            else -> change { p -> p.copy(windows = (p.windows + (a to b)).sortedBy { w -> w.first }) }
                        }
                    },
                    (h1 + 1).coerceAtMost(23), m1, true,
                ).apply { setTitle("Fin de la plage") }.show()
            },
            12, 0, true,
        ).apply { setTitle("Début de la plage") }.show()
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Réglages")
        Box(Modifier.weight(1f)) {
            // Liste paresseuse : seuls les blocs visibles sont composés, le défilement reste fluide.
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
            ) {
                item { SectionTitle("Pratique") }
                item {
                    CnvCard {
                        StepperRow("Exercices par semaine", prefs.exercisesPerWeek, { v -> change { it.copy(exercisesPerWeek = v) } }, 1, 20)
                        StepperRow("Exercices max. par jour", prefs.maxPerDay, { v -> change { it.copy(maxPerDay = v) } }, 1, 4)
                        StepperRow("Temps par séance", prefs.sessionMinutes, { v -> change(replan = false) { it.copy(sessionMinutes = v) } }, 5, 60, 5, " min")
                        Text(
                            "Le temps par séance ne concerne que les exercices sur soi (écriture, réflexion). Il indique combien de temps tu prévois. " +
                                "Si tu n’as pas fini à la fin de ta séance, choisis « À finir plus tard » : l’exercice te sera reproposé dans quelques jours.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        StepperRow(
                            label = "Part du travail sur soi (?)",
                            value = prefs.soiPercent,
                            onChange = { v -> change { it.copy(soiPercent = v) } },
                            min = 10,
                            max = 60,
                            step = 5,
                            suffix = " %",
                            onLabelClick = { showSoi = true },
                        )
                    }
                }
                item { SectionTitle("Horaires") }
                item {
                    ChoiceChips(
                        options = listOf("RANDOM" to "Aléatoire", "CUSTOM" to "Mes plages"),
                        selected = prefs.scheduleMode,
                        onSelect = { v -> change { it.copy(scheduleMode = v) } },
                    )
                }
                if (prefs.scheduleMode == "CUSTOM") {
                    item {
                        WindowsCard(
                            windows = prefs.windows,
                            onAdd = { pickWindow() },
                            onRemove = { i -> change { p -> p.copy(windows = p.windows.filterIndexed { j, _ -> j != i }) } },
                        )
                    }
                } else {
                    item {
                        CnvCard {
                            StepperRow("Heure de début", prefs.startHour, { v -> change { it.copy(startHour = v, endHour = maxOf(it.endHour, v + 1)) } }, 5, 21, 1, " h")
                            StepperRow("Heure de fin", prefs.endHour, { v -> change { it.copy(endHour = v, startHour = minOf(it.startHour, v - 1)) } }, 6, 23, 1, " h")
                            StepperRow(
                                label = "Imprévisibilité des horaires (?)",
                                value = prefs.unpredictability,
                                onChange = { v -> change { it.copy(unpredictability = v) } },
                                min = 0,
                                max = 100,
                                step = 10,
                                suffix = " %",
                                onLabelClick = { showUnpredictability = true },
                            )
                        }
                    }
                }

                item { SectionTitle("Jours actifs") }
                item {
                    val names = listOf("L", "M", "M", "J", "V", "S", "D")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (d in 1..7) {
                            val on = d in prefs.activeDays
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        change { p ->
                                            val days = if (d in p.activeDays) p.activeDays - d else p.activeDays + d
                                            if (days.isEmpty()) p else p.copy(activeDays = days)
                                        }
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

                item { SectionTitle("Apparence") }
                item {
                    ChoiceChips(
                        options = listOf("auto" to "Automatique", "clair" to "Clair", "sombre" to "Sombre"),
                        selected = prefs.themeMode,
                        onSelect = { v -> change(replan = false) { it.copy(themeMode = v) } },
                    )
                }

                item { SectionTitle("Notifications") }
                item {
                    OutlinedButton(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
                        )
                    }) { Text("Réglages de notification Android") }
                }
                item {
                    CnvCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Sortie CNV", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(
                                checked = prefs.sortieEnabled,
                                onCheckedChange = { on -> changeSortie(resetRandom = on) { it.copy(sortieEnabled = on) } },
                            )
                        }
                        Text(
                            "Une sortie CNV est un moment où tu choisis de pratiquer la CNV avec quelqu’un : un échange à préparer, un événement. " +
                                "La notification n’est qu’un rappel, sans obligation.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        if (prefs.sortieEnabled) {
                            Spacer(Modifier.height(10.dp))
                            ChoiceChips(
                                options = listOf("RANDOM" to "Aléatoire", "REGULAR" to "Régulier"),
                                selected = prefs.sortieMode,
                                onSelect = { m -> changeSortie(resetRandom = m == "RANDOM") { it.copy(sortieMode = m) } },
                            )
                            if (prefs.sortieMode == "RANDOM") {
                                StepperRow(
                                    label = "Autour de",
                                    value = prefs.sortieRandomEvery,
                                    onChange = { v -> changeSortie(resetRandom = true) { it.copy(sortieRandomEvery = v) } },
                                    min = 1,
                                    max = 90,
                                )
                                ChoiceChips(
                                    options = listOf("DAYS" to "Jours", "WEEKS" to "Semaines", "MONTHS" to "Mois"),
                                    selected = prefs.sortieRandomUnit,
                                    onSelect = { u -> changeSortie(resetRandom = true) { it.copy(sortieRandomUnit = u) } },
                                )
                                val (minD, maxD) = sortieRandomRangeDays(prefs.sortieRandomEvery, prefs.sortieRandomUnit)
                                val info = if (minD == 1 && maxD == 1) {
                                    "Chaque jour, à une heure tirée dans tes horaires."
                                } else {
                                    "Au hasard entre $minD et $maxD jours, dans tes horaires. Dès qu’il arrive, le prochain délai repart tout seul."
                                }
                                Text(info, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                            } else {
                                val anchorDay = if (prefs.sortieAnchorEpochDay >= 0) {
                                    prefs.sortieAnchorEpochDay
                                } else {
                                    firstOccurrenceDate(prefs.sortieDays.firstOrNull() ?: prefs.sortieDay, prefs.sortieMinutes, LocalDateTime.now()).toEpochDay()
                                }
                                val anchorDate = LocalDate.ofEpochDay(anchorDay)
                                val dateFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.FRENCH) }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick = { pickSortieDate(anchorDay) }, modifier = Modifier.weight(1f)) {
                                        Text(anchorDate.format(dateFmt))
                                    }
                                    OutlinedButton(onClick = { pickSortieTime() }) {
                                        Text(hm(prefs.sortieMinutes))
                                    }
                                }
                                Text("Répétition", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                                ChoiceChips(
                                    options = listOf("ONCE" to "Une fois", "REPEAT" to "Tous les…"),
                                    selected = prefs.sortieRegularKind,
                                    onSelect = { k -> changeSortie { it.copy(sortieRegularKind = k) } },
                                )
                                if (prefs.sortieRegularKind == "REPEAT") {
                                    StepperRow(
                                        label = "Tous les",
                                        value = prefs.sortieEvery,
                                        onChange = { v -> changeSortie { it.copy(sortieEvery = v) } },
                                        min = 1,
                                        max = 90,
                                    )
                                    ChoiceChips(
                                        options = listOf("DAYS" to "Jours", "WEEKS" to "Semaines", "MONTHS" to "Mois"),
                                        selected = prefs.sortieUnit,
                                        onSelect = { u -> changeSortie { it.copy(sortieUnit = u) } },
                                    )
                                    if (prefs.sortieUnit == "WEEKS") {
                                        Text("Jours", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
                                        val dayNames = listOf("L", "M", "M", "J", "V", "S", "D")
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                            for (d in 1..7) {
                                                val on = d in prefs.sortieDays
                                                Box(
                                                    Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                                        .clickable {
                                                            changeSortie { p ->
                                                                val next = if (on) p.sortieDays - d else p.sortieDays + d
                                                                if (next.isEmpty()) p else p.copy(sortieDays = next)
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        dayNames[d - 1],
                                                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                val preview = nextRegularSortie(
                                    kind = prefs.sortieRegularKind,
                                    days = prefs.sortieDays,
                                    minutes = prefs.sortieMinutes,
                                    every = prefs.sortieEvery,
                                    unit = prefs.sortieUnit,
                                    anchorEpochDay = anchorDay,
                                    now = LocalDateTime.now(),
                                )
                                val fullFmt = remember { DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH) }
                                val previewText = if (preview != null) {
                                    "Prochaine sortie : ${preview.format(fullFmt)} à ${hm(prefs.sortieMinutes)}"
                                } else {
                                    "Cette date est passée : choisis une date à venir."
                                }
                                Text(previewText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }

                item { SectionTitle("Aide") }
                item {
                    OutlinedButton(onClick = { change(replan = false) { it.copy(onboardingDone = false, onboardingVersion = 0) } }) {
                        Text("Revoir la présentation")
                    }
                }

                item { SectionTitle("Confidentialité") }
                item {
                    Text(
                        "L’application n’a pas accès à Internet. Tes notes et tes réglages restent uniquement sur ce téléphone. " +
                            "Pour éviter de perdre tes notes, pense à exporter ton carnet à l’écran « Carnet ».",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
            ScrollHint(listState.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
    }

    if (showSoi) {
        AlertDialog(
            onDismissRequest = { showSoi = false },
            title = { Text("Part du travail sur soi") },
            text = {
                Text(
                    "Les exercices sont de deux familles.\n\n" +
                        "Le travail sur soi : comprendre ce que je ressens et ce dont j’ai besoin, seul(e). " +
                        "Observation, sentiments, besoins, écoute de soi.\n\n" +
                        "La pratique relationnelle : mettre la CNV en action avec les autres. " +
                        "Écouter, demander, refuser, remercier.\n\n" +
                        "Ce réglage fixe la part de travail sur soi dans les propositions, le reste est relationnel. " +
                        "À 30 %, environ 3 exercices sur 10 sont sur soi.",
                )
            },
            confirmButton = { TextButton(onClick = { showSoi = false }) { Text("Compris") } },
        )
    }

    if (showUnpredictability) {
        AlertDialog(
            onDismissRequest = { showUnpredictability = false },
            title = { Text("Imprévisibilité des horaires") },
            text = {
                Text(
                    "Ce réglage change la régularité des exercices.\n\n" +
                        "0 % : les exercices arrivent toujours au même moment de la journée, au milieu de ta plage horaire, et les jours sont répartis régulièrement.\n\n" +
                        "100 % : l’heure est complètement tirée au hasard dans ta plage horaire, certains jours en ont plusieurs et d’autres aucun.\n\n" +
                        "Entre les deux, c’est un mélange.",
                )
            },
            confirmButton = { TextButton(onClick = { showUnpredictability = false }) { Text("Compris") } },
        )
    }
}

private fun hm(min: Int): String = "${min / 60} h" + if (min % 60 == 0) "" else " %02d".format(min % 60)

@Composable
private fun WindowsCard(windows: List<Pair<Int, Int>>, onAdd: () -> Unit, onRemove: (Int) -> Unit) {
    CnvCard {
        if (windows.isEmpty()) {
            Text(
                "Aucune plage pour l’instant. Ajoutes-en au moins une : sans plage, ce sont l’heure de début et l’heure de fin du mode aléatoire qui s’appliquent.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        windows.forEachIndexed { i, (a, b) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("de ${hm(a)} à ${hm(b)}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { onRemove(i) }) { Text("Retirer") }
            }
        }
        OutlinedButton(onClick = onAdd) { Text("Ajouter une plage") }
        Text(
            "Les exercices arrivent au hasard dans tes plages, les jours actifs.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
