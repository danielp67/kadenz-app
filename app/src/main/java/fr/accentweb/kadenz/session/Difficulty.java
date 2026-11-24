package fr.accentweb.kadenz.session;

/** Niveaux des bots (section 35) : rapidité d'action et taux d'hésitation. */
public enum Difficulty {
    EASY(1500, 2400, 0.20),
    NORMAL(1000, 1700, 0.12),
    HARD(650, 1100, 0.06),
    EXPERT(400, 700, 0.03);

    public final int minDelayMs, maxDelayMs;
    public final double mistakeRate;

    Difficulty(int min, int max, double mistake) {
        this.minDelayMs = min; this.maxDelayMs = max; this.mistakeRate = mistake;
    }
}
