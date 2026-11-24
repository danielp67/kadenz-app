package fr.accentweb.kadenz.engine;

/**
 * Les 4 couleurs du jeu (identité propre, voir section 52.2 des specs).
 * L'ordre (ordinal) correspond aux cartes de la DA : teal, rouge, jaune, violet.
 * Accessibilité : chaque couleur est AUSSI associée à une forme distincte côté UI.
 */
public enum Suit {
    ONDE,    // teal    -> cercle
    FEU,     // rouge   -> triangle
    FOUDRE,  // jaune   -> carré
    ASTRE    // violet  -> losange
}
