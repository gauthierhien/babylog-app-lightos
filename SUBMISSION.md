# Publication sur la Tool Library (Light Phone III)

Synthèse au 2026-12-13 : dépôt `light-sdk` 0.4.4 (README « Submitting Your Tool », `TOOL_GUIDELINES.md`, `docs/repo`, `docs/tool_metadata`), et retour d'expérience de Countdowns (soumis le 8 décembre, publié le 11) et de Subscriptions (soumis le 13 décembre) sur ce Mac.

## Conditions d'acceptation (TOOL_GUIDELINES.md)

- **Intentionnalité** : objectif clair, usage volontaire, rien qui pousse à revenir vérifier sans cesse, pas de flux infini. Baby Log : on ouvre le tool pour noter un événement ou relire la journée ; pas de notification, pas de recommandation de sieste.
- **Vie privée** : aucune analytics, aucun suivi, aucune collecte ; tout ce qui sort de l'appareil doit être annoncé. Baby Log : rien ne sort du téléphone, aucune requête réseau. Les données restent dans le dossier du tool (visible dans le Tool Manager).
- **Pas de publicité.**
- **Open source** : dépôt GitHub **public** obligatoire ; Light construit et signe depuis un commit public et archive la source.
- **SDK** : construit avec le Light SDK, dernière version au moment de la soumission (vérifier `upstream` avant de soumettre). Dépendances limitées à l'allowlist du plugin. Baby Log ne déclare aucune permission (`permissions = []`).
- **Design** : suivre la philosophie LightOS (composants de l'UI kit, sobriété). Critère subjectif, Light peut faire des retours.
- **Longévité** : favoriser le local plutôt qu'Internet. Baby Log fonctionne entièrement hors ligne ; les courbes OMS sont embarquées dans le tool.
- **Légal** : pas de zone grise vis-à-vis de conditions de tiers (pas de logos de marques). Les courbes de croissance citent leur source (OMS, 2006) et sont présentées comme une référence, pas un avis médical.
- L'acceptation reste à la seule discrétion de Light.

## Contraintes techniques du build Light

- Fichiers lus par le build server : `gradle.properties` (racine, `sdkVersion`), `tool/lighttool.toml`, `tool/build.gradle.kts`, `tool/src/main/`. Le reste est ignoré, le tool est compilé contre une copie figée du SDK, hors ligne.
- `id` unique et définitif (`com.gauthierhien.babylog`), hors des espaces `lightphone` / `thelightphone`.
- `label` : 1 à 50 caractères (« Baby Log »).
- `versionName` semver strict (`1.0.0`), `versionCode` strictement supérieur à la dernière version publiée (`1` pour la première).
- `serverPackage = "com.lightos"` dans le commit soumis (pas la valeur de l'émulateur, laissée en commentaire).

## Démarche sur le dashboard

1. Rendre le dépôt `gauthierhien/babylog-app-lightos` public (accord de Gauthier requis). Vérifier avant qu'aucun fichier privé n'est suivi par git (`device/` et `captures/` sont exclus via `.git/info/exclude`).
2. Créer le tag `v1.0.0` sur le commit à soumettre (après merge de la PR de l'étape 4 sur `main`).
3. [dashboard.thelightphone.com](https://dashboard.thelightphone.com/) : Settings → Account → Developer Account (déjà activé pour Countdowns).
4. Manage Custom Tools → Submit New Tool : URL du dépôt ; le nom de package est lu sur la branche par défaut et ne peut plus changer.
5. Ajouter au moins une image (obligatoire pour l'approbation) : les captures 1080 × 1240 px de `captures/submit/`.
6. Page du tool → Submit build : ref git `v1.0.0` et changelog « First release. ». Une seule build active à la fois.
7. Attendre la build ; en cas d'erreur, « view details » puis « retry build ». En cas de succès : bouton « download apk » et une version « pending approval ».
8. Revue par l'équipe Light, retours par e-mail. Contact : tools@thelightphone.com (les rapports doivent être écrits par un humain, cf. CONTRIBUTING).
9. Publication sur [tools.thelightphone.com](https://tools.thelightphone.com/). Tags retenus : Parental et Health & Fitness (il n'existe ni Health seul ni Lifestyle).

## Points d'expérience (Countdowns, Subscriptions)

- Délai observé : environ 3 jours entre la soumission et la publication pour Countdowns.
- Le build de dev (clé SDK) et le build signé par Light partagent l'id mais pas la signature : désinstaller la version de dev du LP3 avant d'installer depuis la Tool Library. Exporter d'abord les données de test si besoin (dossier `babylog` du Tool Manager).
- Après installation, quitter et relancer le Tool Manager du téléphone pour qu'il voie le dossier du tool.
- Les workflows Release et Release Preview hérités de `light-sdk` échouent faute de secrets : désactivés sur GitHub (accord de Gauthier le 2026-12-12), PR Check gardé.

## Checklist de soumission

- [x] SDK à jour avec `upstream` (0.4.4, vérifié le 2026-12-13), `./gradlew check` et build release de `:tool` propres en local
- [x] `lighttool.toml` : `versionName = "1.0.0"`, `versionCode = 1`, `serverPackage = "com.lightos"`
- [x] Aucune permission déclarée, aucun code réseau dans `tool/`
- [x] README public : description, vie privée, données OMS (pas un avis médical), licence MIT
- [x] Captures 1080 × 1240 dans `captures/submit/` (exclues de git, restent sur le Mac)
- [x] Test de la build release sur le LP3 par Gauthier le 2026-12-13 (saisie, édition, suppression, tendances, unités, mode avion), dossier Tool Manager lisible et restauration vérifiée
- [x] PR de l'étape 4 mergée sur `main` (#3, fcd04bc)
- [x] Dépôt public (accord Gauthier), tag `v1.0.0` (2026-12-13)
- [x] Tool créé sur le dashboard (tags Parental et Health & Fitness), 3 images ajoutées, build `v1.0.0` soumise
- [x] Build réussie (version 1, « pending approval », 2026-12-13)
- [ ] Version approuvée et visible sur tools.thelightphone.com
