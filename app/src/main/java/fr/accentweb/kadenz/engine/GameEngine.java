package fr.accentweb.kadenz.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Moteur de jeu LOCAL d'un joueur (règles de la section 51 des specs).
 * Pur Java : aucune dépendance Android, aucune notion de réseau ni de temps.
 *
 * Plateau :
 *  - Pile Principale (main)  : à vider. Seule la carte du dessus est jouable. Dessus = dernier élément.
 *  - Stock / Défausse        : on pioche 1 carte à la fois. Recyclage sans mélange.
 *  - Tableau (4 colonnes)    : on empile en ordre décroissant, couleur libre.
 *  - Fondations (4)          : une par couleur, ordre croissant 1..13. PRIVÉES à chaque joueur (51.0).
 */
public final class GameEngine {
    private final List<Card> main = new ArrayList<>();
    private final List<Card> stock = new ArrayList<>();
    private final List<Card> waste = new ArrayList<>();
    private final List<List<Card>> tableau = new ArrayList<>();
    private final int[] foundation = new int[Suit.values().length];

    private int initialMainSize;
    private int comboStreak, gauge, plays, draws, recycles, invalidMoves;
    private int attacksSent, malusReceived, foundationsCompleted, columnsEmptied;

    // ---------------------------------------------------------------- construction

    /** Deal officiel : déterministe pour (graine, index du joueur), filtré anti-plateau mort (51.11). */
    public static GameEngine forPlayer(long seed, int playerIndex) {
        return new GameEngine(DeckGenerator.playable(seed, playerIndex));
    }

    /** Deal à partir d'un paquet complet : [Pile Principale][Tableau][Stock]. */
    public GameEngine(List<Card> deck) {
        int need = GameConfig.MAIN_PILE_SIZE + GameConfig.TABLEAU_COLUMNS * GameConfig.INITIAL_CARDS_PER_COLUMN;
        if (deck.size() < need) throw new IllegalArgumentException("paquet trop petit: " + deck.size());
        int i = 0;
        for (; i < GameConfig.MAIN_PILE_SIZE; i++) main.add(deck.get(i));
        for (int c = 0; c < GameConfig.TABLEAU_COLUMNS; c++) {
            List<Card> col = new ArrayList<>();
            for (int k = 0; k < GameConfig.INITIAL_CARDS_PER_COLUMN; k++) col.add(deck.get(i++));
            tableau.add(col);
        }
        for (; i < deck.size(); i++) stock.add(deck.get(i));
        initialMainSize = main.size();
    }

    /** Scénario sur mesure (tests, outils de debug). Les listes vont du dessous vers le dessus. */
    public static GameEngine custom(List<Card> mainPile, List<List<Card>> columns, List<Card> stockCards) {
        GameEngine e = new GameEngine(DeckGenerator.orderedDeck());
        e.main.clear(); e.main.addAll(mainPile);
        e.stock.clear(); e.stock.addAll(stockCards);
        e.waste.clear();
        for (int c = 0; c < e.tableau.size(); c++) {
            e.tableau.get(c).clear();
            if (c < columns.size()) e.tableau.get(c).addAll(columns.get(c));
        }
        e.initialMainSize = mainPile.size();
        return e;
    }

    // ---------------------------------------------------------------- lecture

    public Card peek(Move.Source source, int index) {
        switch (source) {
            case MAIN:  return top(main);
            case WASTE: return top(waste);
            default:
                if (index < 0 || index >= tableau.size()) return null;
                return top(tableau.get(index));
        }
    }

    public int cardsRemaining()      { return main.size(); }
    public int initialMainSize()     { return initialMainSize; }
    public int stockSize()           { return stock.size(); }
    public int wasteSize()           { return waste.size(); }
    public boolean isFinished()      { return main.isEmpty(); }
    public int foundationTop(int suitOrdinal) { return foundation[suitOrdinal]; }
    public int foundationTotal()     { int s = 0; for (int v : foundation) s += v; return s; }
    public List<Card> tableauColumn(int i) { return Collections.unmodifiableList(tableau.get(i)); }
    public int gauge()               { return gauge; }
    public boolean gaugeFull()       { return gauge >= GameConfig.ATTACK_GAUGE_MAX; }
    public int comboStreak()         { return comboStreak; }
    public int plays()               { return plays; }
    public int draws()               { return draws; }
    public int recycles()            { return recycles; }
    public int invalidMoves()        { return invalidMoves; }
    public int malusReceived()       { return malusReceived; }
    public int attacksSent()         { return attacksSent; }
    public int foundationsCompleted(){ return foundationsCompleted; }
    public int columnsEmptied()      { return columnsEmptied; }

    // ---------------------------------------------------------------- coups

    /** Le coup est-il légal ? (ne modifie rien) */
    public boolean canApply(Move m) {
        if (isFinished()) return false;
        Card c = peek(m.source, m.sourceIndex);
        return c != null && placementError(c, m) == null;
    }

    /** Joue un coup. Un coup invalide est simplement refusé, sans autre pénalité (3.3 / 51.3). */
    public MoveResult apply(Move m) {
        if (isFinished()) return MoveResult.invalid("manche terminée");
        Card c = peek(m.source, m.sourceIndex);
        if (c == null) { invalidMoves++; return MoveResult.invalid("source vide"); }
        String err = placementError(c, m);
        if (err != null) { invalidMoves++; return MoveResult.invalid(err); }

        List<Card> src = sourceList(m);
        src.remove(src.size() - 1);

        boolean foundationCompleted = false;
        if (m.target == Move.Target.FOUNDATION) {
            foundation[m.targetIndex] = c.value;
            if (c.value == GameConfig.MAX_VALUE) { foundationCompleted = true; foundationsCompleted++; }
        } else {
            tableau.get(m.targetIndex).add(c);
        }
        plays++;

        // Colonne vidée : uniquement si ses cartes partent en Fondation (sinon on pourrait
        // faire des allers-retours entre colonnes pour farmer des combos).
        boolean columnEmptied = m.source == Move.Source.TABLEAU
                && m.target == Move.Target.FOUNDATION
                && tableau.get(m.sourceIndex).isEmpty();
        if (columnEmptied) columnsEmptied++;

        // Série de poses : seules comptent les poses "irréversibles" (depuis Pile/Défausse, ou vers une Fondation).
        boolean countsForStreak = m.source != Move.Source.TABLEAU || m.target == Move.Target.FOUNDATION;
        int charges = 0;
        if (countsForStreak) {
            comboStreak++;
            if (comboStreak >= GameConfig.COMBO_CHAIN) { comboStreak = 0; charges++; }
        }
        if (columnEmptied) charges++;
        if (foundationCompleted) charges++;
        if (charges > 0) gauge = Math.min(GameConfig.ATTACK_GAUGE_MAX, gauge + charges);

        return new MoveResult(true, null, c, charges > 0, columnEmptied, foundationCompleted, main.isEmpty());
    }

    /** Pioche 1 carte vers la Défausse. Stock vide : la Défausse est retournée SANS mélange (51.4). */
    public boolean draw() {
        if (isFinished()) return false;
        if (stock.isEmpty()) {
            if (waste.isEmpty()) return false;
            Collections.reverse(waste);
            stock.addAll(waste);
            waste.clear();
            recycles++;
        }
        waste.add(stock.remove(stock.size() - 1));
        draws++;
        comboStreak = 0;   // une pioche interrompt la série
        return true;
    }

    // ---------------------------------------------------------------- attaques (51.6)

    /** Consomme la jauge pleine. Le délai de recharge est géré par GameSession (le moteur n'a pas d'horloge). */
    public boolean tryConsumeAttack() {
        if (!gaugeFull() || isFinished()) return false;
        gauge = 0;
        attacksSent++;
        return true;
    }

    /** Carte Malus reçue : ajoutée tout en bas de la Pile Principale (+1 carte à vider). */
    public boolean receiveMalus(Card malus) {
        if (isFinished()) return false;
        main.add(0, malus);
        malusReceived++;
        return true;
    }

    // ---------------------------------------------------------------- blocage (51.11)

    /**
     * Reste-t-il au moins un coup possible, en comptant les cartes atteignables par la pioche ?
     * Sert à afficher "plus de coup possible" (la manche, elle, se termine au 1er arrivé ou au timeout).
     */
    public boolean hasLegalMove() {
        if (isFinished()) return false;
        Card mt = top(main);
        if (mt != null && fitsSomewhere(mt, Move.Source.MAIN, -1)) return true;
        for (Card c : waste) if (fitsSomewhere(c, Move.Source.WASTE, -1)) return true;
        for (Card c : stock) if (fitsSomewhere(c, Move.Source.WASTE, -1)) return true;
        for (int col = 0; col < tableau.size(); col++) {
            Card t = top(tableau.get(col));
            if (t != null && fitsSomewhere(t, Move.Source.TABLEAU, col)) return true;
        }
        return false;
    }

    public boolean isDeadlocked() { return !isFinished() && !hasLegalMove(); }

    // ---------------------------------------------------------------- interne

    private boolean fitsSomewhere(Card c, Move.Source s, int idx) {
        if (placementError(c, Move.toFoundation(s, idx, c.suit.ordinal())) == null) return true;
        for (int col = 0; col < tableau.size(); col++) {
            if (placementError(c, Move.toTableau(s, idx, col)) == null) return true;
        }
        return false;
    }

    /** null si la pose est légale, sinon la raison du refus. */
    private String placementError(Card c, Move m) {
        if (m.target == Move.Target.FOUNDATION) {
            if (m.targetIndex < 0 || m.targetIndex >= foundation.length) return "fondation inconnue";
            if (c.suit.ordinal() != m.targetIndex) return "mauvaise couleur";
            if (c.value != foundation[m.targetIndex] + 1) return "ordre de fondation";
            return null;
        }
        int col = m.targetIndex;
        if (col < 0 || col >= tableau.size()) return "colonne inconnue";
        if (m.source == Move.Source.TABLEAU) {
            if (m.sourceIndex == col) return "même colonne";
            // Une carte seule déplacée vers une colonne vide ne change rien : interdit.
            if (tableau.get(m.sourceIndex).size() == 1 && tableau.get(col).isEmpty()) return "déplacement inutile";
        }
        List<Card> t = tableau.get(col);
        if (t.isEmpty()) return null;
        return top(t).value == c.value + 1 ? null : "ordre du tableau";
    }

    private List<Card> sourceList(Move m) {
        switch (m.source) {
            case MAIN:  return main;
            case WASTE: return waste;
            default:    return tableau.get(m.sourceIndex);
        }
    }

    private static Card top(List<Card> l) { return l.isEmpty() ? null : l.get(l.size() - 1); }
}
