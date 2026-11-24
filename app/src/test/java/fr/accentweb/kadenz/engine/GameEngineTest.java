package fr.accentweb.kadenz.engine;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.junit.Test;

public class GameEngineTest {

    // ---- helpers
    private static Card c(Suit s, int v) { return new Card(s, v); }
    private static List<Card> list(Card... cs) { return new ArrayList<>(Arrays.asList(cs)); }
    private static List<List<Card>> cols(List<Card>... cs) { return new ArrayList<List<Card>>(Arrays.asList(cs)); }
    private static final Move.Source MAIN = Move.Source.MAIN, WASTE = Move.Source.WASTE, TAB = Move.Source.TABLEAU;
    private static Move toF(Move.Source s, int si, Suit suit) { return Move.toFoundation(s, si, suit.ordinal()); }

    // ---- distribution / déterminisme

    @Test public void dealHasExpectedSizes() {
        GameEngine e = new GameEngine(DeckGenerator.shuffled(1L, 0, 0));
        assertEquals(GameConfig.MAIN_PILE_SIZE, e.cardsRemaining());
        for (int i = 0; i < GameConfig.TABLEAU_COLUMNS; i++) assertEquals(GameConfig.INITIAL_CARDS_PER_COLUMN, e.tableauColumn(i).size());
        int expectedStock = GameConfig.DECK_SIZE - GameConfig.MAIN_PILE_SIZE
                - GameConfig.TABLEAU_COLUMNS * GameConfig.INITIAL_CARDS_PER_COLUMN;
        assertEquals(expectedStock, e.stockSize());
    }

    @Test public void shuffledDeckContainsEveryCardOnce() {
        List<Card> d = DeckGenerator.shuffled(42L, 2, 0);
        assertEquals(GameConfig.DECK_SIZE, d.size());
        assertEquals(GameConfig.DECK_SIZE, new HashSet<>(d).size());
    }

    @Test public void sameSeedSamePlayerGivesSameDeck() {
        assertEquals(DeckGenerator.playable(7L, 1), DeckGenerator.playable(7L, 1));
    }

    @Test public void differentPlayersGetDifferentOrders() {
        assertNotEquals(DeckGenerator.playable(7L, 0), DeckGenerator.playable(7L, 1));
    }

    // ---- Fondations

    @Test public void foundationBuildsUpFromAce() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 2), c(Suit.ONDE, 1)), new ArrayList<List<Card>>(), list());
        assertTrue(e.apply(toF(MAIN, -1, Suit.ONDE)).success);
        assertTrue(e.apply(toF(MAIN, -1, Suit.ONDE)).success);
        assertEquals(2, e.foundationTop(Suit.ONDE.ordinal()));
    }

    @Test public void foundationRejectsWrongOrderAndCountsInvalid() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 3)), new ArrayList<List<Card>>(), list());
        MoveResult r = e.apply(toF(MAIN, -1, Suit.ONDE));
        assertFalse(r.success);
        assertEquals(1, e.invalidMoves());
        assertEquals(1, e.cardsRemaining());
    }

    @Test public void foundationRejectsWrongSuit() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 1)), new ArrayList<List<Card>>(), list());
        assertFalse(e.apply(toF(MAIN, -1, Suit.FEU)).success);
    }

    // ---- Tableau

    @Test public void tableauAcceptsDescendingOnly() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 6), c(Suit.ONDE, 4)),
                cols(list(c(Suit.FEU, 5))), list());
        assertTrue(e.apply(Move.toTableau(MAIN, -1, 0)).success);     // 4 sur 5 : ok
        assertFalse(e.apply(Move.toTableau(MAIN, -1, 0)).success);    // 6 sur 4 : refusé
    }

    @Test public void emptyColumnAcceptsAnyCard() {
        GameEngine e = GameEngine.custom(list(c(Suit.FOUDRE, 9)), new ArrayList<List<Card>>(), list());
        assertTrue(e.apply(Move.toTableau(MAIN, -1, 2)).success);
    }

    @Test public void lonelyCardCannotMoveToEmptyColumn() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 9)), cols(list(c(Suit.FEU, 5))), list());
        assertFalse(e.apply(Move.toTableau(TAB, 0, 1)).success);
    }

    // ---- Pioche / recyclage

    @Test public void drawRecyclesWithoutReshuffling() {
        Card a = c(Suit.ONDE, 1), b = c(Suit.FEU, 2), cc = c(Suit.FOUDRE, 3);
        GameEngine e = GameEngine.custom(list(c(Suit.ASTRE, 9)), new ArrayList<List<Card>>(), list(a, b, cc)); // dessus = cc
        e.draw(); assertEquals(cc, e.peek(WASTE, -1));
        e.draw(); assertEquals(b, e.peek(WASTE, -1));
        e.draw(); assertEquals(a, e.peek(WASTE, -1));
        assertEquals(0, e.stockSize());
        e.draw();                                   // recyclage : on repart du même ordre
        assertEquals(cc, e.peek(WASTE, -1));
        assertEquals(1, e.recycles());
    }

    // ---- Combos / attaque

    @Test public void threePlaysInARowTriggerACombo() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 3), c(Suit.ONDE, 2), c(Suit.ONDE, 1), c(Suit.FEU, 9)),
                new ArrayList<List<Card>>(), list());
        assertFalse(e.apply(Move.toTableau(MAIN, -1, 0)).comboTriggered);   // 9 sur colonne vide
        assertFalse(e.apply(toF(MAIN, -1, Suit.ONDE)).comboTriggered);
        MoveResult third = e.apply(toF(MAIN, -1, Suit.ONDE));
        assertTrue(third.comboTriggered);
        assertEquals(1, e.gauge());
    }

    @Test public void drawingBreaksTheStreak() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 3), c(Suit.ONDE, 2), c(Suit.ONDE, 1), c(Suit.FEU, 9)),
                new ArrayList<List<Card>>(), list(c(Suit.ASTRE, 5)));
        e.apply(Move.toTableau(MAIN, -1, 0));
        e.apply(toF(MAIN, -1, Suit.ONDE));
        e.draw();
        e.apply(toF(MAIN, -1, Suit.ONDE));
        assertEquals(0, e.gauge());
    }

    @Test public void shufflingBetweenColumnsCannotFarmCombos() {
        // A = [5,4], B = [5] : on peut faire passer le 4 de A vers B puis de B vers A à l'infini.
        GameEngine e = GameEngine.custom(list(c(Suit.ASTRE, 9)),
                cols(list(c(Suit.FEU, 5), c(Suit.FEU, 4)), list(c(Suit.ONDE, 5))), list());
        for (int i = 0; i < 6; i++) {
            assertTrue(e.apply(Move.toTableau(TAB, i % 2 == 0 ? 0 : 1, i % 2 == 0 ? 1 : 0)).success);
        }
        assertEquals(0, e.gauge());
    }

    @Test public void emptyingAColumnToFoundationChargesTheGauge() {
        GameEngine e = GameEngine.custom(list(c(Suit.ASTRE, 9)), cols(list(c(Suit.ONDE, 1))), list());
        MoveResult r = e.apply(toF(TAB, 0, Suit.ONDE));
        assertTrue(r.columnEmptied);
        assertEquals(1, e.gauge());
    }

    @Test public void fullGaugeAllowsExactlyOneAttack() {
        List<Card> main = list(c(Suit.FEU, 9));          // carte coincée tout en bas : la manche ne se termine pas
        for (int v = GameConfig.MAX_VALUE; v >= 1; v--) main.add(c(Suit.ONDE, v));
        GameEngine e = GameEngine.custom(main, new ArrayList<List<Card>>(), list());
        for (int i = 0; i < GameConfig.MAX_VALUE; i++) assertTrue(e.apply(toF(MAIN, -1, Suit.ONDE)).success);
        assertTrue(e.gaugeFull());
        assertTrue(e.tryConsumeAttack());
        assertFalse(e.tryConsumeAttack());
        assertEquals(1, e.attacksSent());
    }

    // ---- Malus / victoire / blocage

    @Test public void malusGoesToTheBottomOfTheMainPile() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 1)), new ArrayList<List<Card>>(), list());
        assertTrue(e.receiveMalus(c(Suit.FEU, 9)));
        assertEquals(2, e.cardsRemaining());
        assertEquals(c(Suit.ONDE, 1), e.peek(MAIN, -1));      // le dessus n'a pas bougé
        e.apply(toF(MAIN, -1, Suit.ONDE));
        assertEquals(c(Suit.FEU, 9), e.peek(MAIN, -1));
    }

    @Test public void emptyingTheMainPileWinsAndFreezesTheBoard() {
        GameEngine e = GameEngine.custom(list(c(Suit.ONDE, 1)), new ArrayList<List<Card>>(), list(c(Suit.FEU, 1)));
        MoveResult r = e.apply(toF(MAIN, -1, Suit.ONDE));
        assertTrue(r.finished);
        assertTrue(e.isFinished());
        assertFalse(e.draw());
        assertFalse(e.receiveMalus(c(Suit.FEU, 2)));
    }

    @Test public void deadlockIsDetectedAndLiftedByTheStock() {
        List<List<Card>> tab = cols(list(c(Suit.FEU, 2)), list(c(Suit.FEU, 2)), list(c(Suit.FEU, 2)), list(c(Suit.FEU, 2)));
        GameEngine stuck = GameEngine.custom(list(c(Suit.FEU, 9)), tab, list());
        assertTrue(stuck.isDeadlocked());
        GameEngine free = GameEngine.custom(list(c(Suit.FEU, 9)), tab, list(c(Suit.ONDE, 1)));
        assertFalse(free.isDeadlocked());
    }
}
