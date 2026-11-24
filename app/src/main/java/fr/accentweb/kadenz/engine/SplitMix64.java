package fr.accentweb.kadenz.engine;

/**
 * Générateur pseudo-aléatoire déterministe (SplitMix64).
 * Même graine => même suite sur tous les téléphones, quelle que soit la version d'Android.
 * (On évite java.util.Random et Collections.shuffle pour garder le contrôle total du déterminisme.)
 */
public final class SplitMix64 {
    private long state;

    public SplitMix64(long seed) { this.state = seed; }

    public long nextLong() {
        long z = (state += 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Entier dans [0, bound). */
    public int nextInt(int bound) {
        return (int) ((nextLong() >>> 1) % bound);
    }

    /** Double dans [0, 1). */
    public double nextDouble() {
        return (nextLong() >>> 11) * (1.0 / (1L << 53));
    }
}
