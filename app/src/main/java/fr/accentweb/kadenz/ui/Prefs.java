package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.content.SharedPreferences;

/** Petites préférences locales. `clearAll` sert à la suppression du compte (remise à zéro complète du téléphone). */
public final class Prefs {
    private static final String FILE = "kadenz";
    private Prefs() {}

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public static String name(Context c)               { return sp(c).getString("name", ""); }
    public static void setName(Context c, String n)    { sp(c).edit().putString("name", n).apply(); }
    public static boolean tutorialDone(Context c)      { return sp(c).getBoolean("tutorialDone", false); }
    public static void setTutorialDone(Context c)      { sp(c).edit().putBoolean("tutorialDone", true).apply(); }

    /** Vrai une fois que le joueur a choisi sa langue (ou confirmé celle proposée) au premier lancement. */
    public static boolean languageChosen(Context c)    { return sp(c).getBoolean("languageChosen", false); }
    public static void setLanguageChosen(Context c)    { sp(c).edit().putBoolean("languageChosen", true).apply(); }

    /** Niveau de l'entraînement : indice dans Difficulty (0 = débutant, par défaut : on n'effraie pas les nouveaux). */
    public static int difficulty(Context c)            { return sp(c).getInt("difficulty", 0); }
    public static void setDifficulty(Context c, int d) { sp(c).edit().putInt("difficulty", d).apply(); }

    public static void clearAll(Context c)             { sp(c).edit().clear().commit(); }
}
