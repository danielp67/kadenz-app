package fr.accentweb.kadenz.session;

/** Exécution différée injectable (Handler sur Android, file virtuelle dans les tests). */
public interface Scheduler {
    void post(Runnable task, long delayMs);
}
