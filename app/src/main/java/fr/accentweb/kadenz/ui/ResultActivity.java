package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;

import java.util.Locale;

/** Fin de partie (DA : VICTOIRE ! + classement). Les résultats contre IA sont toujours indiqués "non classés". */
public class ResultActivity extends AppCompatActivity {
    public static final String EXTRA_NAMES = "names";
    public static final String EXTRA_REMAINING = "remaining";
    public static final String EXTRA_BOTS = "bots";
    public static final String EXTRA_FINISHED = "finished";
    public static final String EXTRA_MINE = "mine";
    public static final String EXTRA_WON = "won";
    public static final String EXTRA_TIMED_OUT = "timedOut";
    public static final String EXTRA_DURATION = "duration";

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        Intent in = getIntent();
        String[] names = in.getStringArrayExtra(EXTRA_NAMES);
        int[] remaining = in.getIntArrayExtra(EXTRA_REMAINING);
        boolean[] bots = in.getBooleanArrayExtra(EXTRA_BOTS);
        boolean[] finished = in.getBooleanArrayExtra(EXTRA_FINISHED);
        boolean[] mine = in.getBooleanArrayExtra(EXTRA_MINE);
        boolean won = in.getBooleanExtra(EXTRA_WON, false);
        boolean timedOut = in.getBooleanExtra(EXTRA_TIMED_OUT, false);
        long duration = in.getLongExtra(EXTRA_DURATION, 0);
        if (names == null || remaining == null || bots == null || finished == null || mine == null) { finish(); return; }

        TextView title = findViewById(R.id.tvResultTitle);
        TextView subtitle = findViewById(R.id.tvResultSubtitle);
        title.setText(won ? R.string.victory : R.string.round_over);
        title.setTextColor(won ? Palette.GOLD : Palette.TEXT);
        if (won) subtitle.setText(R.string.victory_subtitle);
        else if (timedOut) subtitle.setText(R.string.timeout_subtitle);
        else subtitle.setText(getString(R.string.someone_first, names[0]));

        long sec = duration / 1000;
        ((TextView) findViewById(R.id.tvDuration)).setText(
                String.format(Locale.FRANCE, getString(R.string.duration_fmt), sec / 60, sec % 60));

        LinearLayout list = findViewById(R.id.rankingList);
        float dp = getResources().getDisplayMetrics().density;
        for (int i = 0; i < names.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding((int) (12 * dp), (int) (10 * dp), (int) (12 * dp), (int) (10 * dp));
            if (mine[i]) row.setBackgroundColor(Palette.SURFACE_2);

            row.addView(cell(String.valueOf(i + 1), 32, Palette.TEXT_DIM, false, dp, 0));
            String label = names[i] + (bots[i] ? "  (IA)" : "");
            row.addView(cell(label, 0, mine[i] ? Palette.TEAL : Palette.TEXT, mine[i], dp, 1));
            int rem = finished[i] ? 0 : remaining[i];
            row.addView(cell(rem + (rem > 1 ? " cartes" : " carte"), 0, Palette.TEXT_DIM, false, dp, 0));
            list.addView(row);
        }

        findViewById(R.id.btnReplay).setOnClickListener(v -> {
            startActivity(new Intent(this, GameActivity.class));
            finish();
        });
        findViewById(R.id.btnMenu).setOnClickListener(v -> {
            Intent home = new Intent(this, MainActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(home);
            finish();
        });
    }

    private TextView cell(String text, int widthDp, int color, boolean bold, float dp, float weight) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(15);
        t.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        int w = widthDp > 0 ? (int) (widthDp * dp) : (weight > 0 ? 0 : LinearLayout.LayoutParams.WRAP_CONTENT);
        t.setLayoutParams(new LinearLayout.LayoutParams(w, LinearLayout.LayoutParams.WRAP_CONTENT, weight));
        return t;
    }
}
