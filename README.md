# CNV au quotidien

**Une application Android pour s’entraîner à la Communication non violente, un petit exercice à la fois.**

Pas de compte, pas de publicité, pas d’Internet : tout reste sur ton téléphone.


---

## L’idée

La Communication non violente (CNV), développée par Marshall B. Rosenberg, se résume en quatre gestes : **observer** sans juger, reconnaître ce qu’on **ressent**, nommer ses **besoins**, formuler une **demande**. Cela s’apprend en pratiquant.

*CNV au quotidien* te propose de petits exercices, répartis dans le temps, pour que ça devienne un réflexe :

- certains se pratiquent **au fil de la journée**, quand l’occasion se présente (écouter, remercier, demander clairement) ;
- d’autres demandent **un temps à part** pour écrire ou réfléchir seul(e) ;
- aucun ne te met la pression : un exercice ignoré ne crée aucun retard et il n’y a rien à rattraper.

## Fonctionnalités

**Les exercices**
- Une bibliothèque de 59 exercices originaux, en deux familles : le travail sur soi et la pratique avec les autres.
- Des notifications à des moments variés, au rythme que tu choisis (nombre par semaine, jours actifs, plages horaires, plus ou moins d’imprévisibilité).
- Pour chaque exercice : terminer, remettre à plus tard, le finir plus tard, ou en changer si la situation ne s’y prête pas.
- Un exercice libre, tiré au hasard, pour s’entraîner quand on veut sans que cela compte.
- Des rappels personnels : une fois, tous les jours ou chaque semaine.

**Le carnet**
- Notes libres et notes guidées, avec les quatre composantes de la CNV en couleur.
- « Revoir un échange » : noter une discussion réplique par réplique, la refaire en CNV et se mettre à la place de l’autre.
- Catégories rapides, recherche, sélection multiple, export et import du carnet.

**Les repères**
- Un lexique des sentiments et émotions.
- Une progression sans note ni comparaison : seuls les exercices terminés sont comptés.
- Une « Sortie CNV » optionnelle : un rappel doux pour pratiquer avec quelqu’un, au jour que tu choisis.

## Confidentialité

L’application **ne demande pas la permission Internet** : elle ne peut rien envoyer ni recevoir. Tes notes, tes réglages et ton historique restent sur l’appareil et ne sont pas sauvegardés automatiquement. Pour ne pas les perdre, utilise l’export du carnet (un simple fichier texte, non chiffré) et garde-le en lieu sûr.



## Pour les développeurs

| | |
|---|---|
| Langage | Kotlin 2.0 |
| Interface | Jetpack Compose, Material 3, Navigation Compose |
| Données | Room (base locale), DataStore (réglages) |
| Notifications | AlarmManager (alarmes non exactes) |
| Android | minSdk 26, targetSdk 35 |
| Tests | JUnit sur le moteur de planification |

Où trouver quoi :

- `data/ExerciseCatalog.kt` : les exercices (`minutes = 0` : sans durée ; `> 0` : temps dédié)
- `domain/scheduler/WeekPlanner.kt` : le moteur qui répartit les exercices dans le temps
- `data/PrefsRepository.kt` : les réglages et leurs valeurs par défaut
- `data/ReminderService.kt`, `data/SortieService.kt` : rappels et Sortie CNV
- `notifications/` : alarmes et notifications
- `ui/notebook/` : le carnet, les notes guidées et « Revoir un échange »
- `ui/lexicon/` : le lexique des sentiments
- `ui/onboarding/` : la présentation du premier lancement
- `data/NotebookTransfer.kt` : export et import du carnet

Pour ajouter des exercices, ajoute-les dans `ExerciseCatalog.kt` avec un identifiant stable, puis installe la nouvelle version par-dessus l’ancienne : le catalogue est rechargé au lancement, sans toucher aux notes ni à l’historique.

## État du projet

Projet personnel, en développement actif. Quelques limites à connaître :

- les heures de notification sont approximatives : Android ou le fabricant du téléphone peut les retarder pour économiser la batterie ;
- l’export du carnet n’est pas chiffré (mais local) ;
- la bibliothèque s’agrandit par lots.

## Avertissement

Les exercices sont originaux et ne remplacent ni une formation à la CNV, ni un accompagnement. Ce projet est indépendant : il n’est affilié à aucune organisation de CNV.

## Retours et contributions

Les idées, les signalements de problèmes et les propositions d’exercices sont les bienvenus, via les *issues* du dépôt.
