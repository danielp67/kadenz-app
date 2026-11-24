package fr.accentweb.kadenz.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import java.util.HashMap;
import java.util.Map;

/**
 * Polices de la DA : Poppins. Les fichiers ne sont pas fournis (licence OFL, à télécharger sur Google Fonts).
 * Déposez-les dans app/src/main/res/font/ sous ces noms et l'app les utilisera automatiquement, sans autre changement :
 *   poppins_regular.ttf  poppins_medium.ttf  poppins_bold.ttf  poppins_extrabold.ttf
 * Sans eux, des polices système proches sont utilisées.
 *
 * Dans les layouts, on choisit la graisse avec android:tag="black | bold | medium | regular", puis Fonts.apply(vue).
 */
public final class Fonts {
    private static final Map<String, Typeface> CACHE = new HashMap<>();
    private Fonts() {}

    public static Typeface get(Context c, String weight) {
        Typeface cached = CACHE.get(weight);
        if (cached != null) return cached;

        String res;
        switch (weight) {
            case "black":  res = "poppins_extrabold"; break;
            case "bold":   res = "poppins_bold"; break;
            case "medium": res = "poppins_medium"; break;
            default:       res = "poppins_regular";
        }
        Typeface tf = null;
        int id = c.getResources().getIdentifier(res, "font", c.getPackageName());
        if (id != 0) {
            try { tf = ResourcesCompat.getFont(c, id); } catch (Exception ignored) { /* police illisible : repli système */ }
        }
        if (tf == null) {
            switch (weight) {
                case "black":  tf = Typeface.create("sans-serif-black", Typeface.NORMAL); break;
                case "bold":   tf = Typeface.create("sans-serif-medium", Typeface.BOLD); break;
                case "medium": tf = Typeface.create("sans-serif-medium", Typeface.NORMAL); break;
                default:       tf = Typeface.create("sans-serif", Typeface.NORMAL);
            }
        }
        CACHE.put(weight, tf);
        return tf;
    }

    /** Applique la graisse indiquée par android:tag sur toute la hiérarchie. */
    public static void apply(View root) {
        if (root == null) return;
        if (root instanceof TextView && root.getTag() instanceof String) {
            String w = (String) root.getTag();
            if (w.equals("black") || w.equals("bold") || w.equals("medium") || w.equals("regular")) {
                TextView tv = (TextView) root;
                // on garde l'italique demandé dans le layout (compte à rebours, titre de victoire)
                int italic = tv.getTypeface() == null ? Typeface.NORMAL : (tv.getTypeface().getStyle() & Typeface.ITALIC);
                tv.setTypeface(get(root.getContext(), w), italic);
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) apply(g.getChildAt(i));
        }
    }
}
