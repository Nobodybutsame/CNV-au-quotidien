package fr.cnvquotidien.app.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.cnvquotidien.app.data.Prefs
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint
import fr.cnvquotidien.app.ui.dateLabel
import fr.cnvquotidien.app.ui.rememberContainer

@Composable
private fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(color),
    )
}

@Composable
fun ProgressScreen(onBack: () -> Unit, onOpenExercise: (String) -> Unit) {
    val c = rememberContainer()
    val sessions by remember { c.db.sessionDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val exercises by remember { c.db.exerciseDao().observeAll() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by remember { c.prefs.flow }.collectAsStateWithLifecycle(initialValue = Prefs())

    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val nowMs = System.currentTimeMillis()
    val weekMs = 7L * 24 * 3600 * 1000
    val scroll = rememberScrollState()
    // Les tests et les exercices libres ne comptent pas dans le décompte.
    val real = remember(sessions) { sessions.filter { !it.isTest && !it.isFree } }

    val weekly = remember(real) {
        (0 until 8).map { w -> real.count { it.done && (nowMs - it.proposedAt) / weekMs == w.toLong() } }
    }
    val last28 = remember(real, byId) { real.filter { it.done && nowMs - it.proposedAt < 4 * weekMs } }
    val soiCount = last28.count { byId[it.exerciseId]?.axis == "SOI" }
    val diaCount = last28.count { byId[it.exerciseId]?.axis == "DIALOGUE" }
    val axisTotal = (soiCount + diaCount).coerceAtLeast(1)
    val maxWeek = maxOf(prefs.exercisesPerWeek, weekly.maxOrNull() ?: 0, 1)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Progression", onBack = onBack)
        Box(Modifier.weight(1f)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Ici, on regarde ce que tu as pratiqué, sans note ni comparaison. Seuls les exercices marqués comme terminés sont comptés.",
                style = MaterialTheme.typography.bodyMedium,
            )

            CnvCard {
                Text("Exercices terminés par semaine", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text("Repère : ${prefs.exercisesPerWeek} par semaine", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                weekly.forEachIndexed { i, count ->
                    val label = if (i == 0) "7 derniers jours" else "Il y a $i sem."
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(112.dp))
                        Box(Modifier.weight(1f)) {
                            Bar(count.toFloat() / maxWeek, MaterialTheme.colorScheme.primary)
                        }
                        Text("  $count", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            CnvCard {
                Text("Répartition sur 4 semaines", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Repère indicatif : ${prefs.soiPercent} % sur soi, ${100 - prefs.soiPercent} % en relation.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                Text("Travail sur soi : $soiCount", style = MaterialTheme.typography.bodyMedium)
                Bar(soiCount.toFloat() / axisTotal, MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(10.dp))
                Text("Pratique relationnelle : $diaCount", style = MaterialTheme.typography.bodyMedium)
                Bar(diaCount.toFloat() / axisTotal, MaterialTheme.colorScheme.primary)
            }

            CnvCard {
                Text("Historique", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                if (sessions.isEmpty()) {
                    Text("Rien pour l’instant. Les exercices proposés ou terminés apparaîtront ici.", style = MaterialTheme.typography.bodyMedium)
                }
                sessions.take(30).forEach { s ->
                    val title = byId[s.exerciseId]?.title ?: s.exerciseId
                    val status = when {
                        s.isTest -> "Test"
                        s.isFree -> "Libre"
                        s.swapped -> "Changé"
                        s.done -> "Terminé"
                        s.unfinished -> "À finir"
                        s.postponed -> "Reporté"
                        else -> "Proposé"
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenExercise(s.exerciseId) }
                            .padding(vertical = 6.dp),
                    ) {
                        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "${dateLabel(s.proposedAt)} · $status",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        ScrollHint(scroll.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
    }
}
