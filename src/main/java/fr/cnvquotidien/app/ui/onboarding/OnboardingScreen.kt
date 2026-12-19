package fr.cnvquotidien.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.lerp as lerpColor

/** Numéro de la présentation : à incrémenter quand on la modifie pour qu'elle réapparaisse après une mise à jour. */
const val ONBOARDING_VERSION = 2

private class Page(val title: String, val text: String)

private val pages = listOf(
    Page(
        "Bienvenue",
        "CNV au quotidien te propose de petits exercices pour t’entraîner à la Communication non violente : " +
            "écouter ce que tu ressens et ce qui compte pour toi, et entendre les autres. " +
            "Pas de compte, pas d’Internet : tout reste sur ton téléphone.",
    ),
    Page(
        "Des exercices au fil de la journée",
        "Quelques fois par semaine, une notification t’apporte un exercice, à des moments variés. " +
            "La plupart se pratiquent quand l’occasion se présente : écouter, remercier, demander clairement. " +
            "Certains, sur soi, demandent un temps à part pour écrire ou réfléchir.",
    ),
    Page(
        "Aucune pression",
        "Tu peux terminer un exercice, le remettre à plus tard, le finir plus tard s’il demande du temps, " +
            "ou en changer si la situation ne s’y prête pas. " +
            "Un exercice ignoré ne crée aucun retard : on ne rattrape rien.",
    ),
    Page(
        "Tes outils",
        "Les Exercices : toute la bibliothèque, plus l’exercice libre pour t’entraîner quand tu veux. " +
            "Le Lexique : des sentiments et émotions pour trouver les mots justes. " +
            "Les Rappels : garde un exercice ou une note en tête grâce à « Me le rappeler ».",
    ),
    Page(
        "Ton carnet et tes échanges",
        "Dans le Carnet, écris librement ou suis une fiche guidée (observation, sentiments, besoins, demande) " +
            "et classe tes notes par catégorie.\n\n" +
            "Avec « Revoir un échange », note une conversation réplique par réplique pour apprendre à la refaire en CNV.",
    ),
    Page(
        "À ton rythme",
        "Dans les réglages, tu choisis le nombre d’exercices par semaine, tes jours et tes horaires " +
            "(au hasard ou sur tes propres plages), et un rappel optionnel pour ta Sortie CNV " +
            "(si tu souhaites organiser des sorties régulières pour mettre en pratique la CNV sur un temps donné, avec une ou plusieurs personnes).\n\n" +
            "Pour recevoir tout cela, l’application te demandera ensuite d’autoriser les notifications.",
    ),
)

/** Progression 0 à 1 d'une animation jouée une seule fois, quand la page devient active. */
@Composable
private fun rememberPlayOnce(active: Boolean, millis: Int = 1400): Float {
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (active) played = true }
    val progress by animateFloatAsState(
        targetValue = if (played) 1f else 0f,
        animationSpec = tween(millis),
        label = "presentation",
    )
    return progress
}

/**
 * Présentation du premier lancement. onFinish(true) : l'autorisation des notifications vient d'être demandée.
 */
@Composable
fun OnboardingScreen(onFinish: (askedNotifications: Boolean) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onFinish(true) }
    val last = pagerState.currentPage == pages.lastIndex

    fun start() {
        if (Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onFinish(false)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!last) TextButton(onClick = { onFinish(false) }) { Text("Passer") }
            }

            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                val active = pagerState.currentPage == index
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    val p = rememberPlayOnce(active)
                    Box(Modifier.height(210.dp), contentAlignment = Alignment.Center) {
                        when (index) {
                            0 -> MeetingIllustration(p)
                            1 -> NotificationIllustration(p)
                            2 -> ChoicesIllustration(p)
                            3 -> ToolsIllustration(p)
                            4 -> NotebookIllustration(p)
                            else -> DaysIllustration(p)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        pages[index].title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        pages[index].text,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pages.size) { i ->
                    val on = i == pagerState.currentPage
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (on) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    )
                }
            }
            Button(
                onClick = {
                    if (last) start() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 20.dp),
            ) { Text(if (last) "Commencer" else "Suivant") }
        }
    }
}

// ----------------------------------------------------------------- dessins

/** Deux personnes qui se rapprochent : l'écoute de soi et des autres. */
@Composable
private fun MeetingIllustration(p: Float) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Canvas(Modifier.size(width = 240.dp, height = 170.dp)) {
        val w = size.width
        val h = size.height
        val cy = h * 0.32f
        val leftX = w * (0.18f + 0.22f * p)
        val rightX = w * (0.82f - 0.22f * p)
        fun person(x: Float, color: Color) {
            drawCircle(color, radius = h * 0.12f, center = Offset(x, cy))
            drawRoundRect(
                color,
                topLeft = Offset(x - h * 0.17f, cy + h * 0.16f),
                size = Size(h * 0.34f, h * 0.34f),
                cornerRadius = CornerRadius(h * 0.12f),
            )
        }
        person(leftX, primary)
        person(rightX, secondary)
        drawCircle(
            primary.copy(alpha = 0.4f * p),
            radius = h * 0.32f * p,
            center = Offset(w / 2f, cy + h * 0.22f),
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}

/** Une notification qui arrive sur un téléphone. */
@Composable
private fun NotificationIllustration(p: Float) {
    val outline = MaterialTheme.colorScheme.outline
    val card = MaterialTheme.colorScheme.primaryContainer
    val primary = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(width = 200.dp, height = 190.dp)) {
        val phoneW = size.width * 0.52f
        val phoneH = size.height * 0.96f
        val left = (size.width - phoneW) / 2f
        val top = size.height * 0.02f
        drawRoundRect(
            outline,
            topLeft = Offset(left, top),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(24.dp.toPx()),
            style = Stroke(width = 3.dp.toPx()),
        )
        val pad = 10.dp.toPx()
        clipRect(left + pad, top + 22.dp.toPx(), left + phoneW - pad, top + phoneH - 22.dp.toPx()) {
            val cardH = 54.dp.toPx()
            val y = lerp(top - cardH, top + 34.dp.toPx(), p)
            val cardLeft = left + pad + 4.dp.toPx()
            val cardW = phoneW - 2 * pad - 8.dp.toPx()
            drawRoundRect(card, Offset(cardLeft, y), Size(cardW, cardH), CornerRadius(10.dp.toPx()))
            drawRoundRect(primary, Offset(cardLeft + 10.dp.toPx(), y + 14.dp.toPx()), Size(cardW * 0.6f, 7.dp.toPx()), CornerRadius(3.dp.toPx()))
            drawRoundRect(outline, Offset(cardLeft + 10.dp.toPx(), y + 30.dp.toPx()), Size(cardW - 20.dp.toPx(), 7.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
    }
}

/** Les trois choix possibles, qui apparaissent l'un après l'autre. */
@Composable
private fun ChoicesIllustration(p: Float) {
    val labels = listOf("Terminé", "Plus tard", "Changer d’exercice")
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val container = MaterialTheme.colorScheme.primaryContainer
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        labels.forEachIndexed { i, label ->
            val a = ((p - i * 0.25f) / 0.5f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .graphicsLayer {
                        alpha = a
                        translationY = (1f - a) * 24f
                    }
                    .clip(RoundedCornerShape(50))
                    .background(if (i == 0) primary else container)
                    .padding(horizontal = 28.dp, vertical = 12.dp),
            ) {
                Text(label, color = if (i == 0) onPrimary else onContainer, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Les quatre outils : exercices, exercice libre, lexique, rappels. */
@Composable
private fun ToolsIllustration(p: Float) {
    val tools: List<Pair<ImageVector, String>> = listOf(
        Icons.AutoMirrored.Filled.List to "Exercices",
        Icons.Filled.Refresh to "Exercice libre",
        Icons.Filled.Search to "Lexique",
        Icons.Filled.Notifications to "Rappels",
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (row in 0..1) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (col in 0..1) {
                    val i = row * 2 + col
                    val a = ((p - i * 0.2f) / 0.5f).coerceIn(0f, 1f)
                    Column(
                        Modifier
                            .size(width = 120.dp, height = 84.dp)
                            .graphicsLayer {
                                alpha = a
                                translationY = (1f - a) * 20f
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(tools[i].first, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(tools[i].second, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** Carnet et échanges : deux fiches colorées « Moi » et « L'autre » qui apparaissent. */
@Composable
private fun NotebookIllustration(p: Float) {
    val cards = listOf(
        Triple("Moi", MaterialTheme.colorScheme.primary, listOf(Color(0xFF3F7FA8), Color(0xFF7A62A8))),
        Triple("L’autre", MaterialTheme.colorScheme.secondary, listOf(Color(0xFF3C8A62), Color(0xFFB8733A))),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth(0.82f)) {
        cards.forEachIndexed { i, (who, titleColor, bars) ->
            val a = ((p - i * 0.25f) / 0.55f).coerceIn(0f, 1f)
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = a
                        translationX = (if (i == 0) -24f else 24f) * (1f - a)
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .size(width = 5.dp, height = 42.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(bars[0]),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(who, style = MaterialTheme.typography.labelLarge, color = titleColor)
                    Box(
                        Modifier
                            .fillMaxWidth(0.75f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(bars[1].copy(alpha = 0.45f)),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.5f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    )
                }
            }
        }
    }
}

/** Les jours de la semaine qui s'activent : le rythme se règle. */
@Composable
private fun DaysIllustration(p: Float) {
    val names = listOf("L", "M", "M", "J", "V", "S", "D")
    val off = MaterialTheme.colorScheme.surfaceVariant
    val on = MaterialTheme.colorScheme.primary
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, name ->
            val a = ((p - i * 0.1f) / 0.3f).coerceIn(0f, 1f)
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(lerpColor(off, on, a)),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, color = lerpColor(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.onPrimary, a))
            }
        }
    }
}
