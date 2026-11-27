package fr.accentweb.kadenz.online;

/** Ligues (mêmes seuils que le serveur : kadenz-back/functions/src/config.js, LEAGUES). */
public final class Leagues {
    public static final int[] LIMITS = {1100, 1250, 1400, 1550};   // Bronze < 1100 · Argent < 1250 · Or < 1400 · Platine < 1550 · Diamant
    public static final String[] IDS = {"BRONZE", "ARGENT", "OR", "PLATINE", "DIAMANT"};

    private Leagues() {}

    /** Indice de la ligue (0 = Bronze ... 4 = Diamant). */
    public static int indexOf(long rating) {
        for (int i = 0; i < LIMITS.length; i++) if (rating < LIMITS[i]) return i;
        return LIMITS.length;
    }

    public static String idOf(long rating) { return IDS[indexOf(rating)]; }

    public static int indexOfId(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }
}
