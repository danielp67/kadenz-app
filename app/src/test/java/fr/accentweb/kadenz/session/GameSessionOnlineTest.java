package fr.accentweb.kadenz.session;

import static org.junit.Assert.*;

import fr.accentweb.kadenz.engine.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** Comportement d'une session avec un réseau AUTORITAIRE (le serveur décide du classement). */
public class GameSessionOnlineTest {

    private static final PlayerInfo ME = new PlayerInfo("me", "Moi", false, 0);
    private static final PlayerInfo B1 = new PlayerInfo("b1", "Alex", false, 1);

    private static final class FakeServer implements GameNetwork {
        GameNetwork.Listener l;
        int finalizeRequests;
        FinishProof proof;
        long finishedAt = -1;
        final List<String> attacks = new ArrayList<>();
        @Override public void start(Listener l) { this.l = l; }
        @Override public void sendProgress(String id, int r, long t) {}
        @Override public void sendFinished(String id, long t, FinishProof p) { proof = p; finishedAt = t; }
        @Override public void sendAttack(String f, String t) { attacks.add(f + ">" + t); }
        @Override public void requestFinalize() { finalizeRequests++; }
        @Override public boolean isAuthoritative() { return true; }
        @Override public void stop() {}
    }

    private static final class Rec implements GameSession.Listener {
        RoundResult result; int attackEvents, onMe; String lastTo;
        @Override public void onStateChanged() {}
        @Override public void onAttackEvent(String fi, String f, String ti, String t, boolean me) { attackEvents++; lastTo = ti; if (me) onMe++; }
        @Override public void onRoundEnded(RoundResult r) { result = r; }
    }

    private static GameEngine oneCardEngine() {
        return GameEngine.custom(new ArrayList<Card>(Arrays.asList(new Card(Suit.ONDE, 1))),
                new ArrayList<List<Card>>(), new ArrayList<Card>());
    }

    private static GameSession session(GameEngine e, FakeServer net, VirtualTime time, Rec rec) {
        return new GameSession(1L, ME, Arrays.asList(ME, B1), e, net, time, rec);
    }

    private static FinalResult ranking(boolean meFirst, boolean ranked) {
        FinalResult.Entry me = new FinalResult.Entry("me", 0, true, 1234, ranked ? 18 : 0, 50, 30);
        FinalResult.Entry b1 = new FinalResult.Entry("b1", 4, false, Long.MAX_VALUE, ranked ? -18 : 0, 20, 10);
        return new FinalResult(meFirst ? Arrays.asList(me, b1) : Arrays.asList(b1, me), false, 40_000, ranked);
    }

    @Test public void winnerFreezesAndWaitsForTheOfficialRanking() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameSession s = session(oneCardEngine(), net, time, rec);
        s.startAt(0);
        time.runUntil(1234);
        assertTrue(s.play(Move.toFoundation(Move.Source.MAIN, -1, Suit.ONDE.ordinal())));

        assertNull("pas de classement avant la réponse du serveur", rec.result);
        assertTrue(s.isWaitingForResult());
        assertFalse(s.isRunning());
        assertEquals(1234, net.finishedAt);
        assertEquals(1, net.proof.actions);
        assertEquals("M>F0", net.proof.log);

        net.l.onResult(ranking(true, true));
        assertNotNull(rec.result);
        assertTrue(rec.result.iWon());
        assertTrue(rec.result.ranked);
        assertEquals(18, rec.result.ranking.get(0).ratingDelta);
        assertEquals(50, rec.result.ranking.get(0).xp);
    }

    @Test public void theServerHasTheLastWordEvenOnMyOwnVictory() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameSession s = session(oneCardEngine(), net, time, rec);
        s.startAt(0);
        s.play(Move.toFoundation(Move.Source.MAIN, -1, Suit.ONDE.ordinal()));
        net.l.onResult(ranking(false, true));      // victoire refusée par l'anti-triche
        assertFalse(rec.result.iWon());
        assertEquals(1, rec.result.myRank);
    }

    @Test public void anOpponentFinishingFreezesMyBoardUntilTheResult() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameEngine e = GameEngine.forPlayer(1L, 0);
        GameSession s = session(e, net, time, rec);
        s.startAt(0);
        s.onFinished("b1", 5000);
        assertTrue(s.isWaitingForResult());
        assertFalse(s.play(Move.toFoundation(Move.Source.MAIN, -1, 0)));
        assertNull(rec.result);
        net.l.onResult(ranking(false, false));
        assertNotNull(rec.result);
    }

    @Test public void timeoutAsksTheServerToFinalizeExactlyOnce() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameSession s = session(GameEngine.forPlayer(1L, 0), net, time, rec);
        s.startAt(0);
        time.runUntil(GameConfig.ROUND_TIMEOUT_MS + 1);
        s.tick(); s.tick(); s.tick();
        assertEquals(1, net.finalizeRequests);
        assertTrue(s.isWaitingForResult());
    }

    @Test public void aSilentServerFallsBackToAProvisionalLocalRanking() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameSession s = session(oneCardEngine(), net, time, rec);
        s.startAt(0);
        s.play(Move.toFoundation(Move.Source.MAIN, -1, Suit.ONDE.ordinal()));
        time.runUntil(GameSession.RESULT_WAIT_MS - 1); s.tick();
        assertNull(rec.result);
        time.runUntil(GameSession.RESULT_WAIT_MS + 1); s.tick();
        assertNotNull(rec.result);
        assertFalse(rec.result.ranked);       // provisoire : jamais compté comme classé
        assertTrue(rec.result.iWon());
    }

    @Test public void startAtFollowsTheSharedServerClock() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameSession s = session(GameEngine.forPlayer(1L, 0), net, time, rec);
        time.runUntil(10_000);
        s.startAt(12_000);                      // le serveur a fixé le GO à 12 s
        assertEquals(0, s.elapsedMs());          // pas de temps négatif pendant le compte à rebours
        time.runUntil(13_500);
        assertEquals(1_500, s.elapsedMs());
    }

    @Test public void myAttackIsAnnouncedByTheServerNotLocally() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        List<Card> main = new ArrayList<>();
        main.add(new Card(Suit.FEU, 9));
        for (int v = GameConfig.MAX_VALUE; v >= 1; v--) main.add(new Card(Suit.ONDE, v));
        GameEngine e = GameEngine.custom(main, new ArrayList<List<Card>>(), new ArrayList<Card>());
        GameSession s = session(e, net, time, rec);
        s.startAt(0);
        for (int i = 0; i < GameConfig.MAX_VALUE; i++) s.play(Move.toFoundation(Move.Source.MAIN, -1, 0));
        assertTrue(s.attack());
        assertEquals(Arrays.asList("me>b1"), net.attacks);
        assertEquals(0, rec.attackEvents);       // l'annonce viendra de l'événement serveur
        assertEquals("b1", s.lastAttackTarget());                  // de quoi lancer l'effet visuel sans attendre le serveur
        net.l.onAttack("me", "b1");
        assertEquals(1, rec.attackEvents);
        assertEquals("b1", rec.lastTo);
    }

    @Test public void anIncomingAttackAddsTheDeterministicMalusCard() {
        VirtualTime time = new VirtualTime(); Rec rec = new Rec(); FakeServer net = new FakeServer();
        GameEngine e = GameEngine.forPlayer(7L, 0);
        GameSession s = new GameSession(7L, ME, Arrays.asList(ME, B1), e, net, time, rec);
        s.startAt(0);
        int before = e.cardsRemaining();
        net.l.onAttack("b1", "me");
        assertEquals(before + 1, e.cardsRemaining());
        assertEquals(1, rec.onMe);
        assertEquals(1, e.malusReceived());
    }
}
