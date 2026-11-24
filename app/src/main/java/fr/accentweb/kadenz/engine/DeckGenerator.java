package fr.accentweb.kadenz.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * Génération déterministe des paquets (51.1).
 * Même (graine, index joueur) => exactement le même paquet sur tous les appareils.
 */
public final class DeckGenerator {
    private DeckGenerator() {}

    private static final long K_PLAYER = 0x9E3779B97F4A7C15L;
    private static final long K_SALT   = 0xC2B2AE3D27D4EB4FL;
    private static final long K_MALUS  = 0xD6E8FEB86659FD93L;

    public static List<Card> orderedDeck() {
        List<Card> d = new ArrayList<>(GameConfig.DECK_SIZE);
        for (Suit s : Suit.values()) {
            for (int v = 1; v <= GameConfig.MAX_VALUE; v++) d.add(new Card(s, v));
        }
        return d;
    }

    /** Mélange de Fisher-Yates piloté par SplitMix64. */
    public static List<Card> shuffled(long seed, int playerIndex, int salt) {
        List<Card> d = orderedDeck();
        SplitMix64 r = new SplitMix64(seed ^ (playerIndex * K_PLAYER) ^ (salt * K_SALT));
        r.nextLong(); r.nextLong();
        for (int i = d.size() - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            Card tmp = d.get(i); d.set(i, d.get(j)); d.set(j, tmp);
        }
        return d;
    }

    /**
     * Paquet "équitable" : on tire des mélanges successifs (sel 0, 1, 2...) jusqu'à en trouver un
     * que le joueur glouton sait presque terminer. Tous les joueurs passent le même filtre, donc
     * le niveau de difficulté est comparable d'un joueur à l'autre (section 37 des specs).
     */
    public static List<Card> playable(long seed, int playerIndex) {
        List<Card> best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int salt = 0; salt < GameConfig.DEAL_MAX_ATTEMPTS; salt++) {
            List<Card> d = shuffled(seed, playerIndex, salt);
            int remaining = GreedyPlayer.simulate(d);
            if (remaining <= GameConfig.DEAL_MAX_GREEDY_REMAINING) return d;
            if (remaining < bestScore) { bestScore = remaining; best = d; }
        }
        return best;
    }

    /**
     * Carte Malus reçue par un joueur : dérivée de la graine, de l'index du receveur et du nombre de
     * malus déjà reçus. L'attaquant ne choisit jamais la carte (rien à tricher côté réseau).
     */
    public static Card malusCard(long seed, int targetPlayerIndex, int malusIndex) {
        SplitMix64 r = new SplitMix64(seed ^ 0x5DEECE66DL ^ (targetPlayerIndex * K_PLAYER) ^ (malusIndex * K_MALUS));
        r.nextLong();
        Suit s = Suit.values()[r.nextInt(Suit.values().length)];
        return new Card(s, 1 + r.nextInt(GameConfig.MAX_VALUE));
    }
}
