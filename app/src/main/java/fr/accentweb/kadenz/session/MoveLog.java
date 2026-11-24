package fr.accentweb.kadenz.session;

import fr.accentweb.kadenz.engine.Move;

import java.util.ArrayList;
import java.util.List;

/**
 * Journal compact des actions d'un joueur, envoyé au serveur quand il termine sa pile.
 * Le serveur rejoue ce journal sur le même paquet (même graine) : si un seul coup est illégal
 * ou si la pile n'est pas vide à la fin, la victoire est refusée (anti-triche par rejeu, 51.8).
 *
 * Format : "D" = pioche ; sinon  S[col]>Tn  avec S = M (Pile), W (Défausse) ou T (Tableau, suivi de la colonne),
 * puis F (Fondation) ou T (colonne du Tableau) et son index. Exemples : "M>F0", "W>T2", "T1>T3".
 */
public final class MoveLog {
    private final List<String> tokens = new ArrayList<>();

    public void addDraw() { tokens.add("D"); }

    public void addMove(Move m) { tokens.add(encode(m)); }

    public int size() { return tokens.size(); }

    public String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(tokens.get(i));
        }
        return sb.toString();
    }

    public static String encode(Move m) {
        char s = m.source == Move.Source.MAIN ? 'M' : m.source == Move.Source.WASTE ? 'W' : 'T';
        StringBuilder sb = new StringBuilder().append(s);
        if (m.source == Move.Source.TABLEAU) sb.append(m.sourceIndex);
        sb.append('>').append(m.target == Move.Target.FOUNDATION ? 'F' : 'T').append(m.targetIndex);
        return sb.toString();
    }

    /** Décodage (tests et outils) : renvoie null pour une pioche, un Move sinon. */
    public static Move decode(String token) {
        if (token.equals("D")) return null;
        int gt = token.indexOf('>');
        char s = token.charAt(0);
        Move.Source src = s == 'M' ? Move.Source.MAIN : s == 'W' ? Move.Source.WASTE : Move.Source.TABLEAU;
        int srcIdx = src == Move.Source.TABLEAU ? Integer.parseInt(token.substring(1, gt)) : -1;
        boolean toF = token.charAt(gt + 1) == 'F';
        int tIdx = Integer.parseInt(token.substring(gt + 2));
        return toF ? Move.toFoundation(src, srcIdx, tIdx) : Move.toTableau(src, srcIdx, tIdx);
    }
}
