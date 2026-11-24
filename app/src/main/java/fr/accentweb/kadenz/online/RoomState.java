package fr.accentweb.kadenz.online;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** État d'une room lu dans la base (rooms/{code}). Pur Java : se construit depuis ce que renvoie DataSnapshot.getValue(). */
public final class RoomState {

    public static final class Player {
        public final String uid, name;
        public final boolean ready, connected, left;
        public final int playerIndex;     // -1 tant que la partie n'a pas démarré
        public final long joinedAt;

        Player(String uid, String name, boolean ready, boolean connected, boolean left, int playerIndex, long joinedAt) {
            this.uid = uid; this.name = name; this.ready = ready; this.connected = connected;
            this.left = left; this.playerIndex = playerIndex; this.joinedAt = joinedAt;
        }
    }

    public final String code, hostUid, status;
    public final boolean ranked;
    public final long seed, startAt;
    public final int maxPlayers;
    public final List<Player> players;     // triés par ordre d'arrivée

    private RoomState(String code, String hostUid, String status, boolean ranked, long seed, long startAt,
                      int maxPlayers, List<Player> players) {
        this.code = code; this.hostUid = hostUid; this.status = status; this.ranked = ranked;
        this.seed = seed; this.startAt = startAt; this.maxPlayers = maxPlayers; this.players = players;
    }

    @SuppressWarnings("unchecked")
    public static RoomState fromMap(Map<String, Object> m) {
        if (m == null) return null;
        List<Player> list = new ArrayList<>();
        Object raw = m.get("players");
        if (raw instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) raw).entrySet()) {
                if (!(e.getValue() instanceof Map)) continue;
                Map<String, Object> p = (Map<String, Object>) e.getValue();
                list.add(new Player(e.getKey(), str(p.get("name"), "?"), bool(p.get("ready")),
                        bool(p.get("connected")), bool(p.get("left")),
                        (int) num(p.get("playerIndex"), -1), num(p.get("joinedAt"), 0)));
            }
        }
        Collections.sort(list, new Comparator<Player>() {
            @Override public int compare(Player a, Player b) {
                int c = Long.compare(a.joinedAt, b.joinedAt);
                return c != 0 ? c : a.uid.compareTo(b.uid);
            }
        });
        return new RoomState(str(m.get("code"), ""), str(m.get("hostUid"), ""), str(m.get("status"), ""),
                bool(m.get("ranked")), num(m.get("seed"), 0), num(m.get("startAt"), 0),
                (int) num(m.get("maxPlayers"), 4), Collections.unmodifiableList(list));
    }

    public boolean isHost(String uid) { return hostUid.equals(uid); }
    public boolean isPlaying()        { return "PLAYING".equals(status); }
    public int count()                { return players.size(); }

    public Player player(String uid) {
        for (Player p : players) if (p.uid.equals(uid)) return p;
        return null;
    }

    /** L'hôte peut lancer : 2 joueurs minimum et tous les autres prêts. */
    public boolean canStart() {
        if (players.size() < 2) return false;
        for (Player p : players) if (!p.uid.equals(hostUid) && !p.ready) return false;
        return true;
    }

    static long num(Object o, long def) { return o instanceof Number ? ((Number) o).longValue() : def; }
    static boolean bool(Object o) { return o instanceof Boolean && (Boolean) o; }
    static String str(Object o, String def) { return o instanceof String ? (String) o : def; }
}
