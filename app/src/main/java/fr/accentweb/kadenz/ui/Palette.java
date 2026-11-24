package fr.accentweb.kadenz.ui;

import fr.accentweb.kadenz.engine.Suit;

/** Couleurs de la DA KADENZ (section 52). Les mêmes valeurs existent dans res/values/colors.xml. */
public final class Palette {
    private Palette() {}

    public static final int BG        = 0xFF0A0B1F;
    public static final int SURFACE   = 0xFF14133B;   // #14133B
    public static final int SURFACE_2 = 0xFF1F1D50;
    public static final int STROKE    = 0xFF3A3875;
    public static final int TEXT      = 0xFFF3F1FF;
    public static final int TEXT_DIM  = 0xFF8E8CC7;
    public static final int CORAL     = 0xFFFF3D6E;  // #FF3D6E
    public static final int TEAL      = 0xFF00E5C6;  // #00E5C6
    public static final int GOLD      = 0xFFFFC93C;  // #FFC93C

    /** Couleur de remplissage des cartes (légèrement plus profonde que les accents pour la lisibilité du texte). */
    public static int suitColor(Suit s) {
        switch (s) {
            case ONDE:   return 0xFF0FB5A5;
            case FEU:    return 0xFFF2385F;
            case FOUDRE: return 0xFFF8B92E;
            default:     return 0xFF7E57E0;
        }
    }

    public static int onSuit(Suit s) {
        return s == Suit.FOUDRE ? 0xFF3A2A00 : 0xFFFFFFFF;
    }

    public static final int[] AVATARS = { TEAL, CORAL, GOLD, 0xFF8B5CF6 };
}
