import fr.accentweb.kadenz.engine.*;
import fr.accentweb.kadenz.session.MoveLog;

import java.util.List;

/**
 * Génère la fixture de parité Java <-> JavaScript (voir kadenz-back/README.md).
 * Usage (depuis la racine du projet Android) :
 *   javac -d /tmp/parity -sourcepath app/src/main/java tools/ParityFixture.java
 *   java -cp /tmp/parity ParityFixture > ../kadenz-back/functions/test/fixtures/parity.json
 */
public class ParityFixture {
    static String deck(List<Card> d) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < d.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('[').append(d.get(i).suit.ordinal()).append(',').append(d.get(i).value).append(']');
        }
        return sb.append(']').toString();
    }

    /** Joue le paquet avec le joueur glouton, avec M cartes Malus déjà reçues. */
    static String game(long seed, int player, int malus) {
        GameEngine e = new GameEngine(DeckGenerator.playable(seed, player));
        for (int k = 0; k < malus; k++) e.receiveMalus(DeckGenerator.malusCard(seed, player, k));
        MoveLog log = new MoveLog();
        GreedyPlayer brain = new GreedyPlayer();
        int idle = 0;
        for (int guard = 0; guard < 20000 && !e.isFinished(); guard++) {
            GreedyPlayer.Action a = brain.next(e);
            if (a.move != null) { e.apply(a.move); log.addMove(a.move); idle = 0; }
            else if (a.draw) { e.draw(); log.addDraw(); if (++idle > e.stockSize() + e.wasteSize() + 2) break; }
            else break;
        }
        return "{\"malus\":" + malus + ",\"log\":\"" + log.encode() + "\",\"remaining\":" + e.cardsRemaining()
                + ",\"plays\":" + e.plays() + ",\"draws\":" + e.draws() + ",\"foundation\":" + e.foundationTotal() + "}";
    }

    public static void main(String[] args) {
        long[] seeds = {0, 1, 2, 3, 7, 42, 99, 1337, 24680, 123456789L, 987654321012L, 4503599627370495L};
        StringBuilder out = new StringBuilder("[\n");
        boolean first = true;
        for (long seed : seeds) {
            for (int p = 0; p < 4; p++) {
                if (!first) out.append(",\n");
                first = false;
                out.append("{\"seed\":").append(seed).append(",\"player\":").append(p);
                out.append(",\"raw\":").append(deck(DeckGenerator.shuffled(seed, p, 0)));
                out.append(",\"rawGreedy\":").append(GreedyPlayer.simulate(DeckGenerator.shuffled(seed, p, 0)));
                out.append(",\"deck\":").append(deck(DeckGenerator.playable(seed, p)));
                out.append(",\"malusCards\":[");
                for (int k = 0; k < 5; k++) {
                    Card c = DeckGenerator.malusCard(seed, p, k);
                    if (k > 0) out.append(',');
                    out.append('[').append(c.suit.ordinal()).append(',').append(c.value).append(']');
                }
                out.append("],\"games\":[").append(game(seed, p, 0)).append(',').append(game(seed, p, 2)).append("]}");
            }
        }
        out.append("\n]\n");
        System.out.print(out);
    }
}
