package fr.accentweb.kadenz.session;

/** Un joueur de la table. isBot = adversaire IA (Ligue d'entraînement, section 56) : toujours signalé à l'écran. */
public final class PlayerInfo {
    public final String id;
    public final String name;
    public final boolean isBot;
    public final int playerIndex;

    public PlayerInfo(String id, String name, boolean isBot, int playerIndex) {
        this.id = id; this.name = name; this.isBot = isBot; this.playerIndex = playerIndex;
    }
}
