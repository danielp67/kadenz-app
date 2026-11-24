# KADENZ — application Android (v0.2)

Jeu de cartes de vitesse pour 2 à 4 joueurs : vider sa pile avant les autres, chacun sur son propre plateau.

**Nouveautés de cette version** : mode **en ligne** (parties privées avec code, partie rapide classée, profil, classement), **tutoriel interactif**, et une interface refaite pour suivre la **DA** (logo, accueil, lobby, compte à rebours, fin de partie).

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
| Profil / Classement | Pseudo, niveau, ligue, statistiques ; top 50 de la saison |

**Pourquoi un tutoriel interactif plutôt qu'une démo ?** Les règles tiennent en quatre gestes (monter, empiler, piocher, attaquer) : on les retient en les faisant, pas en regardant un bot jouer. Chaque étape attend un coup précis ; les autres sont refusés.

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

`./gradlew test` : **52 tests** JUnit (moteur, bots, session hors ligne et en ligne, journal de coups, tutoriel, horloge serveur, lecture des données Firebase).

`tools/gen_assets.py` régénère les éléments vectoriels de la DA (logo, icône, fond topographique, badges de ligues, icônes) et un aperçu PNG. `tools/ParityFixture.java` génère la fixture de parité avec le serveur (voir `kadenz-back/README.md`).

## Ce qui est vérifié, et ce qui ne l'est pas

- **Vérifié** : toute la logique de jeu et de session (52 tests exécutés, tous verts) ; la **parité exacte** du moteur avec celui du serveur (197 vérifications côté serveur sur des données générées par ce code Java) ; la cohérence de toutes les ressources (références, identifiants, textes du tutoriel) ; la compilation de **tout** le code Android contre des stubs fidèles des API Android et Firebase ; le rendu du logo, de l'icône, du fond et des badges (aperçu généré).
- **Non vérifié** : le build Gradle complet avec Firebase, le rendu réel des écrans sur appareil (en particulier `BoardView`, `VictoryBadgeView` et les layouts) et le fonctionnement contre un vrai projet Firebase. Je n'avais accès ni au SDK Android ni à Firebase : attendez-vous à de petits ajustements de mise en page, et testez le parcours complet à deux appareils avant toute diffusion.

## Limites connues et suite

1. **Pas de reconnexion en cours de manche** : un joueur qui perd sa connexion est classé sur son dernier état.
2. **Poppins** à ajouter (voir plus haut) ; animations de pose, sons et vibrations à créer.
3. **App Check** à activer côté Firebase avant un lancement public.
4. Pas encore : amis, parties publiques à parcourir, notifications, créneaux programmés, boutique de cosmétiques (sections 53 à 57 des specs).
5. Ces règles et chiffres (pile de 10, recharge 8 s, chrono de 4 min) sont des propositions à calibrer avec de vraies parties : tout est dans `engine/GameConfig.java` et, côté serveur, `functions/src/config.js` + `engine.js`.
