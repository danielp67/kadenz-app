package fr.accentweb.kadenz.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.Leagues;

/**
 * Règles du jeu et calcul des points, en toute transparence : comment se joue une manche, comment le classement est calculé
 * (Glicko-2, avec la formule complète et des exemples chiffrés issus du vrai code du serveur), ligues, récompenses, anti-triche.
 * Les textes sont dans les ressources (traduits) ; la formule et les exemples chiffrés sont les mêmes dans toutes les langues.
 */
public class RulesActivity extends AppCompatActivity {

    private static final String[] SECTIONS = {"goal", "board", "play", "combo", "end", "fair", "ranked", "leagues", "progress", "anti", "data"};

    private LinearLayout list;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rules);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        list = findViewById(R.id.rulesList);

        for (String id : SECTIONS) {
            addTitle(text("rules_" + id + "_title"));
            addBody(text("rules_" + id + "_text"));
            if (id.equals("ranked")) addRankedDetails();
            if (id.equals("leagues")) addLeagues();
        }
        Fonts.apply(findViewById(android.R.id.content));
    }

    private String text(String name) {
        int id = getResources().getIdentifier(name, "string", getPackageName());
        return id == 0 ? name : getString(id);
    }

    private void addRankedDetails() {
        addLabel(getString(R.string.rules_math_label));
        addMono(getString(R.string.rules_math));
        addLabel(getString(R.string.rules_examples_label));
        addBody("•  " + getString(R.string.rules_ex1));
        addBody("•  " + getString(R.string.rules_ex2));
        addBody("•  " + getString(R.string.rules_ex3));
        addMono(getString(R.string.rules_source));
    }

    /** Les seuils viennent de Leagues (identiques au serveur), les noms des ressources traduites. */
    private void addLeagues() {
        String[] names = {getString(R.string.league_bronze), getString(R.string.league_argent), getString(R.string.league_or),
                getString(R.string.league_platine), getString(R.string.league_diamant)};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append(names[i]).append("   ");
            sb.append(i < Leagues.LIMITS.length ? "< " + Leagues.LIMITS[i] : "\u2265 " + Leagues.LIMITS[Leagues.LIMITS.length - 1]);
        }
        addMono(sb.toString());
    }

    private void addTitle(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTag("bold");
        v.setTextColor(Palette.TEAL);
        v.setTextSize(17);
        v.setPadding(0, (int) Ui.dp(this, 22), 0, (int) Ui.dp(this, 6));
        list.addView(v);
    }

    private void addLabel(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTag("bold");
        v.setTextColor(Palette.GOLD);
        v.setTextSize(13);
        v.setPadding(0, (int) Ui.dp(this, 12), 0, (int) Ui.dp(this, 4));
        list.addView(v);
    }

    private void addBody(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTag("regular");
        v.setTextColor(Palette.TEXT);
        v.setTextSize(14);
        v.setLineSpacing(Ui.dp(this, 3), 1f);
        v.setPadding(0, 0, 0, (int) Ui.dp(this, 4));
        list.addView(v);
    }

    /** Bloc à chasse fixe (formules, tableaux) dans un encart, comme ceux du tutoriel. */
    private void addMono(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTypeface(Typeface.MONOSPACE);
        v.setTextColor(Palette.TEXT);
        v.setTextSize(12);
        v.setBackgroundResource(R.drawable.bg_panel);
        int pad = (int) Ui.dp(this, 14);
        v.setPadding(pad, pad, pad, pad);
        v.setHorizontallyScrolling(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) Ui.dp(this, 6);
        lp.bottomMargin = (int) Ui.dp(this, 6);
        v.setLayoutParams(lp);
        list.addView(v);
    }
}
