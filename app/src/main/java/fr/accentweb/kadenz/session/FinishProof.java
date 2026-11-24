package fr.accentweb.kadenz.session;

/** Preuve jointe à une victoire : de quoi permettre au serveur de rejouer la manche. */
public final class FinishProof {
    public final int actions;        // nombre total d'actions (poses + pioches)
    public final String log;         // MoveLog.encode()
    public final int malusReceived;  // cartes Malus reçues avant la fin

    public FinishProof(int actions, String log, int malusReceived) {
        this.actions = actions; this.log = log; this.malusReceived = malusReceived;
    }
}
