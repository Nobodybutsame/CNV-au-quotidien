package fr.cnvquotidien.app.ui.lexicon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.cnvquotidien.app.ui.CnvCard
import fr.cnvquotidien.app.ui.ScreenHeader
import fr.cnvquotidien.app.ui.ScrollHint

private class Family(val title: String, val words: String)

/** Contenu fourni par l'utilisateur, conservé tel quel (câlin ajouté à sa demande). */
private val families = listOf(
    Family(
        "Joie et épanouissement",
        "Heureux, joyeux, content, gai, ravi, réjoui, satisfait, serein, paisible, calme, détendu, soulagé, rassuré, revigoré, enthousiaste, émerveillé, fasciné, inspiré, optimiste, plein d'espoir, amoureux, reconnaissant, touché, passionné.",
    ),
    Family(
        "Amour et lien aux autres",
        "Amour, affection, tendresse, chaleur, compréhension, douceur, gratitude, reconnaissance, câlin, câline, charmé, en harmonie, encouragé.",
    ),
    Family(
        "Peur et anxiété",
        "Anxieux, angoissé, inquiet, nerveux, alarmé, apeuré, craintif, effrayé, terrifié, horrifié, paniqué, hésitant, mal assuré, sur le qui-vive, tremblant, fragile.",
    ),
    Family(
        "Tristesse et découragement",
        "Triste, attristé, chagriné, affligé, malheureux, abattu, mélancolique, cafardeux, morose, déprimé, démoralisé, découragé, désespéré, résigné, seul, vide, sombre, blessé.",
    ),
    Family(
        "Colère et rejet",
        "Fâché, énervé, agacé, contrarié, frustré, exaspéré, excédé, furieux, haineux, amer, agressif, rancœur, ressentiment, dégoûté, écœuré, méfiant, soupçonneux.",
    ),
    Family(
        "Stress, confusion et perte de repères",
        "Confus, perplexe, déconcerté, dérouté, désorienté, troublé, consterné, débordé, dépassé, accablé, démuni, impuissant, épuisé, tourmenté, perturbé, à bout, honteux, coupable, embarrassé.",
    ),
)

@Composable
fun LexiconScreen(onBack: (() -> Unit)? = null) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Lexique des sentiments et émotions", onBack = onBack)
        Box(Modifier.weight(1f)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            families.forEach { f ->
                CnvCard {
                    Text(f.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(f.words, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        ScrollHint(scroll.canScrollForward, Modifier.align(Alignment.BottomCenter))
        }
    }
}
