package fr.accentweb.kadenz.session;

import java.util.List;

/** Résultat d'une manche : classement final (51.7). */
public final class RoundResult {

    public static final class Row {
        public final String id;
        public final String name;
        public final boolean isBot;
        public final boolean isMe;
        public final int cardsRemaining;
        public final boolean finished;
        public final long finishedAtMs;

        public Row(String id, String name, boolean isBot, boolean isMe,
                   int cardsRemaining, boolean finished, long finishedAtMs) {
            this.id = id; this.name = name; this.isBot = isBot; this.isMe = isMe;
            this.cardsRemaining = cardsRemaining; this.finished = finished; this.finishedAtMs = finishedAtMs;
        }
    }

    public final List<Row> ranking;     // du 1er au dernier
    public final boolean timedOut;
    public final long durationMs;
    public final int myRank;            // 0 = vainqueur

    public RoundResult(List<Row> ranking, boolean timedOut, long durationMs, int myRank) {
        this.ranking = ranking; this.timedOut = timedOut; this.durationMs = durationMs; this.myRank = myRank;
    }

    public boolean iWon() { return myRank == 0 && ranking.get(0).finished; }
}
