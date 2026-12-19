package fr.cnvquotidien.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import fr.cnvquotidien.app.ui.exercise.ExerciseScreen
import fr.cnvquotidien.app.ui.home.HomeScreen
import fr.cnvquotidien.app.ui.lexicon.LexiconScreen
import fr.cnvquotidien.app.ui.library.LibraryScreen
import fr.cnvquotidien.app.ui.notebook.DiscussionEditorScreen
import fr.cnvquotidien.app.ui.notebook.NoteEditorScreen
import fr.cnvquotidien.app.ui.notebook.NotebookScreen
import fr.cnvquotidien.app.ui.progress.ProgressScreen
import fr.cnvquotidien.app.ui.settings.SettingsScreen

private data class TopDestination(val route: String, val label: String, val icon: ImageVector)

private val topDestinations = listOf(
    TopDestination("accueil", "Accueil", Icons.Filled.Home),
    TopDestination("exercices", "Exercices", Icons.AutoMirrored.Filled.List),
    TopDestination("carnet", "Carnet", Icons.Filled.Create),
    TopDestination("lexique", "Lexique", Icons.Filled.Search),
    TopDestination("reglages", "Réglages", Icons.Filled.Settings),
)

private const val EXERCISE_ROUTE = "exercice/{id}?session={session}&mode={mode}&notif={notif}"

/**
 * mode : 0 = exercice proposé (compte dans le décompte), 1 = consultation libre (bibliothèque, historique, note),
 * 2 = exercice libre tiré au hasard. Les modes 1 et 2 ne comptent pas dans le décompte.
 * notif : la fiche a été ouverte depuis une notification, on revient à l'accueil en la quittant.
 */
private fun exerciseRoute(id: String, session: Long = -1L, mode: Int = 0, notif: Boolean = false) =
    "exercice/$id?session=$session&mode=$mode&notif=$notif"

@Composable
fun CnvApp(
    openExercise: String?,
    openSession: Long,
    openMode: Int,
    openNote: Long,
    openNoteType: String,
    onConsumed: () -> Unit,
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    fun openNoteScreen(id: Long, type: String, exerciseId: String? = null) {
        if (type == "DISCUSSION") {
            nav.navigate("discussion/$id")
        } else {
            val suffix = if (exerciseId != null) "&exercise=$exerciseId" else ""
            nav.navigate("note/$id?type=$type$suffix")
        }
    }

    // Ouverture depuis une notification (exercice proposé, rappel d'exercice ou rappel de note).
    LaunchedEffect(openExercise, openSession, openNote) {
        if (openExercise != null) {
            nav.navigate(exerciseRoute(openExercise, openSession, openMode, true))
            onConsumed()
        } else if (openNote >= 0) {
            openNoteScreen(openNote, openNoteType)
            onConsumed()
        }
    }

    Scaffold(
        bottomBar = {
            if (route in topDestinations.map { it.route }) {
                NavigationBar {
                    topDestinations.forEach { d ->
                        NavigationBarItem(
                            selected = route == d.route,
                            onClick = {
                                nav.navigate(d.route) {
                                    popUpTo("accueil") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(d.icon, contentDescription = null) },
                            label = { Text(d.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "accueil",
            modifier = Modifier.padding(padding),
        ) {
            composable("accueil") {
                HomeScreen(
                    onOpenExercise = { id, session, mode -> nav.navigate(exerciseRoute(id, session, mode)) },
                    onOpenLexicon = {
                        nav.navigate("lexique") {
                            popUpTo("accueil") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenProgress = { nav.navigate("progression") },
                    onOpenNote = { id, type -> openNoteScreen(id, type) },
                )
            }
            composable("exercices") {
                LibraryScreen(onOpen = { nav.navigate(exerciseRoute(it, -1L, 1)) })
            }
            composable("carnet") {
                NotebookScreen(
                    onOpen = { id, type -> openNoteScreen(id, type) },
                    onNew = { type -> openNoteScreen(-1L, type) },
                    onNewDiscussion = { nav.navigate("discussion/-1") },
                )
            }
            composable(
                route = "discussion/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                DiscussionEditorScreen(
                    noteId = entry.arguments?.getLong("id") ?: -1L,
                    onBack = { nav.popBackStack() },
                )
            }
            composable("lexique") { LexiconScreen() }
            // Le lexique ouvert depuis une note ou une fiche : avec un retour, sans barre du bas.
            composable("lexique-consulter") { LexiconScreen(onBack = { nav.popBackStack() }) }
            composable("progression") {
                ProgressScreen(
                    onBack = { nav.popBackStack() },
                    onOpenExercise = { nav.navigate(exerciseRoute(it, -1L, 1)) },
                )
            }
            composable("reglages") { SettingsScreen() }
            composable(
                route = EXERCISE_ROUTE,
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType },
                    navArgument("session") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("mode") { type = NavType.IntType; defaultValue = 0 },
                    navArgument("notif") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                val fromNotification = entry.arguments?.getBoolean("notif") ?: false
                val leave: () -> Unit = {
                    if (fromNotification) {
                        nav.navigate("accueil") {
                            popUpTo("accueil") { inclusive = false }
                            launchSingleTop = true
                        }
                    } else {
                        nav.popBackStack()
                    }
                }
                ExerciseScreen(
                    exerciseId = entry.arguments?.getString("id") ?: "",
                    sessionId = entry.arguments?.getLong("session") ?: -1L,
                    mode = entry.arguments?.getInt("mode") ?: 0,
                    onLeave = leave,
                    onWriteNote = { openNoteScreen(-1L, "LIBRE", it) },
                    onOpenLexicon = { nav.navigate("lexique-consulter") },
                    onOpenNote = { openNoteScreen(it, "LIBRE") },
                    onReplace = { id, session, mode ->
                        nav.navigate(exerciseRoute(id, session, mode, fromNotification)) {
                            popUpTo(EXERCISE_ROUTE) { inclusive = true }
                        }
                    },
                )
            }
            composable(
                route = "note/{id}?type={type}&exercise={exercise}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("type") { type = NavType.StringType; defaultValue = "LIBRE" },
                    navArgument("exercise") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { entry ->
                NoteEditorScreen(
                    noteId = entry.arguments?.getLong("id") ?: -1L,
                    type = entry.arguments?.getString("type") ?: "LIBRE",
                    exerciseId = entry.arguments?.getString("exercise"),
                    onBack = { nav.popBackStack() },
                    onOpenExercise = { nav.navigate(exerciseRoute(it, -1L, 1)) },
                    onOpenLexicon = { nav.navigate("lexique-consulter") },
                )
            }
        }
    }
}
