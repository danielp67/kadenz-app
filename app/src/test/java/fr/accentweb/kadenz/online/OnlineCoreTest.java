package fr.accentweb.kadenz.online;

import static org.junit.Assert.*;

import fr.accentweb.kadenz.session.Clock;
import fr.accentweb.kadenz.session.FinalResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class OnlineCoreTest {

    private static final class Mono implements Clock {
        long t;
        @Override public long nowMs() { return t; }
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    // ---------------------------------------------------------------- ServerClock

    @Test public void serverClockFollowsTheServerAndStaysMonotonic() {
        Mono mono = new Mono();
        mono.t = 5_000;
        ServerClock c = new ServerClock(mono, 1_000_000);
        assertEquals(1_000_000, c.nowMs());
        c.setOffsetMs(2_500, 1_000_000);                  // le serveur avance de 2,5 s sur le téléphone
        assertEquals(1_002_500, c.nowMs());
        mono.t += 1_000;
        assertEquals(1_003_500, c.nowMs());               // elle continue d'avancer avec l'horloge monotone
    }

    @Test public void twoPhonesWithDifferentClocksAgreeOnTheServerTime() {
        Mono a = new Mono(), b = new Mono();
        a.t = 100; b.t = 987_654;
        ServerClock ca = new ServerClock(a, 5_000_000);           // téléphone A : heure murale 5 000 000
        ServerClock cb = new ServerClock(b, 5_090_000);           // téléphone B : en avance de 90 s
        ca.setOffsetMs(40, 5_000_000);                            // le serveur dit : A en retard de 40 ms
        cb.setOffsetMs(-89_960, 5_090_000);                       // B en avance de 89,96 s
        assertEquals(ca.nowMs(), cb.nowMs());
        a.t += 3_000; b.t += 3_000;
        assertEquals(ca.nowMs(), cb.nowMs());
    }

    // ---------------------------------------------------------------- ProgressThrottle

    @Test public void throttleSendsNowThenSpacesOutAndNeverLosesTheLastValue() {
        ProgressThrottle t = new ProgressThrottle(250);
        assertEquals(0, t.onChange(1_000));               // premier envoi : tout de suite
        t.onSent(1_000);
        long wait = t.onChange(1_100);                    // trop tôt : à planifier dans 150 ms
        assertEquals(150, wait);
        assertEquals(-1, t.onChange(1_120));              // un envoi est déjà planifié : on ne planifie pas deux fois
        assertEquals(-1, t.onChange(1_200));
        t.onSent(1_250);                                  // l'envoi planifié part avec la dernière valeur
        assertEquals(0, t.onChange(1_600));               // plus tard : de nouveau immédiat
    }

    // ---------------------------------------------------------------- RoomState

    @Test public void roomStateParsesAFirebaseSnapshot() {
        Map<String, Object> players = map(
                "zed", map("name", "Zed", "ready", false, "connected", true, "joinedAt", 2000L),
                "amy", map("name", "Amy", "ready", true, "connected", true, "joinedAt", 1000L, "playerIndex", 0L));
        Map<String, Object> m = map("code", "A7XK3", "hostUid", "amy", "status", "LOBBY", "ranked", false,
                "maxPlayers", 4L, "players", players);
        RoomState r = RoomState.fromMap(m);
        assertEquals("A7XK3", r.code);
        assertEquals(2, r.count());
        assertEquals("amy", r.players.get(0).uid);        // trié par ordre d'arrivée
        assertTrue(r.isHost("amy"));
        assertFalse(r.canStart());                        // Zed n'est pas prêt
        assertEquals(-1, r.player("zed").playerIndex);
        assertEquals(0, r.player("amy").playerIndex);
    }

    @Test public void hostCanStartOnlyWithTwoReadyPlayers() {
        Map<String, Object> solo = map("hostUid", "h", "players", map("h", map("name", "H", "ready", true, "joinedAt", 1L)));
        assertFalse(RoomState.fromMap(solo).canStart());
        Map<String, Object> duo = map("hostUid", "h", "players", map(
                "h", map("name", "H", "ready", true, "joinedAt", 1L), "g", map("name", "G", "ready", true, "joinedAt", 2L)));
        assertTrue(RoomState.fromMap(duo).canStart());
    }

    @Test public void roomStateAcceptsDoublesAndMissingFields() {
        RoomState r = RoomState.fromMap(map("status", "PLAYING", "seed", 123456789.0, "startAt", 1.7e12));
        assertTrue(r.isPlaying());
        assertEquals(123456789L, r.seed);
        assertEquals(0, r.count());
        assertNull(RoomState.fromMap(null));
    }

    // ---------------------------------------------------------------- ResultParser

    private static Map<String, Object> row(String uid, int remaining, boolean finished, Object extra) {
        Map<String, Object> r = map("uid", uid, "remaining", (long) remaining, "finished", finished,
                "ratingDelta", 12L, "xp", 50L, "coins", 30L);
        if (finished) r.put("finishedAt", 29_400L);
        return r;
    }

    @Test public void resultParserReadsAListRanking() {
        List<Object> ranking = new ArrayList<>();
        ranking.add(row("b", 0, true, null));
        ranking.add(row("a", 4, false, null));
        FinalResult f = ResultParser.parse(map("ranked", true, "timedOut", false, "durationMs", 29_400L, "ranking", ranking));
        assertTrue(f.ranked); assertFalse(f.timedOut);
        assertEquals(2, f.ranking.size());
        assertEquals("b", f.ranking.get(0).id);
        assertTrue(f.ranking.get(0).finished);
        assertEquals(29_400, f.ranking.get(0).finishedAtMs);
        assertEquals(Long.MAX_VALUE, f.ranking.get(1).finishedAtMs);
        assertEquals(4, f.ranking.get(1).cardsRemaining);
        assertEquals(12, f.ranking.get(0).ratingDelta);
    }

    @Test public void resultParserOrdersAMapRankingNumerically() {
        Map<String, Object> ranking = new HashMap<>();
        for (int i = 0; i < 12; i++) ranking.put(String.valueOf(i), row("p" + i, i, false, null));
        FinalResult f = ResultParser.parse(map("ranking", ranking));
        assertEquals(12, f.ranking.size());
        for (int i = 0; i < 12; i++) assertEquals("p" + i, f.ranking.get(i).id);   // "10" après "9", pas après "1"
    }

    // ---------------------------------------------------------------- Profile

    @Test public void profileProgressWithinTheCurrentLevel() {
        Profile p = Profile.fromMap(map("uid", "u", "name", "Dan", "level", 3L, "xp", 600L, "league", "OR", "season", "S6", "rating", 1300L));
        assertEquals(3, p.level);
        assertEquals((600 - 400) / (float) (900 - 400), p.levelProgress(), 1e-6);
        assertEquals("S6", p.season);
        assertEquals(0f, Profile.fromMap(map("level", 1L, "xp", 0L)).levelProgress(), 1e-6);
    }
}
