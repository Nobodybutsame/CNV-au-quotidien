# Contexte du projet « CNV au quotidien » (état : version 0.9.0)

À lire en entier avant de toucher au code.

## 1. Projet et utilisateur
- Application Android locale (aucune permission INTERNET) qui propose de petits exercices de Communication non violente (CNV) par notifications, avec carnet de notes, lexique des sentiments, rappels et un outil « Revoir un échange ».
- Utilisateur : non-développeur, francophone, dicte souvent ses messages (fautes et ambiguïtés : reformuler avant d'agir si besoin). Windows + Android Studio (Gradle JDK 21). Téléphone sous LineageOS.
- Package `fr.cnvquotidien.app`, minSdk 26, targetSdk 35, Kotlin 2.0.20, AGP 8.5.2, Gradle 8.9, Compose Material3 (BOM 2024.09.00), Navigation Compose, Room 2.6.1 (KSP), DataStore. Pas de Hilt, pas de WorkManager.

## 2. Règles de collaboration (importantes)
- **Aucun code tant que l'utilisateur n'a pas dit « écris le code », « va y » ou équivalent.** Avant : trier sa liste, proposer, montrer des aperçus (maquettes), poser des choix.
- Toujours répondre en français, court (lecture sur téléphone), sans jargon. Typographie ’ et « ».
- Être honnête : la 0.4 est confirmée fonctionnelle par l'utilisateur sur le téléphone. Les versions 0.5 à 0.8 ont été écrites sans compiler à l'époque, puis le projet complet en version 0.9.0 a été compilé (`assembleDebug`) et a passé les 23 tests unitaires (`testDebugUnitTest`). Reste à vérifier la 0.9.0 sur le téléphone.
- Livrer à chaque version un zip du projet complet ; liste des fichiers modifiés ; points à tester sur le téléphone.
- Aucun texte culpabilisant dans l'application. Aucune pression, aucun rattrapage.
- Migrations Room jamais destructives (`fallbackToDestructiveMigration` interdit).
- Contenu des exercices : original, jamais recopié d'un livre. Le lexique des sentiments est celui fourni par l'utilisateur.
- Piège de compilation connu : ne pas utiliser `collectAsStateWithLifecycle<Prefs, Prefs?>(initialValue = null)` (erreur). `MainActivity` utilise `var prefs by remember { mutableStateOf<Prefs?>(null) }` + `LaunchedEffect { prefs.flow.collect { … } }`. Les `import` doivent être en tête de fichier. Pas de `$` dans les textes des exercices.

## 3. Historique des versions
- 0.1 : squelette, compilé et installé (confirmé).
- 0.2–0.3 : application complète ; durées revues ; « À finir plus tard » ; export/import ; cycle fixe de 15 jours.
- 0.4 : **confirmée fonctionnelle**. Changer d'exercice, exercice libre, flèches de défilement, titres en gras, niveaux supprimés.
- 0.5 : 59 exercices ; présentation du premier lancement (5 écrans).
- 0.6 : refonte de la page Carnet ; option développeur retirée.
- 0.7 : rappels, catégories de notes, palette B de la note guidée, plages horaires personnelles, « Revoir un échange » (base Room v4).
- 0.8 : lexique accessible depuis une note et une fiche, majuscule du titre, filtre « Revoir un échange », liste des notes remaniée, couleurs des catégories, sélection multiple et suppression, « Sortie CNV ».
- 0.9 : notes lues sans changer `updatedAt`, présentation en 6 pages avec numéro de version (`ONBOARDING_VERSION = 2`), Sortie CNV en 2 modes (Aléatoire « Autour de… » et Régulier libre). Compilée en APK debug + 23 tests unitaires passés.

## 4. Architecture (dossier `app/src/main/java/fr/cnvquotidien/app/`)
- `data/` : `Entities.kt`, `Daos.kt`, `CnvDatabase.kt` (version 4, migrations 1→2, 2→3, 3→4), `PrefsRepository.kt` (classe `Prefs`, DataStore), `AppContainer.kt` (services, sans injection), `PlanService.kt` (planning, report, « à finir plus tard », exercice libre, changement d'exercice), `ReminderService.kt`, `SortieService.kt`, `ExerciseCatalog.kt` (59 exercices), `Discussion.kt` (répliques en JSON), `NotebookTransfer.kt` (export/import JSON), `TimeUtil.kt`.
- `domain/scheduler/WeekPlanner.kt` : moteur de planification pur (testé par `WeekPlannerTest`, `SortieTest`, `ProjetTest` : 23 tests unitaires passés en 0.9.0).
- `notifications/` : `ScheduleManager` (AlarmManager non exact `setAndAllowWhileIdle`), `NotificationReceiver`, `BootReceiver` (redémarrage, mise à jour, changement d'heure/fuseau), `NotificationHelper` (3 canaux : exercices, rappels, sortie).
- `ui/` : `Components.kt` (CnvCard, SelectChip, ChoiceChips, StepperRow avec appui long et saisie, ScrollHint), `navigation/AppNav.kt`, `home`, `exercise`, `library`, `notebook` (NoteEditor, DiscussionEditor, NoteParts, NotebookScreen), `lexicon`, `onboarding`, `reminders`, `settings`, `progress`, `theme`.
- Pas de tâche de fond régulière : alarmes individuelles + une alarme de changement de cycle. `Application` ne fait rien de lourd ; `MainActivity.onCreate` recharge le catalogue, lance `ensurePlan`, reprogramme rappels et sortie.

## 5. Données
- Room v4 : `exercises`, `exercise_sessions` (done, postponed, unfinished, deferCount, isTest, isFree, swapped), `reflections`, `notebook_entries` (type LIBRE/GUIDEE/DISCUSSION, uid, data JSON), `weekly_plans`, `planned_notifications` (kind 0 normale/1 reprise/2 test), `reminders`.
- Horaires planifiés stockés en heure locale (texte `yyyy-MM-dd'T'HH:mm`), convertis en instant au moment de programmer l'alarme.
- DataStore (`Prefs`) : exercisesPerWeek (7), maxPerDay (2), sessionMinutes (15), startHour/endHour (8/20), unpredictability (70), activeDays, soiPercent (30), themeMode, scheduleMode RANDOM/CUSTOM + windows, retravailler (ensemble d'identifiants), onboardingDone / onboardingVersion, sortie* (enabled, mode RANDOM/REGULAR, days, minutes, regularKind, every, unit, anchor, randomEvery, randomUnit, scheduledAt).

## 6. Fonctionnement
- **Exercices** : 59 (20 « sur soi », 39 « relationnels »). Seuls 13 sur soi ont un temps dédié (`minutes > 0`) ; les autres `minutes = 0` (« si l'occasion se présente »). Le réglage « temps par séance » ne change que le texte affiché. Le champ `level` existe mais est inerte.
- **Planification** : cycles de 15 jours dès la première ouverture ; nombre = exercices par semaine × 15/7, proportionnel au temps restant, sans dette ; jours actifs, maximum par jour, 2 h minimum entre deux exercices ; au plus 1 exercice à temps dédié par jour et un tiers du total ; part sur soi/relationnel autour du réglage ; pas deux fois la même catégorie ; les moins récemment proposés d'abord ; « à retravailler » revient plus souvent. Mode CUSTOM : plusieurs plages, heure au hasard dans chaque plage.
- **Fiche d'exercice** (mode 0 proposé, 1 consultation, 2 libre ; modes 1 et 2 ne comptent pas) : Terminé, Plus tard, À finir plus tard (une reprise dans 2 à 5 jours, max 2 reports), Changer d'exercice, Me le rappeler, Lexique des sentiments, Écrire une note. Après une notification, toute sortie ramène à l'accueil.
- **Accueil** : dernier exercice proposé (12 h), À reprendre, Mes rappels, Exercice libre, carte « 7 derniers jours » (ouvre la Progression), lexique. Barre du bas : Accueil, Exercices, Carnet, Lexique, Réglages.
- **Carnet** : « Créer une note » (ouvre une note libre ; type modifiable en haut), « Revoir un échange », loupe, « Toutes les notes / Plus récentes / Plus anciennes », bouton « Catégorie » (À relire, En parler en CNV, Revoir un échange), appui long = sélection multiple + suppression avec confirmation, Importer/Exporter. Notes guidées : blocs colorés (palette B) ; titre avec majuscule.
- **Revoir un échange** : répliques « Moi » / « L'autre », guide CNV pour mes répliques, guide « Me mettre à sa place » pour les siennes, « Ce que j'en retiens ». Affiché avec la mention « Revoir un échange » (jamais « Discussion »).
- **Rappels** : une fois / tous les jours / chaque semaine, sur un exercice ou une note ; ne comptent pas dans le décompte.
- **Sortie CNV** : rappel optionnel (désactivé par défaut), deux modes : Aléatoire (« Autour de X jours/semaines/mois », ±25 % dans les horaires habituels, relancé après réception) ou Régulier (date de départ, heure, « Une fois » ou « Tous les X jours/semaines/mois » avec jours cochables).
- **Apparence** : fond clair gris-vert `#D3DFDB`, encadrés blancs, titres serif gras, éléments sélectionnés en vert pâle avec cadre vert-bleu, icône « CNV » vert-bleu, double flèche de défilement sans fond (ombrage décalé).

## 7. En suspens / à faire
1. **Hasard du rythme** (décision en cours) : l'utilisateur trouve que « 7 par semaine » donne presque un exercice par jour, ce qui casse l'aléatoire (le moteur équilibre les jours). Proposé : jours vraiment tirés au hasard (jours vides, jours à 2 ou 3) et total variable d'un cycle à l'autre. Choix du réglage non fait : nombre moyen qui varie, minimum/maximum par cycle de 15 jours, ou chance par jour. Décidé : la carte d'accueil compte sur le cycle de 15 jours avec le nombre réellement prévu (ex. « 6 sur 14 »). Pas encore codé.
2. Vérifier que les versions 0.7 et 0.8 compilent et fonctionnent (rappels, plages, sélection multiple, Sortie CNV, ligne de boutons du Carnet sur l'écran de l'utilisateur).
3. Fluidité de la page Réglages : l'utilisateur signalait un défilement « clac clac » ; version « release » non testée (README). Piste si ça persiste : découper la page en blocs plus légers.
4. Bibliothèque : ajouter des exercices par lots (identifiants stables, thèmes du cœur de la CNV : observation, sentiments, besoins, demandes, écoute de soi et des autres).
5. Idée éventuelle : plusieurs formulations de consigne par exercice.

## 8. Compiler
- Android Studio : ouvrir le dossier, « Use JVM 21 », attendre Gradle, Build > Generate App Bundles or APKs > Generate APKs. APK dans `app/build/outputs/apk/debug/`. Variante « release » (minifiée, signée avec la clé de debug) pour juger la fluidité.
- Installer par-dessus l'ancienne version, **depuis le même ordinateur** (même signature de debug) pour conserver les données. Une compilation sur Termux utilise une autre clé : il faudrait copier `debug.keystore` ou désinstaller (les notes sont alors perdues, d'où l'export/import).
- En cas d'erreur de compilation, l'utilisateur colle le texte rouge de l'onglet Build (nom de fichier, ligne).
