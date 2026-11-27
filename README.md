# KADENZ — application Android (v0.3)

Jeu de cartes de vitesse pour 2 à 4 joueurs : vider sa pile avant les autres, chacun sur son propre plateau.

**Nouveautés de la v0.3** : **14 langues** (choix au premier lancement et dans le profil), page **Règles et calcul des points** (formule Glicko-2 et exemples chiffrés), **boîtes de dialogue** aux couleurs de la DA, **effets visuels d'attaque**, **niveau de l'entraînement** au choix, **suppression du compte** (serveur et téléphone).

Depuis la v0.2 : mode **en ligne** (parties privées avec code, partie rapide classée, profil, classement), **tutoriel interactif**, interface suivant la **DA**.

## Ouvrir et lancer

1. Android Studio récent, JDK 17, appareil ou émulateur Android 7.0+ (API 24).
2. `File > Open` sur ce dossier, laisser Gradle se synchroniser.
3. Lancer. **Sans aucune configuration**, le tutoriel et l'entraînement fonctionnent. Les modes en ligne affichent « non configuré » tant que Firebase n'est pas branché.

### Activer le mode en ligne

1. Déployer le back-end : voir `kadenz-back/README.md` (projet Firebase, Authentication anonyme, base en europe-west1, forfait Blaze, `firebase deploy`).
2. Enregistrer l'application Android dans Firebase avec le nom de package **`fr.accentweb.kadenz`**, télécharger `google-services.json` et le placer dans **`app/`**.
3. Relancer le build : le plugin Firebase s'active automatiquement dès que le fichier existe. Aucun autre changement de code.

Développer contre les émulateurs Firebase : `./gradlew installDebug -PkadenzEmulator=true`.

### Polices (DA : Poppins)

Les fichiers ne sont pas inclus (à télécharger sur Google Fonts, licence OFL). Déposez-les dans `app/src/main/res/font/` sous ces noms exacts, l'application les utilisera sans autre modification :
`poppins_regular.ttf`, `poppins_medium.ttf`, `poppins_bold.ttf`, `poppins_extrabold.ttf`. Sans eux, des polices système proches sont utilisées.

## Les écrans

| Écran | Rôle |
|---|---|
| Accueil | JOUER (partie rapide classée), PARTIE PRIVÉE, ENTRAÎNEMENT ; en bas : profil, classement, réglages |
| Tutoriel | Plateau scénarisé de 13 étapes : on joue chaque geste, le coup attendu pulse en or. Proposé au premier lancement, rejouable depuis les réglages |
| Partie privée | Créer une partie (code de 5 caractères à partager) ou rejoindre avec un code |
| Lobby | Joueurs, état « prêt », DÉMARRER (hôte) ou PRÊT (invité), partage du code |
| Recherche | Partie rapide : le serveur forme des groupes de niveau proche, jamais de bot |
| Partie | Compte à rebours, plateau, progression des adversaires, jauge d'attaque |
| Fin de partie | Médaillon, classement, XP, pièces et points de classement |
| Profil | Pseudo, niveau, ligue, statistiques, **langue**, règles, **suppression du compte** ; fonctionne aussi hors connexion |
| Classement | Top 50 de la saison |
| Règles et calcul des points | Règles complètes, formule Glicko-2, exemples chiffrés, ligues, XP, anti-triche, données (réglages ou profil) |
| Entraînement | Choix du niveau des adversaires IA : Débutant, Normal, Difficile, Expert (le choix est retenu ; Débutant par défaut) |

**Pourquoi un tutoriel interactif plutôt qu'une démo ?** Les règles tiennent en quatre gestes (monter, empiler, piocher, attaquer) : on les retient en les faisant, pas en regardant un bot jouer. Chaque étape attend un coup précis ; les autres sont refusés.

## Langues

14 langues, comme Speed Math : anglais (États-Unis, Australie, Royaume-Uni), français (France, Canada), espagnol (Espagne, Amérique latine, États-Unis), italien, portugais (Brésil, Portugal), russe, chinois simplifié, pendjabi.

- **Choix** : au premier lancement (la langue la plus proche de celle du téléphone est pré-sélectionnée), puis dans **Profil > Langue** ou **Réglages > Langue**. Android 13+ la montre aussi dans *Réglages système > Applications > KADENZ > Langue*.
- **Langue par défaut** : l'anglais (`res/values/`). Une langue non traduite, ou non prise en charge, s'affiche en anglais.
- **État des traductions** : voir « Reste à faire » ; les fichiers sont dans `res/values-xx/strings.xml`. Les variantes régionales (`en-GB`, `en-AU`, `fr-CA`, `es-419`, `pt-PT`) ne contiennent que ce qui diffère de leur langue de base.
- **Erreurs du serveur** : le serveur renvoie une *clé* (ex. `ROOM_NOT_FOUND`) que l'app traduit (`err_room_not_found`).
- **Contrôle** : `python3 tools/check_strings.py` vérifie que chaque traduction a les mêmes clés et les mêmes variables que l'anglais, des pluriels valides, des tableaux complets.
- **Ajouter une langue** : copier `values/strings.xml` dans `values-xx/`, traduire (apostrophe typographique ’ plutôt que ' pour éviter d'échapper), ajouter la langue dans `res/xml/locales_config.xml` et dans `online/Languages.java`, relancer le contrôle.
- **Polices** : Poppins couvre l'écriture latine ; le cyrillique, le chinois et le gurmukhi (pendjabi) s'affichent avec la police du système, automatiquement.

## Architecture

```text
app/src/main/java/fr/accentweb/kadenz/
  engine/     JAVA PUR : règles du jeu (plateau, combos, jauge, paquets déterministes, joueur glouton)
  session/    JAVA PUR : une manche (GameSession), l'interface réseau (GameNetwork), les bots d'entraînement
  tutorial/   JAVA PUR : le script du tutoriel
  online/     Firebase : Firebases, OnlineApi, OnlineSession, FirebaseGameNetwork
              + JAVA PUR : ServerClock, ProgressThrottle, RoomState, ResultParser, Profile
  ui/         Android : écrans et vues dessinées (BoardView, RaceView, VictoryBadgeView…)
```

Le moteur et la session ne connaissent ni Android ni le temps réel (horloge et planificateur injectés) : c'est ce qui les rend testables en quelques millisecondes, et ce qui a permis de brancher le vrai réseau **sans toucher aux règles**. Entraînement et en ligne utilisent la même `GameSession` ; seule l'implémentation de `GameNetwork` change :

| | Entraînement | En ligne |
|---|---|---|
| Réseau | `LocalTrainingNetwork` (3 bots « IA ») | `FirebaseGameNetwork` (vrais joueurs) |
| Horloge | celle du téléphone | alignée sur le serveur (`ServerClock`) |
| Classement | calculé en local | **officiel, publié par le serveur** |
| Compte pour le classement | jamais | partie rapide uniquement |

Détails du mode en ligne :
- **Départ synchronisé** : le serveur fixe l'instant du GO ; tous les téléphones l'atteignent ensemble, malgré des horloges différentes.
- **Seule la progression circule** (≤ 4 écritures/s) ; le plateau reste local.
- **Victoire** : le téléphone envoie son journal de coups (`MoveLog`) ; le serveur le rejoue avant de la valider.
- Si le serveur ne répond pas dans les 10 s, un classement local **provisoire** s'affiche, jamais compté comme classé.

## Règles implémentées (section 51 des specs)

| Sujet | Valeur |
|---|---|
| Paquet par joueur | 40 cartes (4 couleurs × 1 à 10) |
| Pile Principale | 10 cartes |
| Tableau au départ | 1 carte par colonne, Stock de 26 |
| Combo | 3 poses d'affilée sans piocher, colonne vidée en Fondation, Fondation complète |
| Attaque | jauge de 3 combos, recharge 8 s, Carte Malus tout en bas de la pile adverse (carte dérivée de la graine, l'attaquant ne la choisit pas) |
| Fin de manche | premier à vider sa pile, ou 4 minutes ; les autres classés sur leurs cartes restantes |
| Couleurs | Onde (teal, cercle) · Feu (rouge, triangle) · Foudre (jaune, carré) · Astre (violet, losange) |

Chaque couleur a aussi une forme distincte : le jeu reste lisible pour les joueurs daltoniens.

## Tests

`./gradlew test` : **57 tests** JUnit (moteur, bots, session hors ligne et en ligne, journal de coups, tutoriel, horloge serveur, lecture des données Firebase, langues, ligues, clés d'erreur, niveaux d'entraînement).

`tools/gen_assets.py` régénère les éléments vectoriels de la DA (logo, icône, fond topographique, badges de ligues, icônes) et un aperçu PNG. `tools/ParityFixture.java` génère la fixture de parité avec le serveur (voir `kadenz-back/README.md`).

## Ce qui est vérifié, et ce qui ne l'est pas

- **Vérifié** : toute la logique de jeu et de session (57 tests exécutés, tous verts) ; la **parité exacte** du moteur avec celui du serveur (197 vérifications côté serveur sur des données générées par ce code Java) ; la cohérence de toutes les ressources (références, identifiants, textes du tutoriel) ; la compilation de **tout** le code Android contre des stubs fidèles des API Android et Firebase ; la cohérence des textes (contrôle des 10 fichiers de langue) ; le rendu du logo, de l'icône, du fond et des badges (aperçu généré).
- **Non vérifié** : le build Gradle complet avec Firebase, le rendu réel des écrans sur appareil (en particulier `BoardView`, `VictoryBadgeView` et les layouts) et le fonctionnement contre un vrai projet Firebase. Je n'avais accès ni au SDK Android ni à Firebase : attendez-vous à de petits ajustements de mise en page, et testez le parcours complet à deux appareils avant toute diffusion.

## Effets d'attaque

- **Attaque reçue** : flash corail qui borde l'écran, bandeau « ATTAQUE ! +1 carte », plateau qui tremble, vibration brève.
- **Attaque envoyée** : un trait de lumière part du bouton vers la ligne de l'adversaire visé et éclate en anneau.
- Les effets sont dessinés par `AttackFxView` (aucune image) ; la vibration utilise le retour haptique du système, sans permission.

## Suppression du compte

*Profil > Supprimer mon compte* : le serveur efface le profil, l'XP, les pièces, le classement, la file d'attente et le compte d'authentification (`deleteAccount`) ; le téléphone est remis à zéro (préférences, langue, caches) et l'app se ferme. Hors connexion, seules les données du téléphone sont effacées. Restent quelques instants dans les parties en cours ou récentes l'identifiant et le pseudo, jusqu'à leur suppression automatique (au plus 1 h).

## Limites connues et suite

1. **Pas de reconnexion en cours de manche** : un joueur qui perd sa connexion est classé sur son dernier état.
2. **Poppins** à ajouter (voir plus haut) ; animations de pose et sons à créer.
3. **Traductions** : russe, chinois simplifié et pendjabi restent à faire (affichés en anglais en attendant).
4. **App Check** à activer côté Firebase avant un lancement public.
5. Pas encore : amis, parties publiques à parcourir, notifications, créneaux programmés, boutique de cosmétiques (sections 53 à 57 des specs).
6. Ces règles et chiffres (pile de 10, recharge 8 s, chrono de 4 min) sont des propositions à calibrer avec de vraies parties : tout est dans `engine/GameConfig.java` et, côté serveur, `functions/src/config.js` + `engine.js`.
