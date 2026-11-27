package fr.accentweb.kadenz.session;

import static org.junit.Assert.*;

import fr.accentweb.kadenz.engine.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class GameSessionTest {

    private static final PlayerInfo ME = new PlayerInfo("me", "Moi", false, 0);

    private static final class Recorder implements GameSession.Listener {
        RoundResult result;
        int attacksOnMe, attackEvents;
        @Override public void onStateChanged() {}
        @Override public void onAttackEvent(String fi, String f, String ti, String t, boolean me) { attackEvents++; if (me) attacksOnMe++; }
        @Override public void onRoundEnded(RoundResult r) { result = r; }
    }

    /** Réseau muet : personne d'autre ne joue. Enregistre ce que le joueur envoie. */
    private static final class SilentNetwork implements GameNetwork {
        final List<String> attacks = new ArrayList<>();
        boolean stopped;
        @Override public void start(Listener l) {}
        @Override public void sendProgress(String id, int r, long t) {}
        @Override public void sendFinished(String id, long t, FinishProof proof) {}
        @Override public void sendAttack(String from, String to) { attacks.add(from + ">" + to); }
        @Override public void requestFinalize() {}
        @Override public boolean isAuthoritative() { return false; }
        @Override public void stop() { stopped = true; }
    }

    private static List<PlayerInfo> table(PlayerInfo... others) {
        List<PlayerInfo> all = new ArrayList<>();
        all.add(ME);
        all.addAll(Arrays.asList(others));
        return all;
    }

    private static List<LocalTrainingNetwork.BotSpec> bots(Difficulty d) {
        List<LocalTrainingNetwork.BotSpec> specs = new ArrayList<>();
        specs.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("b1", "Alex", true, 1), d));
        specs.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("b2", "Maria", true, 2), d));
        specs.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("b3", "Tom", true, 3), d));
        return specs;
    }

    private static List<PlayerInfo> infos(List<LocalTrainingNetwork.BotSpec> specs) {
        List<PlayerInfo> all = new ArrayList<>();
        all.add(ME);
        for (LocalTrainingNetwork.BotSpec s : specs) all.add(s.info);
        return all;
    }

    /** Cherche une graine dont le deal du joueur 0 est entièrement jouable par le joueur glouton. */
    private static long solvableSeed() {
        for (long s = 0; s < 500; s++) if (GreedyPlayer.simulate(DeckGenerator.playable(s, 0)) == 0) return s;
        throw new AssertionError("aucune graine résoluble trouvée");
    }

    // ---------------------------------------------------------------- fin de manche

    @Test public void roundTimesOutWhenNobodyFinishes() {
        VirtualTime time = new VirtualTime();
        Recorder rec = new Recorder();
        GameSession s = new GameSession(1L, ME, table(new PlayerInfo("x", "X", true, 1)),
                GameEngine.forPlayer(1L, 0), new SilentNetwork(), time, rec);
        s.start();
        time.runUntil(GameConfig.ROUND_TIMEOUT_MS - 1); s.tick();
        assertNull(rec.result);
        time.runUntil(GameConfig.ROUND_TIMEOUT_MS + 1); s.tick();
        assertNotNull(rec.result);
        assertTrue(rec.result.timedOut);
        assertFalse(s.isRunning());
    }

    @Test public void aBotFinishingEndsTheRoundForEveryone() {
        VirtualTime time = new VirtualTime();
        Recorder rec = new Recorder();
        List<LocalTrainingNetwork.BotSpec> specs = bots(Difficulty.EXPERT);
        GameSession s = new GameSession(3L, ME, infos(specs), GameEngine.forPlayer(3L, 0),
                new LocalTrainingNetwork(3L, "me", specs, time, time), time, rec);
        s.start();
        time.runUntil(GameConfig.ROUND_TIMEOUT_MS + 1_000); s.tick();
        assertNotNull(rec.result);
        assertEquals(4, rec.result.ranking.size());
        // Les finisseurs sont classés avant les autres.
        boolean seenUnfinished = false;
        for (RoundResult.Row row : rec.result.ranking) {
            if (!row.finished) seenUnfinished = true;
            else assertFalse("un finisseur après un non-finisseur", seenUnfinished);
        }
    }

    @Test public void aFastHumanBeatsNormalBots() {
        long seed = solvableSeed();
        final VirtualTime time = new VirtualTime();
        Recorder rec = new Recorder();
        List<LocalTrainingNetwork.BotSpec> specs = bots(Difficulty.NORMAL);
        final GameEngine engine = GameEngine.forPlayer(seed, 0);
        final GameSession s = new GameSession(seed, ME, infos(specs), engine,
                new LocalTrainingNetwork(seed, "me", specs, time, time), time, rec);
        s.start();

        final GreedyPlayer brain = new GreedyPlayer();
        final Runnable[] human = new Runnable[1];
        human[0] = new Runnable() { @Override public void run() {
            if (!s.isRunning()) return;
            GreedyPlayer.Action a = brain.next(engine);
            if (a.move != null) s.play(a.move); else if (a.draw) s.draw();
            time.post(human[0], 300);      // un joueur rapide : une action toutes les 300 ms
        }};
        time.post(human[0], 300);
        time.runUntil(GameConfig.ROUND_TIMEOUT_MS);

        assertNotNull(rec.result);
        assertTrue("le joueur rapide devrait gagner", rec.result.iWon());
        assertEquals(0, rec.result.myRank);
    }

    // ---------------------------------------------------------------- attaques

    @Test public void fullGaugeLetsMeAttackTheLeaderOnceThenCoolsDown() {
        VirtualTime time = new VirtualTime();
        Recorder rec = new Recorder();
        SilentNetwork net = new SilentNetwork();
        List<Card> main = new ArrayList<>();
        main.add(new Card(Suit.FEU, 9));
        for (int v = GameConfig.MAX_VALUE; v >= 1; v--) main.add(new Card(Suit.ONDE, v));
        GameEngine engine = GameEngine.custom(main, new ArrayList<List<Card>>(), new ArrayList<Card>());
        GameSession s = new GameSession(1L, ME, table(new PlayerInfo("b1", "Alex", true, 1)), engine, net, time, rec);
        s.start();
        assertFalse(s.canAttack());
        for (int i = 0; i < GameConfig.MAX_VALUE; i++) {
            assertTrue(s.play(Move.toFoundation(Move.Source.MAIN, -1, Suit.ONDE.ordinal())));
        }
        assertTrue(s.canAttack());
        assertTrue(s.attack());
        assertEquals(Arrays.asList("me>b1"), net.attacks);
        assertFalse(s.canAttack());                       // jauge vidée
        assertTrue(s.attackCooldownLeftMs() > 0);
    }

    @Test public void anIncomingAttackAddsOneCardToMyPile() {
        VirtualTime time = new VirtualTime();
        Recorder rec = new Recorder();
        GameEngine engine = GameEngine.forPlayer(1L, 0);
        GameSession s = new GameSession(1L, ME, table(new PlayerInfo("b1", "Alex", true, 1)),
                engine, new SilentNetwork(), time, rec);
        s.start();
        int before = engine.cardsRemaining();
        s.onAttack("b1", "me");
        assertEquals(before + 1, engine.cardsRemaining());
        assertEquals(1, rec.attacksOnMe);
    }

    @Test public void movesAreRefusedOnceTheRoundIsOver() {
        VirtualTime time = new VirtualTime();
        Recorder rec = new Recorder();
        GameEngine engine = GameEngine.custom(
                new ArrayList<Card>(Arrays.asList(new Card(Suit.ONDE, 1))), new ArrayList<List<Card>>(), new ArrayList<Card>());
        GameSession s = new GameSession(1L, ME, table(new PlayerInfo("b1", "Alex", true, 1)),
                engine, new SilentNetwork(), time, rec);
        s.start();
        assertTrue(s.play(Move.toFoundation(Move.Source.MAIN, -1, Suit.ONDE.ordinal())));
        assertTrue(rec.result.iWon());
        assertFalse(s.play(Move.toFoundation(Move.Source.MAIN, -1, Suit.ONDE.ordinal())));
    }
}
