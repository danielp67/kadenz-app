# KADENZ — projet Android (v0.1, Phase 1 : gameplay local)

Premier jet jouable du jeu, aux couleurs de la DA validée. Le multijoueur en ligne (Firebase) n'est **pas** encore branché :
cette version contient le moteur de jeu complet et la **Ligue d'entraînement** (3 adversaires IA, toujours marqués « IA »).

## Ouvrir et lancer

1. Android Studio récent (Ladybug / 2024.2 ou plus), JDK 17.
2. `File > Open` sur ce dossier, laisser Gradle se synchroniser (il télécharge Gradle 8.9 via `gradle/wrapper/gradle-wrapper.properties`).
   Si Android Studio réclame le wrapper : `gradle wrapper --gradle-version 8.9` dans un terminal.
3. Lancer sur un appareil ou un émulateur **Android 8.0+ (API 26)**.
4. Écran d'accueil : **ENTRAÎNEMENT** lance une manche. JOUER et PARTIE PRIVÉE affichent « bientôt disponible » (Phase 4).

Tests : `./gradlew test` (28 tests JUnit sur le moteur, la session et les bots).

## Architecture

```text
app/src/main/java/com/kadenz/game/
  engine/    PUR JAVA, zéro Android : règles du jeu
    GameEngine      plateau d'un joueur (Pile Principale, Stock/Défausse, Tableau, Fondations privées, combos, jauge, malus)
    DeckGenerator   paquets déterministes (graine + index joueur) filtrés "jouables", carte Malus déterministe
    GreedyPlayer    joueur glouton : cerveau des bots ET contrôle qualité des deals
    GameConfig      TOUS les paramètres à calibrer en playtest
  session/   PUR JAVA : une manche vue par le joueur
    GameSession          lien moteur <-> réseau <-> UI, fin de manche (1er arrivé ou timeout), classement
    GameNetwork          interface réseau (section 26 des specs) -> FirebaseGameNetwork viendra ici en Phase 4
    LocalTrainingNetwork Ligue d'entraînement : bots simulés derrière cette même interface
  ui/        Android : MainActivity, GameActivity, ResultActivity, BoardView (Canvas), RaceView, GaugeView, Palette
```

Le moteur et la session ne connaissent ni Android ni le temps réel (horloge et planificateur injectés) : c'est ce qui les rend testables en
quelques millisecondes et ce qui permettra de brancher le vrai réseau sans toucher aux règles.

## Règles implémentées (section 51) et écarts avec le document

| Sujet | Specs (md) | Code | Pourquoi |
|---|---|---|---|
| Cartes par joueur | 52 (1→13) | **40 (1→10)** | mesuré, voir ci-dessous |
| Pile Principale | 15 | **10** | idem (c'était aussi votre chiffre) |
| Tableau au départ | non précisé | 1 carte par colonne, Stock = 26 | à valider en playtest |
| Couleurs | Feu/Onde/Foudre/Nature | **Onde (teal), Feu (rouge), Foudre (jaune), Astre (violet)** | couleurs des cartes de la DA finale |
| Colonne vidée = combo | oui | oui, **uniquement si ses cartes partent en Fondation** | sinon farm de combos par allers-retours |
| Série de poses | 3 poses sans piocher | idem, **les déplacements Tableau→Tableau ne comptent pas** | même raison (testé) |
| Carte Malus | +1 carte | ajoutée **tout en bas** de la Pile Principale, carte dérivée de la graine | l'attaquant ne choisit pas la carte |
| Ligue d'entraînement | section 56 | bots visibles « IA », partie non classée | transparence |

## Calibrage mesuré (3000 deals, joueur glouton, avant filtrage)

| Variante | Deals terminés | Cartes restantes (moy.) |
|---|---|---|
| 52 cartes, Pile 15 (specs initiales) | 12 % | 9,6 |
| 40 cartes, Pile 10 (**retenu**) | 59 % | 2,8 |
| 40 cartes, Pile 8 | 78 % | 1,2 |

Les deals sont ensuite filtrés (`DEAL_MAX_GREEDY_REMAINING = 2`) pour écarter les plateaux quasi morts. Un humain joue mieux qu'un algorithme
glouton : le jeu réel sera plus facile que ces chiffres, à confirmer par des tests avec de vraies personnes.

Rythme des bots (80 manches, bot seul) : EXPERT ~34 s, HARD ~57 s, NORMAL ~87 s, EASY ~135 s (médiane). Timeout de manche : 4 min.

## Ce qui est vérifié, et ce qui ne l'est pas

- **Vérifié** : moteur, session, bots et classement (28 tests exécutés, tous verts), cohérence des ressources XML, compilation du code d'interface
  contre des stubs des API Android.
- **Non vérifié** : le build Gradle complet et le rendu à l'écran. Je n'avais pas le SDK Android, donc l'interface (surtout `BoardView`) n'a jamais été
  affichée sur un appareil. Attendez-vous à de petits ajustements de mise en page au premier lancement.

## Pas encore fait (par ordre de priorité)

1. **Playtest** et calibrage de `GameConfig` (taille de pile, cooldown d'attaque, timeout).
2. Police **Poppins** : déposer les `.ttf` dans `res/font/` et remplacer les `fontFamily="sans-serif-*"` (polices système en attendant).
3. Retours sensoriels : animations de pose, sons, vibrations, effet visuel de la Carte Malus.
4. **Phase 4** : `FirebaseGameNetwork implements GameNetwork`, lobby + code de room, horloge serveur (`serverStartTimestamp`), règles RTDB, validation anti-triche.
5. Comptes, classement (Glicko-2), badges, skins (sections 53-54), notifications (section 57).
6. Accessibilité : mode daltonien déjà amorcé (une forme distincte par couleur), à tester sur appareil.
