package fr.accentweb.kadenz.session;

import static org.junit.Assert.*;

import fr.accentweb.kadenz.engine.*;

import java.util.List;

import org.junit.Test;

public class MoveLogTest {

    @Test public void tokensRoundTrip() {
        Move[] moves = {
                Move.toFoundation(Move.Source.MAIN, -1, 2),
                Move.toTableau(Move.Source.WASTE, -1, 3),
                Move.toFoundation(Move.Source.TABLEAU, 1, 0),
                Move.toTableau(Move.Source.TABLEAU, 2, 0)
        };
        for (Move m : moves) assertEquals(m, MoveLog.decode(MoveLog.encode(m)));
        assertEquals("M>F2", MoveLog.encode(moves[0]));
        assertEquals("T1>F0", MoveLog.encode(moves[2]));
        assertNull(MoveLog.decode("D"));
    }

    /** Une manche jouée puis rejouée depuis son journal donne exactement le même plateau final. */
    @Test public void replayingTheLogReproducesTheRound() {
        for (long seed = 0; seed < 30; seed++) {
            List<Card> deck = DeckGenerator.playable(seed, 0);
            GameEngine live = new GameEngine(deck);
            MoveLog log = new MoveLog();
            GreedyPlayer brain = new GreedyPlayer();
            for (int guard = 0; guard < 3000 && !live.isFinished(); guard++) {
                GreedyPlayer.Action a = brain.next(live);
                if (a.move != null) { assertTrue(live.apply(a.move).success); log.addMove(a.move); }
                else if (a.draw) { live.draw(); log.addDraw(); }
                else break;
            }
            GameEngine replay = new GameEngine(deck);
            String encoded = log.encode();
            if (!encoded.isEmpty()) {
                for (String token : encoded.split(",")) {
                    Move m = MoveLog.decode(token);
                    if (m == null) replay.draw(); else assertTrue(replay.apply(m).success);
                }
            }
            assertEquals(live.cardsRemaining(), replay.cardsRemaining());
            assertEquals(live.foundationTotal(), replay.foundationTotal());
            assertEquals(log.size(), replay.plays() + replay.draws());
        }
    }
}
