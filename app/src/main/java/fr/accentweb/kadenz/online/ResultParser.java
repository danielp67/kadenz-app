package fr.accentweb.kadenz.online;

import fr.accentweb.kadenz.session.FinalResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Transforme le classement officiel publié par le serveur (rooms/{code}/result) en FinalResult. */
public final class ResultParser {
    private ResultParser() {}

    @SuppressWarnings("unchecked")
    public static FinalResult parse(Map<String, Object> m) {
        if (m == null) return null;
        List<Object> rows = new ArrayList<>();
        Object raw = m.get("ranking");
        if (raw instanceof List) {
            rows.addAll((List<Object>) raw);
        } else if (raw instanceof Map) {                       // Firebase renvoie parfois un tableau sous forme de Map "0","1",...
            TreeMap<Integer, Object> sorted = new TreeMap<>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) raw).entrySet()) {
                try { sorted.put(Integer.parseInt(e.getKey()), e.getValue()); } catch (NumberFormatException ignored) { }
            }
            rows.addAll(sorted.values());
        }
        List<FinalResult.Entry> ranking = new ArrayList<>();
        for (Object o : rows) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> r = (Map<String, Object>) o;
            boolean finished = RoomState.bool(r.get("finished"));
            ranking.add(new FinalResult.Entry(
                    RoomState.str(r.get("uid"), ""),
                    (int) RoomState.num(r.get("remaining"), 0),
                    finished,
                    finished ? RoomState.num(r.get("finishedAt"), 0) : Long.MAX_VALUE,
                    (int) RoomState.num(r.get("ratingDelta"), 0),
                    (int) RoomState.num(r.get("xp"), 0),
                    (int) RoomState.num(r.get("coins"), 0)));
        }
        return new FinalResult(ranking, RoomState.bool(m.get("timedOut")),
                RoomState.num(m.get("durationMs"), 0), RoomState.bool(m.get("ranked")));
    }
}
