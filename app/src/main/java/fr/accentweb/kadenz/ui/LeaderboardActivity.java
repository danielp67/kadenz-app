package fr.accentweb.kadenz.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.Firebases;
import fr.accentweb.kadenz.online.Leagues;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.Profile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Classement de la saison en cours : les 50 meilleurs. */
public class LeaderboardActivity extends AppCompatActivity {

    private LinearLayout list;
    private TextView statusText, seasonText;
    private Profile currentProfile;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_leaderboard);
        Fonts.apply(findViewById(android.R.id.content));

        list = findViewById(R.id.list);
        statusText = findViewById(R.id.tvStatus);
        seasonText = findViewById(R.id.tvSeason);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        statusText.setText(R.string.connecting);
        OnlineSession.ensure(this, Prefs.name(this).isEmpty() ? null : Prefs.name(this), new OnlineSession.Callback() {
            @Override public void onReady(String uid, Profile profile) {
                currentProfile = profile;
                updateSeasonLabel();
                load(uid, profile.season);
            }

            @Override public void onError(String message) {
                statusText.setText(Ui.errorText(LeaderboardActivity.this, message));
                statusText.setTextColor(Palette.CORAL);
            }
        });
    }

    private void updateSeasonLabel() {
        if (currentProfile == null) return;

        int days = currentProfile.seasonDaysRemaining(System.currentTimeMillis());
        String label = getString(R.string.season_fmt, currentProfile.season);
        if (days >= 0) {
            label += "  ·  " + getResources().getQuantityString(
                    R.plurals.season_days_remaining, days, days);
        }
        seasonText.setText(label);
    }

    @Override protected void onResume() {
        super.onResume();
        if (currentProfile != null) {
            updateSeasonLabel();
            seasonText.postDelayed(seasonTicker, 60_000L);
        }
    }

    private final Runnable seasonTicker = new Runnable() {
        @Override public void run() {
            if (isFinishing() || isDestroyed()) return;
            updateSeasonLabel();
            seasonText.postDelayed(this, 60_000L);
        }
    };

    @Override protected void onPause() {
        seasonText.removeCallbacks(seasonTicker);
        super.onPause();
    }

    private void load(final String myUid, String season) {
        updateSeasonLabel();
        Firebases.database().getReference("leaderboard").child(season)
                .orderByChild("rating").limitToLast(50).get()
                .addOnSuccessListener(snap -> show(snap, myUid))
                .addOnFailureListener(e -> {
                    statusText.setText(R.string.connection_lost);
                    statusText.setTextColor(Palette.CORAL);
                });
    }

    private void show(DataSnapshot snap, String myUid) {
        final class Row { String uid, name; long rating; }
        List<Row> rows = new ArrayList<>();
        for (DataSnapshot c : snap.getChildren()) {
            Row r = new Row();
            r.uid = c.getKey();
            Object n = c.child("name").getValue(), v = c.child("rating").getValue();
            r.name = n instanceof String ? (String) n : "?";
            r.rating = v instanceof Number ? ((Number) v).longValue() : 0;
            rows.add(r);
        }
        Collections.sort(rows, (a, b) -> Long.compare(b.rating, a.rating));

        list.removeAllViews();
        statusText.setText(rows.isEmpty() ? getString(R.string.leaderboard_empty) : "");
        statusText.setTextColor(Palette.TEXT_DIM);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            View row = inflater.inflate(R.layout.item_leader, list, false);
            ((TextView) row.findViewById(R.id.tvRank)).setText(String.valueOf(i + 1));
            ((AvatarView) row.findViewById(R.id.avatar)).set(r.name, Palette.AVATARS[i % Palette.AVATARS.length]);
            TextView name = row.findViewById(R.id.tvName);
            name.setText(r.name);
            boolean me = r.uid != null && r.uid.equals(myUid);
            name.setTextColor(me ? Palette.TEAL : Palette.TEXT);
            ((TextView) row.findViewById(R.id.tvRating)).setText(String.valueOf(r.rating));
            ((ImageView) row.findViewById(R.id.ivLeague)).setImageResource(ProfileActivity.leagueDrawable(leagueOf(r.rating)));
            if (me) row.setBackgroundColor(Palette.SURFACE_2);
            Fonts.apply(row);
            list.addView(row);
        }
    }

    static String leagueOf(long rating) { return Leagues.idOf(rating); }
}
