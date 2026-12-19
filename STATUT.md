# Statut du projet : version 0.9.0

Légende : [NC] écrit, non compilé, non testé / [COMP] compilé + tests unitaires passés, à tester sur le téléphone / [OK] vérifié sur le téléphone

## Vérifié par l'utilisateur
- [OK] La version 0.1.0 se compile avec Android Studio et s'installe sur le téléphone.
- [OK] La version 0.4.0 fonctionne.
- [COMP] La version 0.9.0 se compile en APK debug (`assembleDebug`) et passe les 23 tests unitaires (`testDebugUnitTest`).

## Nouveautés de la version 0.9.0 (toutes [COMP])
- Carnet et « Revoir un échange » : ouvrir une note existante juste pour la lire ne modifie plus sa date (`updatedAt`) ; elle ne passe en « plus récente » que si quelque chose est vraiment modifié.
- Présentation de départ : passée à 6 pages (page 4 « Tes outils », nouvelle page 5 « Ton carnet et tes échanges », page 6 « À ton rythme » avec description de « Sortie CNV »).
- Présentation versionnée (`ONBOARDING_VERSION = 2`) : elle ne réapparaît après une mise à jour que lorsque la présentation a été modifiée (une fois vue, elle ne revient plus pour les mises à jour suivantes qui n'y touchent pas).
- « Sortie CNV » en deux modes au choix :
  - « Aléatoire » : durée libre (« Autour de X jours / semaines / mois »), avec aléatoire d'environ ±25 % autour de cette durée, heure aléatoire dans les horaires habituels, message « Cette semaine, organise une sortie CNV… » et nouveau tirage automatique après réception.
  - « Régulier » : date de départ au calendrier, heure, choix « Une fois » ou « Tous les X jours / semaines / mois », et plusieurs jours cochables en mode semaines.
- Pas de migration de base de données (aucune table ne change).

## Nouveautés de la version 0.8.0 (toutes [NC])
- Bouton « Lexique des sentiments » dans l'écriture d'une note (sous « Me le rappeler ») et dans la fiche d'exercice
  (entre « Me le rappeler » et la note). Il ouvre le lexique avec un retour, le texte écrit est conservé.
- Titre d'une note : majuscule automatique au clavier, et forcée à l'enregistrement.
- Carnet : « Revoir un échange » ajouté au bouton « Catégorie » (filtre sur ce type de note) ; plus de mention
  « Guidée » ou « Libre » ; catégorie colorée à gauche (orange, bleu, violet), date à droite ; les notes de type
  discussion s'affichent avec « Revoir un échange » et n'ont aucune autre catégorie.
- Sélection multiple : appui long, barre avec le nombre de notes, suppression avec confirmation, retour pour quitter.
  Les rappels des notes supprimées sont supprimés aussi.
- Réglages, section Notifications : « Sortie CNV » (désactivée par défaut) : jour, heure, répétition chaque semaine,
  toutes les 2 semaines ou chaque mois (même jour de la semaine, même rang). Alarme non exacte reprogrammée après
  chaque déclenchement, au redémarrage, à un changement d'heure ou de fuseau et à l'ouverture de l'application.
- Pas de migration de base de données (aucune table ne change).

## Nouveautés de la version 0.7.0
- Rappels : « Me le rappeler » sur une fiche d'exercice ou dans une note (une fois, tous les jours, chaque semaine),
  carte « Mes rappels » sur l'accueil. Un rappel ne compte pas dans le décompte.
- Catégories des notes : menu « Aucune » (par défaut), « À relire », « En parler en CNV » ; bouton « Catégorie »
  dans le carnet pour filtrer. Les anciennes catégories libres restent affichées sur leurs notes.
- Note guidée : couleurs par groupe (palette B), blocs bleutés neutres pour titre, notes et catégorie.
- Réglages : explication de « Part du travail sur soi » ; horaires en deux modes exclusifs, « Aléatoire »
  (début, fin, imprévisibilité) ou « Mes plages » (plusieurs plages, heure au hasard dans chaque plage).
- Carnet : bouton « Revoir un échange » à côté de « Créer une note » : on note une discussion réplique par réplique,
  avec un guide pour la refaire en CNV (mes répliques) et pour se mettre à la place de l'autre (ses répliques).
  Elle est enregistrée dans le carnet avec la mention « Discussion », incluse dans l'export et l'import.
- Base de données version 4 (migration 3 vers 4).

## Nouveautés de la version 0.6.0
- Options développeur retirées des réglages.
- Double flèche de défilement sans fond : ombrage décalé de la couleur du fond.
- Carnet : « Créer une note » en haut à gauche (ouvre une note libre, le type se change dans la note),
  loupe à droite qui ouvre le champ de recherche, trois petits carrés « Toutes les notes », « Plus récentes »,
  « Plus anciennes » en caractères plus petits, notes libres et guidées toujours mélangées.
- Présentation : « remercier » à la place de « dire merci ».
- Réglages : phrases sur les cycles et sur les heures approximatives retirées, texte de confidentialité reformulé.
- Défilement des réglages : non modifié en attendant le test de la version « release ».

## À vérifier
- Fluidité des réglages en version « release » (README) : si ça accroche encore, découper la page en blocs plus légers.

## Nouveautés de la version 0.5.0
- 20 nouveaux exercices (59 au total : 20 sur soi, 39 relationnels), dont 2 à temps dédié.
- Présentation au premier lancement : 5 écrans à faire glisser, dessins animés une seule fois,
  bouton « Passer », demande d'autorisation des notifications à la fin.
- Bouton « Revoir la présentation » dans les réglages. Une installation déjà utilisée ne la revoit pas toute seule.

## Vérifié par l'utilisateur
- [OK] La version 0.4.0 fonctionne.

## Nouveautés de la version 0.4.0
- Sélection : cadre vert-bleu et fond vert pâle (style C) sur tous les sélecteurs.
- Changer d'exercice : sur une fiche d'exercice proposé, un autre exercice est tiré au hasard
  (l'ancien n'est ni compté ni ignoré, il revient plus tard dans la rotation).
- Exercice libre sur l'accueil : exercice tiré au hasard, ne compte pas dans le décompte, marqué « Libre »
  dans l'historique. Un exercice ouvert depuis la bibliothèque, l'historique ou une note ne compte pas non plus.
- « Prochain exercice » retiré de l'accueil. « 7 derniers jours » ouvre la Progression, retirée des réglages.
- Niveaux (débutant, intermédiaire, avancé) supprimés de l'interface et des réglages.
- Carnet : « Toutes les notes » (mélange libres et guidées), « Créer » centré sous le bouton actif,
  type de note modifiable en haut de la note, consigne de l'exercice rappelée en haut (touche pour ouvrir la fiche).
- Historique : titres cliquables.
- Après une notification : « Terminé », « Plus tard », « À finir plus tard » ramènent à l'accueil.
- Double flèche de défilement en bas des écrans qui ne tiennent pas.
- Titres de section en gras et plus gros.
- Réglages en liste paresseuse (défilement plus fluide).
- Batterie : tâche de fond de 12 h supprimée (une seule alarme au changement de cycle), plus de travail
  inutile au démarrage du processus.
- Version « release » ajoutée pour juger la vraie fluidité (voir README).
- Base de données version 3 (migration 2 vers 3).

## Nouveautés de la version 0.3.0 (toutes [NC])
- Durées : seuls 11 exercices sur soi (écriture, réflexion) ont un temps dédié. Les exercices relationnels
  et trois exercices sur soi rapides n'ont plus de durée : « Aujourd'hui, si l'occasion se présente : … ».
- Réglage « Temps par séance » (par défaut 15 min) : change seulement le temps indiqué pour les exercices à temps dédié.
- « Terminé » ou « À finir plus tard » : l'exercice est reproposé une fois, dans 2 à 5 jours, à la place
  d'une proposition normale. Après deux reports, l'application demande de le terminer ou de le laisser de côté.
  La fiche montre les notes du carnet liées à l'exercice.
- Réglage « Exercices par semaine » (1 à 20, 7 par défaut) à la place de l'objectif en minutes.
- Cycle fixe de 15 jours. Plus de règle « plus au début ». Jours inégaux, horaires variables.
- Rotation : un exercice ne revient qu'après les autres (le moins récent d'abord), « à retravailler » revient
  plus souvent, au plus un exercice à temps dédié par jour et un tiers du total.
- Réglages : heure de début / heure de fin, explication de l'imprévisibilité, plus et moins avec appui long,
  valeur saisissable au clavier, option développeur (notification dans 5 secondes).
- Écrans : lexique des sentiments et émotions (barre du bas et carte d'accueil), progression dans les réglages,
  cartes Carnet et Réglages retirées de l'accueil, thème clair version A, icône « CNV ».
- Bibliothèque : plusieurs catégories cochables à la fois.
- Carnet : boutons « Note libre » / « Note guidée » (le plein suit l'actif), bouton « Créer »,
  bouton « Enregistrer » dans les notes, export et import (fichier JSON, sans doublons).
- Base de données version 2 avec migration (les notes de la version 0.2 sont conservées).

## Limites connues
- 39 exercices. La bibliothèque s'agrandit en ajoutant des lignes dans ExerciseCatalog.kt (identifiants stables).
- Pour ajouter des exercices plus tard : installer la nouvelle version par-dessus l'ancienne, sans désinstaller,
  en compilant toujours depuis le même ordinateur (même signature).
- Pas de schéma Room exporté.
- Les heures de notification sont approximatives (économie d'énergie d'Android).
- L'export du carnet n'est pas chiffré.

## Règles du moteur de planification
- Cycle de 15 jours qui commence le jour de la première ouverture.
- Nombre d'exercices = réglage par semaine × 15 / 7, proportionnel au temps restant (aucune dette).
- Maximum par jour, jours actifs, plage horaire, 2 heures minimum entre deux exercices le même jour.
- Équilibre 30 % sur soi / 70 % relationnel (réglable), pas deux fois la même catégorie de suite.
