package fr.accentweb.kadenz.session;

import java.util.List;

/** Classement OFFICIEL d'une manche, calculé par le serveur (réseau autoritaire). */
public final class FinalResult {

    public static final class Entry {
        public final String id;
        public final int cardsRemaining;
        public final boolean finished;
        public final long finishedAtMs;
        public final int ratingDelta;   // variation de classement (0 si partie non classée)
        public final int xp;
        public final int coins;

        public Entry(String id, int cardsRemaining, boolean finished, long finishedAtMs,
                     int ratingDelta, int xp, int coins) {
            this.id = id; this.cardsRemaining = cardsRemaining; this.finished = finished;
            this.finishedAtMs = finishedAtMs; this.ratingDelta = ratingDelta; this.xp = xp; this.coins = coins;
        }
    }

    public final List<Entry> ranking;   // du 1er au dernier
    public final boolean timedOut;
    public final long durationMs;
    public final boolean ranked;

    public FinalResult(List<Entry> ranking, boolean timedOut, long durationMs, boolean ranked) {
        this.ranking = ranking; this.timedOut = timedOut; this.durationMs = durationMs; this.ranked = ranked;
    }
}
