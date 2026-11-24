package fr.accentweb.kadenz.online;

import fr.accentweb.kadenz.session.Clock;

/**
 * Horloge alignée sur celle du serveur Firebase. Tous les joueurs d'une manche partagent ainsi le MÊME zéro
 * (l'instant du GO fixé par le serveur) : le temps de jeu logique est comparable d'un téléphone à l'autre (51.7).
 *
 * Firebase fournit l'écart ".info/serverTimeOffset" = (heure serveur - heure du téléphone). On l'ajoute à une horloge
 * MONOTONE (elle ne saute pas si l'utilisateur change l'heure de son téléphone en pleine partie).
 */
public final class ServerClock implements Clock {
    private final Clock monotonic;
    private long baseMs;   // heure serveur = baseMs + monotone

    public ServerClock(Clock monotonic, long wallNowMs) {
        this.monotonic = monotonic;
        this.baseMs = wallNowMs - monotonic.nowMs();
    }

    /** À appeler à chaque mise à jour de ".info/serverTimeOffset". */
    public void setOffsetMs(long offsetMs, long wallNowMs) {
        this.baseMs = wallNowMs + offsetMs - monotonic.nowMs();
    }

    @Override public long nowMs() { return baseMs + monotonic.nowMs(); }
}
