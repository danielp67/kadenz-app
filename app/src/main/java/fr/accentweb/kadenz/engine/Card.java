package fr.accentweb.kadenz.engine;

/** Carte immuable : une couleur et une valeur de 1 à 13. */
public final class Card {
    public final Suit suit;
    public final int value;

    public Card(Suit suit, int value) {
        if (suit == null) throw new IllegalArgumentException("suit null");
        if (value < 1 || value > GameConfig.MAX_VALUE) {
            throw new IllegalArgumentException("valeur invalide: " + value);
        }
        this.suit = suit;
        this.value = value;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Card)) return false;
        Card c = (Card) o;
        return c.suit == suit && c.value == value;
    }

    @Override public int hashCode() { return suit.ordinal() * 31 + value; }

    @Override public String toString() { return suit.name() + value; }
}
