package fr.accentweb.kadenz.engine;

/**
 * Tous les paramètres de règles au même endroit : ce sont ceux à calibrer en playtest
 * (voir la checklist "Prochaine étape" des specs).
 */
public final class GameConfig {
    private GameConfig() {}

    public static final int MAX_VALUE = 10;                  // valeurs 1..10
    public static final int DECK_SIZE = 4 * MAX_VALUE;       // 40 cartes par joueur (4 couleurs x 10)
    public static final int MAIN_PILE_SIZE = 10;             // Pile Principale à vider
    public static final int TABLEAU_COLUMNS = 4;
    public static final int INITIAL_CARDS_PER_COLUMN = 1;    // posées au départ sur le Tableau

    public static final int COMBO_CHAIN = 3;                 // 3 poses d'affilée sans piocher
    public static final int ATTACK_GAUGE_MAX = 3;            // combos nécessaires pour une attaque
    public static final long ATTACK_COOLDOWN_MS = 8_000L;    // délai mini entre 2 attaques
    public static final long ROUND_TIMEOUT_MS = 4 * 60_000L; // durée max d'une manche (51.11)

    // Calibrage mesuré (3000 deals bruts, joueur glouton) :
    //   52 cartes / pile 15 -> 12 % de deals terminés ; 40 cartes / pile 10 -> 59 %.
    /** Qualité minimale d'un deal : cartes restantes en Pile Principale après un passage du joueur glouton. */
    public static final int DEAL_MAX_GREEDY_REMAINING = 2;
    public static final int DEAL_MAX_ATTEMPTS = 40;
}
