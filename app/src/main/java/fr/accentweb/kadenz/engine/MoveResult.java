package fr.accentweb.kadenz.engine;

/** Résultat d'un coup, avec les événements utiles à l'UI et au réseau. */
public final class MoveResult {
    public final boolean success;
    public final String reason;            // si échec
    public final Card card;                // carte jouée (si succès)
    public final boolean comboTriggered;
    public final boolean columnEmptied;
    public final boolean foundationCompleted;
    public final boolean finished;         // Pile Principale vide

    MoveResult(boolean success, String reason, Card card, boolean combo,
               boolean colEmptied, boolean foundationCompleted, boolean finished) {
        this.success = success; this.reason = reason; this.card = card;
        this.comboTriggered = combo; this.columnEmptied = colEmptied;
        this.foundationCompleted = foundationCompleted; this.finished = finished;
    }

    static MoveResult invalid(String reason) {
        return new MoveResult(false, reason, null, false, false, false, false);
    }
}
