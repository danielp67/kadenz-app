package fr.accentweb.kadenz.online;

import java.util.Map;

/** Profil public d'un joueur, tel que renvoyé par la fonction ensureProfile. */
public final class Profile {
    public final String uid, name, league, season;
    public final int level, xp, coins, rating, games, wins;

    private Profile(String uid, String name, String league, String season,
                    int level, int xp, int coins, int rating, int games, int wins) {
        this.uid = uid; this.name = name; this.league = league; this.season = season;
        this.level = level; this.xp = xp; this.coins = coins; this.rating = rating; this.games = games; this.wins = wins;
    }

    public static Profile fromMap(Map<String, Object> m) {
        if (m == null) return null;
        return new Profile(RoomState.str(m.get("uid"), ""), RoomState.str(m.get("name"), "?"),
                RoomState.str(m.get("league"), "BRONZE"), RoomState.str(m.get("season"), ""),
                (int) RoomState.num(m.get("level"), 1), (int) RoomState.num(m.get("xp"), 0),
                (int) RoomState.num(m.get("coins"), 0), (int) RoomState.num(m.get("rating"), 1000),
                (int) RoomState.num(m.get("games"), 0), (int) RoomState.num(m.get("wins"), 0));
    }

    /** XP gagnée dans le niveau actuel / XP nécessaire pour passer au suivant (même formule que le serveur : 100 x (niveau-1)^2). */
    public float levelProgress() {
        int from = 100 * (level - 1) * (level - 1);
        int to = 100 * level * level;
        return Math.max(0f, Math.min(1f, (xp - from) / (float) (to - from)));
    }
}
