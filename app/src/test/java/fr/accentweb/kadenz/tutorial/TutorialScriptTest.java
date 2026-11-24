package fr.accentweb.kadenz.tutorial;

import static org.junit.Assert.*;

import fr.accentweb.kadenz.engine.*;

import org.junit.Test;

public class TutorialScriptTest {

    /** Joue le tutoriel de bout en bout en suivant les coups attendus. */
    private static void playAll(TutorialScript t) {
        int guard = 0;
        while (!t.isDone() && guard++ < 100) {
            TutorialScript.Step s = t.current();
            boolean ok;
            switch (s.kind) {
                case MOVE:   ok = t.onMove(s.expected); break;
                case DRAW:   ok = t.onDraw(); break;
                case ATTACK: ok = t.onAttack(); break;
                default:     ok = t.onNext();
            }
            assertTrue("étape bloquée : " + s.key, ok);
        }
    }

    @Test public void everyStepCanBePlayedInOrderAndThePileEndsEmpty() {
        TutorialScript t = new TutorialScript();
        playAll(t);
        assertTrue(t.isDone());
        assertTrue(t.engine().isFinished());
        assertEquals(0, t.engine().invalidMoves());
    }

    @Test public void aWrongMoveIsRefusedAndChangesNothing() {
        TutorialScript t = new TutorialScript();
        t.onNext();                                            // "objectif"
        int before = t.engine().cardsRemaining();
        assertFalse(t.onMove(Move.toTableau(Move.Source.MAIN, -1, 0)));   // attendu : Fondation
        assertFalse(t.onDraw());
        assertEquals(before, t.engine().cardsRemaining());
        assertEquals(1, t.index());
    }

    @Test public void theComboLessonHappensAfterThreeConsecutivePlays() {
        TutorialScript t = new TutorialScript();
        while (!"tuto_combo".equals(t.current().key)) {
            TutorialScript.Step s = t.current();
            if (s.kind == TutorialScript.Kind.MOVE) t.onMove(s.expected); else t.onNext();
        }
        assertEquals(1, t.engine().gauge());                   // le combo vient bien d'être déclenché
    }

    @Test public void theDrawnCardsAreTheOnesTheLessonsExpect() {
        TutorialScript t = new TutorialScript();
        while (!"tuto_draw".equals(t.current().key)) {
            TutorialScript.Step s = t.current();
            if (s.kind == TutorialScript.Kind.MOVE) t.onMove(s.expected); else t.onNext();
        }
        t.onDraw();
        assertEquals(new Card(Suit.ONDE, 3), t.engine().peek(Move.Source.WASTE, -1));
    }

    @Test public void stepKeysAreUnique() {
        java.util.HashSet<String> keys = new java.util.HashSet<>();
        for (TutorialScript.Step s : new TutorialScript().steps()) assertTrue(keys.add(s.key));
    }
}
