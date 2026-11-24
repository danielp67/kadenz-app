package fr.accentweb.kadenz.engine;

import static org.junit.Assert.*;

import org.junit.Test;

public class GreedyPlayerTest {

    @Test public void filteredDealsAreAlmostSolvableByTheGreedyPlayer() {
        for (long seed = 0; seed < 300; seed++) {
            for (int p = 0; p < 4; p++) {
                int remaining = GreedyPlayer.simulate(DeckGenerator.playable(seed, p));
                assertTrue("seed " + seed + " joueur " + p + " : " + remaining + " cartes restantes",
                        remaining <= GameConfig.DEAL_MAX_GREEDY_REMAINING);
            }
        }
    }

    @Test public void greedyPlayerNeverProposesAnIllegalMove() {
        GreedyPlayer brain = new GreedyPlayer();
        for (long seed = 0; seed < 100; seed++) {
            GameEngine e = new GameEngine(DeckGenerator.shuffled(seed, 0, 0));
            for (int guard = 0; guard < 2000 && !e.isFinished(); guard++) {
                GreedyPlayer.Action a = brain.next(e);
                if (a.move != null) assertTrue("coup illégal: " + a.move, e.apply(a.move).success);
                else if (a.draw) e.draw();
                else break;
            }
            assertEquals(0, e.invalidMoves());
        }
    }

    @Test public void malusCardsAreDeterministicAndVaried() {
        assertEquals(DeckGenerator.malusCard(5L, 1, 0), DeckGenerator.malusCard(5L, 1, 0));
        java.util.HashSet<Card> seen = new java.util.HashSet<>();
        for (int i = 0; i < 40; i++) seen.add(DeckGenerator.malusCard(5L, 1, i));
        assertTrue(seen.size() > 10);
    }
}
