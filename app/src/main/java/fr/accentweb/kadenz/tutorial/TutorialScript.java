package fr.accentweb.kadenz.tutorial;

import fr.accentweb.kadenz.engine.Card;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.Move;
import fr.accentweb.kadenz.engine.MoveResult;
import fr.accentweb.kadenz.engine.Suit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Tutoriel guidé : un plateau scénarisé de 5 cartes où chaque étape enseigne une règle et attend UN coup précis.
 * Pur Java (aucune dépendance Android) : testable, et le texte est référencé par clé (res/values/strings.xml).
 *
 * On apprend en jouant plutôt qu'en regardant une démo : le joueur fait lui-même chaque geste, avec le coup
 * attendu mis en surbrillance. À la fin du tutoriel, il connaît : Fondations, Tableau, pioche, combo, attaque,
 * condition de victoire.
 */
public final class TutorialScript {

    public enum Kind { INFO, MOVE, DRAW, ATTACK }

    public static final class Step {
        public final Kind kind;
        public final String key;      // préfixe des chaînes : <key>_title / <key>_text
        public final Move expected;   // pour MOVE, sinon null

        Step(Kind kind, String key, Move expected) { this.kind = kind; this.key = key; this.expected = expected; }
    }

    private final GameEngine engine;
    private final List<Step> steps;
    private int index;

    public TutorialScript() {
        engine = buildBoard();
        final int ONDE = Suit.ONDE.ordinal();
        List<Step> s = new ArrayList<>();
        s.add(new Step(Kind.INFO,   "tuto_goal", null));
        s.add(new Step(Kind.MOVE,   "tuto_foundation1", Move.toFoundation(Move.Source.MAIN, -1, ONDE)));
        s.add(new Step(Kind.MOVE,   "tuto_foundation2", Move.toFoundation(Move.Source.MAIN, -1, ONDE)));
        s.add(new Step(Kind.MOVE,   "tuto_tableau",     Move.toTableau(Move.Source.MAIN, -1, 0)));
        s.add(new Step(Kind.INFO,   "tuto_combo", null));
        s.add(new Step(Kind.DRAW,   "tuto_draw", null));
        s.add(new Step(Kind.MOVE,   "tuto_waste",       Move.toFoundation(Move.Source.WASTE, -1, ONDE)));
        s.add(new Step(Kind.ATTACK, "tuto_attack", null));
        s.add(new Step(Kind.DRAW,   "tuto_draw2", null));
        s.add(new Step(Kind.MOVE,   "tuto_tableau2",    Move.toTableau(Move.Source.WASTE, -1, 3)));
        s.add(new Step(Kind.MOVE,   "tuto_tableau3",    Move.toTableau(Move.Source.MAIN, -1, 3)));
        s.add(new Step(Kind.MOVE,   "tuto_last",        Move.toFoundation(Move.Source.MAIN, -1, ONDE)));
        s.add(new Step(Kind.INFO,   "tuto_done", null));
        steps = Collections.unmodifiableList(s);
    }

    /** Pile (dessous -> dessus) : 1 Onde, 2 Onde, 4 Feu, 8 Astre, 4 Onde. Stock : 3 Onde puis 9 Foudre à piocher. */
    private static GameEngine buildBoard() {
        List<Card> main = new ArrayList<>(Arrays.asList(
                new Card(Suit.ONDE, 4), new Card(Suit.ASTRE, 8), new Card(Suit.FEU, 4),
                new Card(Suit.ONDE, 2), new Card(Suit.ONDE, 1)));
        List<List<Card>> cols = new ArrayList<>();
        cols.add(new ArrayList<>(Arrays.asList(new Card(Suit.FOUDRE, 5))));
        cols.add(new ArrayList<>(Arrays.asList(new Card(Suit.FEU, 7))));
        cols.add(new ArrayList<>(Arrays.asList(new Card(Suit.ASTRE, 6))));
        cols.add(new ArrayList<>(Arrays.asList(new Card(Suit.ASTRE, 10))));
        List<Card> stock = new ArrayList<>(Arrays.asList(new Card(Suit.FOUDRE, 9), new Card(Suit.ONDE, 3)));
        return GameEngine.custom(main, cols, stock);
    }

    public GameEngine engine()   { return engine; }
    public List<Step> steps()    { return steps; }
    public int index()           { return index; }
    public boolean isDone()      { return index >= steps.size(); }
    public Step current()        { return isDone() ? null : steps.get(index); }

    /** Le joueur a joué ce coup. Vrai (et appliqué) seulement si c'est le coup attendu à cette étape. */
    public boolean onMove(Move m) {
        Step s = current();
        if (s == null || s.kind != Kind.MOVE || !s.expected.equals(m)) return false;
        MoveResult r = engine.apply(m);
        if (!r.success) return false;
        index++;
        return true;
    }

    public boolean onDraw() {
        Step s = current();
        if (s == null || s.kind != Kind.DRAW) return false;
        if (!engine.draw()) return false;
        index++;
        return true;
    }

    /** Le bouton ATTAQUE est simulé : la jauge réelle n'a que 1 combo à ce stade. */
    public boolean onAttack() {
        Step s = current();
        if (s == null || s.kind != Kind.ATTACK) return false;
        index++;
        return true;
    }

    /** Bouton SUIVANT d'une étape d'information. */
    public boolean onNext() {
        Step s = current();
        if (s == null || s.kind != Kind.INFO) return false;
        index++;
        return true;
    }
}
