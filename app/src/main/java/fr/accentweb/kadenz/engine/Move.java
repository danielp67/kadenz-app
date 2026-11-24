package fr.accentweb.kadenz.engine;

/** Un coup : prendre la carte du dessus d'une source et la poser sur une cible. */
public final class Move {
    public enum Source { MAIN, WASTE, TABLEAU }
    public enum Target { FOUNDATION, TABLEAU }

    public final Source source;
    public final int sourceIndex;   // colonne si source == TABLEAU, sinon -1
    public final Target target;
    public final int targetIndex;   // ordinal de la couleur (FOUNDATION) ou colonne (TABLEAU)

    private Move(Source s, int si, Target t, int ti) {
        this.source = s; this.sourceIndex = si; this.target = t; this.targetIndex = ti;
    }

    public static Move toFoundation(Source s, int sourceIndex, int suitOrdinal) {
        return new Move(s, s == Source.TABLEAU ? sourceIndex : -1, Target.FOUNDATION, suitOrdinal);
    }

    public static Move toTableau(Source s, int sourceIndex, int column) {
        return new Move(s, s == Source.TABLEAU ? sourceIndex : -1, Target.TABLEAU, column);
    }

    @Override public String toString() {
        return source + (sourceIndex >= 0 ? "#" + sourceIndex : "") + " -> " + target + "#" + targetIndex;
    }
}
