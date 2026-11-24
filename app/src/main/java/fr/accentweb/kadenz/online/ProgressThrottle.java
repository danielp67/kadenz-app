package fr.accentweb.kadenz.online;

/**
 * Limite la fréquence des écritures de progression (coût et bande passante Firebase, section 41) tout en
 * garantissant que la DERNIÈRE valeur finit toujours par partir. Pur : l'appelant fournit l'heure.
 *
 * Usage :  long d = t.onChange(now);  d == 0 -> envoyer maintenant ; d > 0 -> planifier un envoi dans d ms ; d < 0 -> déjà planifié.
 *          Après chaque envoi effectif : t.onSent(now).
 */
public final class ProgressThrottle {
    private final long minIntervalMs;
    private long lastSent = Long.MIN_VALUE / 2;
    private boolean pending;

    public ProgressThrottle(long minIntervalMs) { this.minIntervalMs = minIntervalMs; }

    public long onChange(long nowMs) {
        if (pending) return -1;
        long wait = lastSent + minIntervalMs - nowMs;
        if (wait <= 0) return 0;
        pending = true;
        return wait;
    }

    public void onSent(long nowMs) {
        lastSent = nowMs;
        pending = false;
    }
}
