package fr.accentweb.kadenz.session;

/**
 * Abstraction réseau (section 26 des specs). Le moteur de jeu ne sait pas ce qu'il y a derrière :
 *  - LocalTrainingNetwork : adversaires IA simulés en local (Ligue d'entraînement) ;
 *  - FirebaseGameNetwork  : vrais joueurs, le serveur arbitre (réseau "autoritaire").
 *
 * Seules des informations de PROGRESSION circulent (jamais un plateau complet) : le réseau synchronise
 * la partie, il ne pilote pas chaque interaction (principe 47).
 */
public interface GameNetwork {

    interface Listener {
        void onProgress(String playerId, int cardsRemaining, long gameTimeMs);
        void onFinished(String playerId, long gameTimeMs);
        void onAttack(String fromId, String toId);
        /** Classement officiel. Jamais appelé par un réseau non autoritaire. */
        void onResult(FinalResult result);
    }

    void start(Listener listener);
    void sendProgress(String playerId, int cardsRemaining, long gameTimeMs);
    void sendFinished(String playerId, long gameTimeMs, FinishProof proof);
    void sendAttack(String fromId, String toId);

    /** Le chrono de manche est écoulé : demander au serveur de clôturer. Sans effet en local. */
    void requestFinalize();

    /** Vrai si un serveur décide du classement (le client attend alors onResult). */
    boolean isAuthoritative();

    void stop();
}
