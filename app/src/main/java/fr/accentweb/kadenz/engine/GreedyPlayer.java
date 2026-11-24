package fr.accentweb.kadenz.engine;

import java.util.List;

/**
 * Joueur "glouton" : applique toujours le meilleur coup évident.
 * Deux usages : (1) contrôle qualité des deals (DeckGenerator.playable),
 * (2) cerveau des bots de la Ligue d'entraînement (section 56), ralenti et rendu faillible par BotProfile.
 */
public final class GreedyPlayer {

    public static final class Action {
        public final Move move;      // coup à jouer, ou null
        public final boolean draw;   // sinon : piocher ?
        private Action(Move m, boolean d) { move = m; draw = d; }
        public static final Action DRAW = new Action(null, true);
        public static final Action NONE = new Action(null, false);
        static Action play(Move m) { return new Action(m, false); }
        public boolean isNone() { return move == null && !draw; }
    }

    public Action next(GameEngine e) {
        if (e.isFinished()) return Action.NONE;

        // 1. Tout ce qui peut monter en Fondation
        Move m = foundationMove(e, Move.Source.MAIN, -1);
        if (m == null) m = foundationMove(e, Move.Source.WASTE, -1);
        for (int c = 0; m == null && c < GameConfig.TABLEAU_COLUMNS; c++) {
            m = foundationMove(e, Move.Source.TABLEAU, c);
        }
        if (m != null) return Action.play(m);

        // 2. Pile Principale -> Tableau (colonne occupée d'abord, colonne vide en dernier recours)
        m = tableauMove(e, Move.Source.MAIN, -1, true);
        if (m != null) return Action.play(m);

        // 3. Défausse -> Tableau (colonnes occupées seulement, pour ne pas bloquer une colonne vide)
        m = tableauMove(e, Move.Source.WASTE, -1, false);
        if (m != null) return Action.play(m);

        // 4. Déplacer une carte du Tableau si cela dégage une carte jouable en Fondation
        for (int a = 0; a < GameConfig.TABLEAU_COLUMNS; a++) {
            List<Card> col = e.tableauColumn(a);
            if (col.size() < 2) continue;
            Card below = col.get(col.size() - 2);
            if (below.value == e.foundationTop(below.suit.ordinal()) + 1) {
                m = tableauMove(e, Move.Source.TABLEAU, a, true);
                if (m != null) return Action.play(m);
            }
        }

        // 5. Piocher
        if (e.stockSize() + e.wasteSize() > 0) return Action.DRAW;
        return Action.NONE;
    }

    private static Move foundationMove(GameEngine e, Move.Source s, int idx) {
        Card c = e.peek(s, idx);
        if (c == null) return null;
        Move m = Move.toFoundation(s, idx, c.suit.ordinal());
        return e.canApply(m) ? m : null;
    }

    private static Move tableauMove(GameEngine e, Move.Source s, int idx, boolean allowEmpty) {
        if (e.peek(s, idx) == null) return null;
        Move emptyCandidate = null;
        for (int col = 0; col < GameConfig.TABLEAU_COLUMNS; col++) {
            Move m = Move.toTableau(s, idx, col);
            if (!e.canApply(m)) continue;
            if (!e.tableauColumn(col).isEmpty()) return m;
            if (emptyCandidate == null) emptyCandidate = m;
        }
        return allowEmpty ? emptyCandidate : null;
    }

    /** Joue un paquet jusqu'au blocage et renvoie le nombre de cartes restant en Pile Principale. */
    public static int simulate(List<Card> deck) {
        GameEngine e = new GameEngine(deck);
        GreedyPlayer p = new GreedyPlayer();
        int idle = 0;
        for (int guard = 0; guard < 20_000 && !e.isFinished(); guard++) {
            Action a = p.next(e);
            if (a.move != null) { e.apply(a.move); idle = 0; }
            else if (a.draw) {
                e.draw();
                if (++idle > e.stockSize() + e.wasteSize() + 2) break;   // un tour complet sans rien jouer
            } else break;
        }
        return e.cardsRemaining();
    }
}
