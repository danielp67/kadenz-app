package fr.accentweb.kadenz.session;

/** Horloge injectable (SystemClock.elapsedRealtime sur Android, horloge virtuelle dans les tests). */
public interface Clock {
    long nowMs();
}
