package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.content.SharedPreferences;

/** Petites préférences locales : pseudo et tutoriel. */
public final class Prefs {
    private static final String FILE = "kadenz";
    private Prefs() {}

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public static String name(Context c)               { return sp(c).getString("name", ""); }
    public static void setName(Context c, String n)    { sp(c).edit().putString("name", n).apply(); }
    public static boolean tutorialDone(Context c)      { return sp(c).getBoolean("tutorialDone", false); }
    public static void setTutorialDone(Context c)      { sp(c).edit().putBoolean("tutorialDone", true).apply(); }
}
