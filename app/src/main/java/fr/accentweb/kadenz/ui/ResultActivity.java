package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;

import java.util.Locale;

/** Fin de partie (DA) : médaillon, VICTOIRE !, classement et récompenses. Un résultat contre IA est toujours "non classé". */
public class ResultActivity extends AppCompatActivity {
    public static final String EXTRA_NAMES = "names";
    public static final String EXTRA_REMAINING = "remaining";
    public static final String EXTRA_BOTS = "bots";
    public static final String EXTRA_FINISHED = "finished";
    public static final String EXTRA_MINE = "mine";
    public static final String EXTRA_DELTAS = "deltas";
    public static final String EXTRA_XP = "xp";
    public static final String EXTRA_COINS = "coins";
    public static final String EXTRA_WON = "won";
    public static final String EXTRA_RANKED = "ranked";
    public static final String EXTRA_ONLINE = "online";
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
        int[] deltas = in.getIntArrayExtra(EXTRA_DELTAS);
        int[] xp = in.getIntArrayExtra(EXTRA_XP);
        int[] coins = in.getIntArrayExtra(EXTRA_COINS);
        boolean won = in.getBooleanExtra(EXTRA_WON, false);
        boolean ranked = in.getBooleanExtra(EXTRA_RANKED, false);
        boolean online = in.getBooleanExtra(EXTRA_ONLINE, false);
        boolean timedOut = in.getBooleanExtra(EXTRA_TIMED_OUT, false);
        long duration = in.getLongExtra(EXTRA_DURATION, 0);
        if (names == null || remaining == null || bots == null || finished == null || mine == null
                || deltas == null || xp == null || coins == null) { finish(); return; }

        int myRank = 0;
        for (int i = 0; i < mine.length; i++) if (mine[i]) myRank = i;

        String[] placeTitles = getResources().getStringArray(R.array.place_titles);    // 4 joueurs maximum : une phrase par place, bien traduite
        String[] placeBadges = getResources().getStringArray(R.array.place_badges);
        int placeIdx = Math.min(myRank, placeTitles.length - 1);
        ((VictoryBadgeView) findViewById(R.id.badge)).setState(won, placeBadges[placeIdx]);
        TextView title = findViewById(R.id.tvResultTitle);
        TextView subtitle = findViewById(R.id.tvResultSubtitle);
        title.setText(won ? getString(R.string.victory) : placeTitles[placeIdx]);
        title.setTextColor(won ? Palette.GOLD : Palette.TEXT);
        if (won) subtitle.setText(R.string.victory_subtitle);
        else if (timedOut) subtitle.setText(R.string.timeout_subtitle);
        else subtitle.setText(getString(R.string.someone_first, names[0]));

        long sec = duration / 1000;
        ((TextView) findViewById(R.id.tvDuration)).setText(
                String.format(Locale.ROOT, getString(R.string.duration_fmt), sec / 60, sec % 60));

        LinearLayout list = findViewById(R.id.rankingList);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < names.length; i++) {
            View row = inflater.inflate(R.layout.item_result_row, list, false);
            ((TextView) row.findViewById(R.id.tvRank)).setText(String.valueOf(i + 1));
            ((AvatarView) row.findViewById(R.id.avatar)).set(names[i], Palette.AVATARS[i % Palette.AVATARS.length]);
            TextView name = row.findViewById(R.id.tvName);
            name.setText(names[i] + (bots[i] ? "  " + getString(R.string.bot_tag) : ""));
            name.setTextColor(mine[i] ? Palette.TEAL : Palette.TEXT);
            row.findViewById(R.id.ivCrown).setVisibility(i == 0 && finished[i] ? View.VISIBLE : View.GONE);
            int rem = finished[i] ? 0 : remaining[i];
            ((TextView) row.findViewById(R.id.tvRemaining)).setText(
                    getResources().getQuantityString(R.plurals.cards_count, rem, rem));
            if (mine[i]) row.setBackgroundColor(Palette.SURFACE_2);
            Fonts.apply(row);
            list.addView(row);
        }

        TextView rewards = findViewById(R.id.tvRewards);
        if (!online) {
            rewards.setText(R.string.rewards_training);
        } else {
            String s = (xp[myRank] > 0 || coins[myRank] > 0)
                    ? getString(R.string.rewards_online, xp[myRank], coins[myRank]) : getString(R.string.rewards_none);
            if (ranked) s = getString(R.string.rewards_ranked, deltas[myRank] > 0 ? "+" + deltas[myRank] : String.valueOf(deltas[myRank])) + "  ·  " + s;
            else s = s + "\n" + getString(R.string.rewards_unranked);
            rewards.setText(s);
        }

        findViewById(R.id.btnContinue).setOnClickListener(v -> {
            Intent home = new Intent(this, MainActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(home);
            finish();
        });
        View replay = findViewById(R.id.btnReplay);
        replay.setVisibility(online ? View.GONE : View.VISIBLE);
        replay.setOnClickListener(v -> { startActivity(new Intent(this, GameActivity.class)); finish(); });

        Fonts.apply(findViewById(android.R.id.content));
    }
}
