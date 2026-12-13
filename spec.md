# Babylog : spec v1

Tool LightOS pour Light Phone III. Journal des événements de la vie d'un bébé, timeline en vue principale, vue Tendances. Inspiré de Napper (iOS), sans recommandation d'heures de sieste, repensé pour l'interface du Light Phone.

- Dossier : `~/Projects/babylog-app-lightos` (Mac mini), clone de `lightphone/light-sdk` 0.4.4 (remote `upstream`). Le code du tool vit uniquement dans `tool/`.
- Dépôt : `gauthierhien/babylog-app-lightos` (privé, rendu public avant soumission).
- Id du tool : `com.gauthierhien.babylog`. Linear : projet "Babylog App LightOS" (P-GAU-27).
- Rédigée le 2026-12-12. Toute modification ultérieure met à jour la section concernée et note la date.

Légende : **[Fait]** constaté, **[Décision]** choix arrêté, **[Hypothèse]** à valider.

## 1. Contexte

**Problème.** Les parents qui ont choisi un Light Phone n'ont aucun outil pour noter siestes, repas et couches. Ils reprennent un smartphone pour Napper ou équivalent, avec ses notifications et ses recommandations.

**Utilisateurs.** Un ou deux parents d'un bébé de 0 à 2 ans, souvent d'une main, souvent la nuit, souvent en retard sur l'heure réelle de l'événement.

**Objectifs mesurables.**
1. Logger un événement "maintenant" en 2 taps maximum depuis l'ouverture du tool.
2. Corriger l'heure de début d'une sieste déjà lancée en 4 taps maximum.
3. Voir d'un coup d'œil depuis combien de temps le bébé dort ou est éveillé.
4. v1 acceptée sur la Tool Library officielle (https://tools.thelightphone.com/).

**Ce qu'on reprend de Napper [Fait, captures IMG_2953 à 2961].**
- Grille "Ajouter" des 11 types, chacun avec "il y a 2h42" sous le libellé (IMG_2961).
- Liste du jour en ordre antichronologique, une ligne par événement (libellé, détail, heure ou plage), et entre les blocs des séparateurs "Fin de la période d'éveil de 02h14m" / "de sommeil de 03h46m" (IMG_2954).
- Carte "en cours" pour une sieste lancée : "Première sieste, a commencé 10:30, il y a 25 min" (IMG_2954), et un compteur central "Endormi(e) depuis 25 min" (IMG_2953).
- Fiche d'édition par type : grande heure, "il y a 1h40", détails par choix, commentaire, suppression (IMG_2955 à 2958).
- Tendances par période avec chips de catégorie, une courbe ou des barres par jour, et une moyenne (IMG_2959, 2960).

**Ce qu'on laisse [Décision].** Recommandations d'heures de sieste, horloge circulaire, sons et histoires, cadeaux et profils multiples, emojis 3D et couleurs, cloche de rappel, pauses dans une sieste, poids de couche.

## 2. Périmètre

**Inclus v1.**
- Les 12 types d'entrée : Réveil (matin), Coucher (soir), Sieste (début et fin), Réveil nocturne, Biberon, Allaitement, Tirage de lait, Repas solide, Change, Température, Médicament, et Note libre (événement non référencé, ajoutée le 2026-12-12).
- Timeline du jour (vue principale), navigation jour par jour.
- Événements "en cours" (Sieste, Réveil nocturne, Allaitement) avec arrêt en un tap.
- Édition de tout événement après coup : heures, détails, note ; suppression avec confirmation.
- Tendances et statistiques sur 7 ou 30 jours, chiffres clés et graphiques.
- Réglages : prénom, date de naissance (âge affiché), unités.
- Données locales en JSON, visibles dans le Tool Manager et sauvegardées par les backups LightOS.

- Pesée et courbe de poids comparée aux percentiles OMS (ajouté le 2026-12-13, GAU-590).

**Exclus v1.** Recommandations de sieste, notifications et rappels, plusieurs bébés, synchronisation entre deux téléphones, export CSV, courbe de taille, photos.

**Plus tard (backlog).** Deuxième bébé, export CSV via Tool Manager, poids et taille, pauses dans une sieste, sync entre parents.

## 3. Parcours

### 3.1 Logger un événement maintenant
1. Depuis la timeline, tap sur `LOG`.
2. Écran Ajouter : liste des 12 types, chacun avec "2h42 ago" depuis la dernière occurrence.
3. Tap sur un type.
   - Type ponctuel (Réveil, Coucher, Biberon, Tirage, Solide, Change, Température, Médicament) : l'événement est créé à l'heure courante avec les détails par défaut (dernière valeur utilisée), puis on ouvre sa fiche pour ajuster. `DONE` revient à la timeline.
   - Type à durée (Sieste, Réveil nocturne, Allaitement) : l'événement démarre maintenant, retour direct à la timeline qui l'affiche en tête "en cours".
   - Note : ouvre directement la saisie de texte (`LightExternalTextEntry`) ; une note vide n'est pas enregistrée.

### 3.2 Arrêter un événement en cours
1. La timeline affiche en tête "Napping · 25 min" avec `STOP` dans la barre du bas.
2. Tap `STOP` : fin = maintenant. L'événement devient une plage dans la liste.

### 3.3 Corriger après coup (cas "j'ai lancé la sieste en retard")
1. Tap sur la ligne de l'événement (en cours ou terminé).
2. Fiche : tap sur la ligne "Start 10:30".
3. Sélecteur d'heure (même principe que Countdowns, inspiré du Calendar natif), choix 10:15, `SET`.
4. Retour à la fiche, durée recalculée. `DONE`.

### 3.4 Logger un événement passé
1. Écran Ajouter, tap sur un type puis correction de l'heure comme en 3.3. Un événement à durée lancé ainsi peut recevoir une fin tout de suite.

### 3.5 Allaitement
1. Tap Allaitement : démarre côté gauche par défaut, ou le côté opposé au dernier allaitement.
2. En tête de timeline : "Breastfeeding · L · 6 min" avec `SWITCH` et `STOP`.
3. `SWITCH` clôt le segment courant et en ouvre un sur l'autre côté.

### 3.6 Consulter les tendances
1. Depuis la timeline, `STATS`.
2. Écran Tendances : période 7 jours (défaut) ou 30 jours, une page par catégorie (Sommeil, Repas, Couches, Santé), chiffres clés en haut, graphique dessous.
3. Flèches ou tap pour changer de catégorie.

### 3.6 bis Barre de la timeline (décidé le 2026-12-13)
- Barre native icône, texte, icône : roue crantée (Settings) à gauche, `STATS` au centre, `+` (Log) à droite.
- `STOP` et `SWITCH` d'un événement en cours sont dans l'en-tête d'état, à droite de "Asleep 25 min" ou de la ligne d'allaitement.
- Trends : catégories Sleep, Feeding, Diapers, Growth, Health. Growth montre les pesées selon l'âge sur les percentiles OMS 3, 15, 50, 85, 97 (poids pour l'âge, 0 à 24 mois, selon le sexe), avec dernier poids, percentile et prise par semaine. La période 7 / 30 jours ne s'y applique pas.
- Settings : Name, Birth date, Age, Sex, Volume (ml / oz), Temperature (°C / °F), Weight (kg / lb), About.

### 3.7 Premier lancement
1. Timeline vide avec "No entries today. Tap LOG to add one."
2. Réglages accessibles depuis l'en-tête (prénom et date de naissance facultatifs).

## 4. Écrans et composants

Composants natifs du SDK (`com.thelightphone.sdk.ui`) [Fait, liste du SDK 0.4.4] : `LightTopBar`, `LightBottomBar`, `LightBarButton`, `LightText`, `LightIcon` / `LightIcons`, `LightClickable` (tap seul), `LightScrollView`, `LightGrid`, `LightTextField`, `LightExternalTextEntry`, `LightTextInputEditor`, `LightFullscreenModal`, `LightModalManager`, `LightProgressBar`, `LightKeyHandler`, `LightTheme`.

Contraintes connues des tools précédents [Fait, Countdowns et Trails] : pas d'appui long, pas de composant liste, dialogue ou interrupteur (lignes et confirmations faites à la main, confirmation = écran dédié), libellés de barre en CAPITALES, molette laissée au système, pas d'animation, affichage en niveaux de gris, pas de librairie de graphiques (dessin Compose `Canvas`).

| Écran | Composants | États |
|---|---|---|
| **Timeline** (vue principale) | `LightTopBar` (jour : "Today", "Yesterday", "Fri 12 Dec", flèches précédent / suivant), en-tête d'état (`LightText` grand : "Asleep 25 min" / "Awake 1h10"), `LightScrollView` de lignes `lightClickable` (heure ou plage à gauche, libellé et détail), séparateurs "Awake 2h14" / "Slept 3h46". `LightBottomBar` : `LOG`, `STATS`, et `STOP` / `SWITCH` si un événement est en cours | Vide (message), jour passé sans en-tête d'état, événement en cours en tête, jour futur interdit |
| **Ajouter** | `LightTopBar` "Log", `LightScrollView` de 12 lignes (libellé, "2h42 ago") ou `LightGrid` si la grille passe à l'écran [Hypothèse, à trancher au spike] | Jamais vide ; type à durée grisé s'il est déjà en cours (tap ouvre l'événement en cours) |
| **Fiche événement** | `LightTopBar` (type), lignes Start / End (heure + "Today"), lignes de détail (choix cycliques au tap ou sous-écran de choix), quantité avec `-` / `+` par pas, ligne Note (`LightExternalTextEntry`). Barre : `DELETE`, `DONE` | Création, édition, événement en cours (End = "Now", `STOP`), erreur "End before start" |
| **Sélecteur d'heure / date** | Repris de `Pickers.kt` de Countdowns (`TimePickerScreen`, `DatePickerScreen`). Barre : `CANCEL`, `SET` | Heure future refusée |
| **Sélecteur de choix** | Liste de choix `lightClickable`, coche sur le choix actif | |
| **Confirmation suppression** | Écran dédié, texte "Delete this nap?", barre `CANCEL`, `DELETE` | |
| **Tendances** | `LightTopBar` (catégorie + période), chiffres clés (`LightText`), graphique `Canvas` (barres par jour, ligne de moyenne pointillée, sans cadre), barre `7 DAYS` / `30 DAYS`, `PREV` / `NEXT` | Pas assez de données ("Log a few days to see trends"), jours sans donnée visibles comme vides |
| **Réglages** | Lignes : Name, Birth date, Volume (ml / oz), Temperature (°C / °F), About | |
| **À propos** | Version, lien du code source, mention "No data leaves this phone" | |

## 5. Modèle de données

### 5.1 Événement [Décision]

```json
{
  "id": "uuid",
  "type": "nap",
  "start": "2026-12-12T10:30:00+01:00",
  "end": "2026-12-12T11:05:00+01:00",
  "details": { "place": "bed" },
  "note": "",
  "updatedAt": "2026-12-12T11:06:12+01:00"
}
```

- `start` obligatoire, `end` nul pour un événement ponctuel ou en cours. Heures ISO 8601 avec décalage (survit aux changements d'heure et aux voyages).
- Unités stockées en métrique (ml, °C) ; conversion à l'affichage seulement.
- Clés de type et de détail en anglais, stables (jamais traduites).

### 5.2 Les 12 types

| Type (`type`) | Libellé UI | Forme | Détails (`details`), tous facultatifs |
|---|---|---|---|
| `wake` | Woke up | Ponctuel | `mood`: bad / neutral / good ; `how`: woken / natural |
| `bedtime` | Bedtime | Ponctuel | `mood` |
| `nap` | Nap | Durée | `place`: bed / arms / carrier / stroller / car / breast / bottle / nearby ; `fallAsleep`: quick / long / upset |
| `night_waking` | Night waking | Durée | `reason` (texte court) |
| `bottle` | Bottle | Ponctuel | `ml` (pas de 10) ; `milk`: formula / breast / other |
| `breastfeeding` | Breastfeeding | Durée | `segments`: liste de `{side: left/right, start, end}` ; `start`/`end` = premier début / dernière fin |
| `pumping` | Pumping | Ponctuel | `ml` (total) ; `side`: left / right / both |
| `solids` | Solids | Ponctuel | `food` (texte, derniers aliments proposés) ; `amount`: little / some / lots |
| `diaper` | Diaper | Ponctuel | `content`: dry / wet / dirty / mixed |
| `temperature` | Temperature | Ponctuel | `celsius` (pas de 0,1) |
| `medication` | Medication | Ponctuel | `name` (texte, derniers noms proposés) ; `dose` (texte) |
| `weight` | Weight | Ponctuel | `grams` (pas de 10 g, ou 1 oz en lb) ; ajouté le 2026-12-13 |
| `note` | Note | Ponctuel | aucun : le texte va dans `note` (obligatoire, non vide) ; la timeline affiche sa première ligne |

### 5.3 Stockage [Décision]

- `files/shared/babylog/events-YYYY-MM.json` via `LightFileShare` : un fichier par mois (selon `start`), pour que les backups ne renvoient que le mois modifié.
- `files/shared/babylog/settings.json` : prénom, date de naissance, unités, dernières valeurs utilisées.
- Tool Manager : `capabilities = ["tool-manager-provider"]`, une feuille `babylog` avec `canBeBackedUp = true` (le `path` doit tenir en un segment).
- Écriture atomique (fichier temporaire puis renommage) ; un fichier illisible est mis de côté (`.bad`) sans bloquer les autres mois.

## 6. Règles métier

1. Un seul événement en cours par type à durée ; Sieste et Réveil nocturne ne peuvent pas être en cours en même temps.
2. Démarrer une Sieste ou un Coucher alors qu'un Réveil nocturne est en cours clôt ce dernier à la même heure.
3. Aucune heure dans le futur (marge 1 min).
4. `end` est toujours postérieur à `start` ; sinon la fiche refuse `DONE` et affiche "End before start".
5. Un événement appartient au jour calendaire de son `start` ; une plage qui passe minuit s'affiche sur les deux jours avec la mention "from yesterday" / "until tomorrow".
6. **Sommeil de nuit** = de `bedtime` au `wake` suivant, moins les `night_waking` compris dedans. Un `bedtime` sans `wake` suivant reste "en cours" jusqu'au prochain `wake`.
7. **Sommeil total d'une journée** = siestes de la journée + nuit qui commence le soir de cette journée.
8. **Période d'éveil** = intervalle entre la fin d'un sommeil (`wake`, fin de `nap`, fin de `night_waking` exclue) et le début du sommeil suivant (`nap` ou `bedtime`). Affichée en séparateur dans la timeline et en en-tête "Awake 1h10".
9. En-tête d'état : "Asleep X" si une sieste est en cours ou si le dernier événement de sommeil est un `bedtime` sans `wake` ; sinon "Awake X" depuis la fin du dernier sommeil ; rien si aucun sommeil logué depuis 24 h.
10. "Il y a" sur l'écran Ajouter = depuis le `start` (ponctuel) ou la fin (durée) de la dernière occurrence ; rien au-delà de 7 jours.
11. Les détails par défaut d'un nouvel événement reprennent ceux du dernier événement du même type (quantité de biberon, nom de médicament).
12. Âge affiché "2 months 10 days" (ou "3 weeks 2 days" avant 2 mois) si la date de naissance est connue.
13. Tendances : une journée sans aucun événement est exclue des moyennes ; la journée en cours est exclue des moyennes mais visible sur le graphique.
14. Chiffres clés par catégorie :
    - Sommeil : total moyen / jour, nuit moyenne, nombre et durée moyenne des siestes, plus long sommeil d'une traite, heure moyenne de coucher et de réveil.
    - Repas : biberons / jour, ml / jour, allaitements / jour et minutes / jour, repas solides / jour, tirage ml / jour.
    - Couches : changes / jour, dont mouillées, sales, mixtes.
    - Santé : dernières températures et médicaments sur la période (liste, pas de graphique).

## 7. Critères d'acceptation

**Logger maintenant.**
Étant donné la timeline ouverte, quand je tape `LOG` puis Diaper, alors un change est créé à l'heure courante avec le dernier contenu utilisé, sa fiche s'ouvre et `DONE` me ramène à la timeline où il apparaît en tête.

**Démarrer et arrêter une sieste.**
Étant donné aucune sieste en cours, quand je tape `LOG` puis Nap, alors la timeline affiche "Asleep 0 min" et `STOP` ; quand je tape `STOP` 25 minutes plus tard, alors la sieste devient une plage de 25 min et l'en-tête passe à "Awake 0 min".

**Corriger un début.**
Étant donné une sieste en cours démarrée à 10:30, quand j'ouvre sa fiche et règle Start à 10:15, alors la timeline et l'en-tête affichent une durée calculée depuis 10:15.

**Refuser une incohérence.**
Étant donné une sieste 10:30 - 11:00, quand je règle End à 10:00, alors `DONE` est refusé et la fiche affiche "End before start".

**Supprimer.**
Étant donné un biberon, quand je tape `DELETE` puis confirme, alors il disparaît de la timeline et du fichier du mois ; quand je tape `CANCEL`, rien ne change.

**Allaitement par côté.**
Étant donné un allaitement en cours côté gauche depuis 6 min, quand je tape `SWITCH`, alors un segment droit démarre ; quand je tape `STOP`, alors l'événement affiche "L 6 min · R 4 min".

**Naviguer dans les jours.**
Étant donné la timeline d'aujourd'hui, quand je tape la flèche précédente, alors j'affiche hier sans en-tête d'état ; la flèche suivante est absente sur aujourd'hui.

**Tendances.**
Étant donné 7 jours de données, quand j'ouvre `STATS`, alors je vois le sommeil total moyen par jour, un graphique de 7 barres avec la moyenne en pointillé, et je peux passer à 30 jours et aux autres catégories.

**Persistance et sauvegarde.**
Étant donné des événements logués, quand je redémarre le téléphone, alors ils sont tous là ; et le dossier Babylog apparaît dans le Tool Manager avec un fichier par mois.

## 8. Cas limites

- **Hors ligne** : sans objet, le tool n'utilise jamais le réseau (aucune permission `INTERNET`).
- **Changement d'heure** : heures stockées avec décalage ; une nuit de 23 h ou 25 h est comptée à sa vraie durée.
- **Oubli d'arrêter** : une sieste en cours depuis plus de 6 h ou un allaitement depuis plus de 90 min s'affiche "Still napping? 6h12", sans arrêt automatique.
- **Fichier corrompu ou édité à la main** via le Tool Manager : mis de côté, message discret dans Réglages, les autres mois restent lisibles.
- **Beaucoup d'événements** (12 changes et 10 repas par jour) : la timeline défile, aucune limite de nombre.
- **Texte long** (note, nom de médicament) : tronqué à une ligne dans la timeline, entier dans la fiche.
- **Lisibilité** : écran en niveaux de gris, cibles de tap d'au moins une ligne pleine largeur, textes à la taille LightOS, contraste vérifié en gris. LightOS inverse lui-même l'écran en mode clair.
- **Nuit** : aucune vibration, aucun son, aucun écran blanc plein.

## 9. Non fonctionnel

- **Confidentialité** : aucune analytics, aucun réseau, données uniquement dans `files/shared/babylog`, mention dans À propos et la fiche Tool Library.
- **Performance** : ouverture de la timeline sous 300 ms avec un an de données (lecture du seul mois courant et du précédent) ; Tendances 30 jours sous 500 ms. Mesuré sur build release.
- **Énergie** : aucun travail en arrière-plan ; les compteurs "en cours" ne se rafraîchissent qu'à l'écran (une fois par minute).
- **Tests** : JVM `kotlin.test` pour le modèle, le stockage et les calculs (paquets sans import `android.*`).
- **Conformité Tool Library** [Fait, `TOOL_GUIDELINES.md`] : intentionnalité (pas de flux infini, la timeline est bornée à un jour), confidentialité, pas de publicité, code open source, SDK uniquement, design cohérent avec LightOS, fiabilité locale.

## 10. Questions ouvertes

1. **Langue de l'interface** : tranchée le 2026-12-12, anglais seul (LightOS n'existe pas en français).
2. **Unités** : tranchée le 2026-12-12, ml / °C par défaut avec réglage oz / °F dès la v1.
3. **Grille ou liste** pour l'écran Ajouter : à trancher au spike (12 entrées sur 1080 x 1240).
4. **Nom public** : "Babylog" ou autre (vérifier qu'aucun tool homonyme n'existe sur la Tool Library, la page étant rendue côté client et non vérifiée à ce jour).
5. **Détails des types** : tableau 5.2 validé par Gauthier le 2026-12-12, avec le type Note libre en plus.

## 11. Stories

Chaque story est une issue Linear du projet "Babylog App LightOS" (P-GAU-27). Estimation relative en points (1, 2, 3, 5, 8).

### Étape 2 : saisie et timeline

**S1 (GAU-565). Socle du tool et spikes** (3)
Valeur : un tool vide qui s'installe sur l'émulateur et le LP3, et les incertitudes du SDK levées.
- `lighttool.toml` (id, label, aucune permission, `orientation = "portrait"`, `tool-manager-provider`), `AGENTS.md`, workflows Release désactivés après accord.
- Spikes : grille ou liste de 12 entrées, reprise de `Pickers.kt`, `LightFileShare` et Tool Manager.
- Critère : le tool s'ouvre sur l'émulateur LP3 et sur le téléphone, et chaque spike a une conclusion notée dans `AGENTS.md`.

**S2 (GAU-566). Modèle et stockage** (5)
Valeur : les données survivent et se sauvegardent.
- Modèle des 12 types, sérialisation JSON, fichier par mois, écriture atomique, fichiers corrompus mis de côté, feuille Tool Manager sauvegardée.
- Critère : section 7 "Persistance et sauvegarde" ; tests JVM sur lecture, écriture, changement d'heure et fichier corrompu.

**S3 (GAU-567). Écran Ajouter et événements ponctuels** (3)
Valeur : logger maintenant en 2 taps.
- Liste des 12 types avec "il y a", création immédiate, valeurs par défaut reprises du dernier événement.
- Critère : section 7 "Logger maintenant" ; règles 10 et 11.

**S4 (GAU-568). Événements en cours** (5)
Valeur : suivre une sieste, un réveil nocturne ou un allaitement en direct.
- Démarrage, en-tête "en cours", `STOP`, `SWITCH` de côté, garde-fous (règles 1, 2), "Still napping?".
- Critères : section 7 "Démarrer et arrêter une sieste" et "Allaitement par côté".

**S5 (GAU-569). Timeline du jour** (5)
Valeur : la vue principale, lisible d'un coup d'œil.
- Lignes, plages, séparateurs d'éveil et de sommeil, en-tête d'état, navigation jour par jour, état vide, plages à cheval sur minuit.
- Critère : section 7 "Naviguer dans les jours" ; règles 5, 8, 9.

**S6 (GAU-570). Édition après coup** (5)
Valeur : corriger une heure ou un détail sans tout refaire.
- Fiche par type, sélecteurs d'heure et de date, choix, quantités, note, suppression avec écran de confirmation, validations.
- Critères : section 7 "Corriger un début", "Refuser une incohérence", "Supprimer" ; règles 3 et 4.

### Étape 3 : tendances et statistiques, test sur LP3

**S7 (GAU-571). Calculs statistiques** (5)
Valeur : des chiffres justes, testés.
- Nuit, sommeil total, périodes d'éveil, moyennes par catégorie, exclusions (règles 6, 7, 13, 14), en Kotlin pur.
- Critère : tests JVM sur un jeu de 14 jours écrit à la main, dont un changement d'heure.

**S8 (GAU-572). Écran Tendances** (5)
Valeur : voir l'évolution sur une semaine ou un mois.
- Catégories, période 7 / 30 jours, chiffres clés, barres `Canvas` avec moyenne pointillée, état "pas assez de données".
- Critère : section 7 "Tendances" ; lisible en niveaux de gris.

**S9 (GAU-573). Réglages et À propos** (2)
Valeur : âge du bébé et unités adaptées.
- Prénom, date de naissance, ml / oz, °C / °F, À propos (code source, confidentialité).
- Critère : règle 12 ; changer d'unité ne modifie aucune donnée stockée.

**S10 (GAU-574). Test sur le Light Phone III** (3)
Valeur : valider l'usage réel, la nuit, d'une main.
- Installation via Tool Manager, une journée réelle loguée, backup vérifié, mesures de performance sur build release.
- Critère : objectifs 1 à 3 de la section 1 vérifiés sur le téléphone ; bugs ouverts en issues.

### Étape 4 : finition et soumission

**S11 (GAU-575). Finition** (3)
Valeur : un tool qui ressemble à LightOS.
- Revue design avec Gauthier, icône, textes, cas limites de la section 8, build release.
- Critère : aucune issue bloquante ouverte ; build release installée sur le LP3.

**S12 (GAU-576). Soumission Tool Library** (3)
Valeur : distribution officielle.
- README public, repo rendu public (accord de Gauthier), captures, fiche, soumission sur le tableau de bord Light, suivi des retours jusqu'à acceptation.
- Critère : tool publié sur https://tools.thelightphone.com/.
