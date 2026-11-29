package fr.accentweb.kadenz.online;

import java.util.Map;

/** Profil public d'un joueur, tel que renvoyé par ensureProfile. */
public final class Profile {
    // Doit rester synchronisé avec functions/src/config.js.
    private static final long SEASON_EPOCH_MS = 1767571200000L; // 05/01/2026 00:00:00 UTC
    private static final long SEASON_DURATION_MS = 56L * 24L * 60L * 60L * 1000L;

    public final String uid, name, league, season;
    public final int level, xp, coins, rating, games, wins;
    public final long seasonEndsAt;

    private Profile(String uid, String name, String league, String season,
                    int level, int xp, int coins, int rating, int games, int wins,
                    long seasonEndsAt) {
        this.uid = uid;
        this.name = name;
        this.league = league;
        this.season = season;
        this.level = level;
        this.xp = xp;
        this.coins = coins;
        this.rating = rating;
        this.games = games;
        this.wins = wins;
        this.seasonEndsAt = seasonEndsAt;
    }

    public static Profile fromMap(Map<String, Object> m) {
        if (m == null) return null;

        String season = RoomState.str(m.get("season"), "");
        long endAt = RoomState.num(m.get("seasonEndsAt"), 0);

        // Compatibilité avec le backend actuel : si seasonEndsAt n'est pas encore
        // renvoyé, on le déduit de l'identifiant S1, S2, S3...
        if (endAt <= 0) {
            try {
                int index = Integer.parseInt(season.replace("S", ""));
                if (index >= 1) endAt = SEASON_EPOCH_MS + index * SEASON_DURATION_MS;
            } catch (NumberFormatException ignored) {
                endAt = 0;
            }
        }

        return new Profile(
                RoomState.str(m.get("uid"), ""),
                RoomState.str(m.get("name"), "?"),
                RoomState.str(m.get("league"), "BRONZE"),
                season,
                (int) RoomState.num(m.get("level"), 1),
                (int) RoomState.num(m.get("xp"), 0),
                (int) RoomState.num(m.get("coins"), 0),
                (int) RoomState.num(m.get("rating"), 1000),
                (int) RoomState.num(m.get("games"), 0),
                (int) RoomState.num(m.get("wins"), 0),
                endAt
        );
    }

    public int seasonDaysRemaining(long nowMs) {
        if (seasonEndsAt <= 0) return -1;
        return (int) Math.max(0, (seasonEndsAt - nowMs + 86_400_000L - 1) / 86_400_000L);
    }

    /** XP gagnée dans le niveau actuel / XP nécessaire pour passer au suivant. */
    public float levelProgress() {
        int from = 100 * (level - 1) * (level - 1);
        int to = 100 * level * level;
        return Math.max(0f, Math.min(1f, (xp - from) / (float) (to - from)));
    }
}
