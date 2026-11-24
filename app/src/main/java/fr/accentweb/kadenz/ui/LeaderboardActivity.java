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
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.Profile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Classement de la saison en cours : les 50 meilleurs, classés par niveau (Glicko-2, calculé par le serveur). */
public class LeaderboardActivity extends AppCompatActivity {

    private LinearLayout list;
    private TextView statusText, seasonText;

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
            @Override public void onReady(String uid, Profile profile) { load(uid, profile.season); }
            @Override public void onError(String message) { statusText.setText(message); statusText.setTextColor(Palette.CORAL); }
        });
    }

    private void load(final String myUid, String season) {
        seasonText.setText(getString(R.string.season_fmt, season));
        Firebases.database().getReference("leaderboard").child(season)
                .orderByChild("rating").limitToLast(50).get()
                .addOnSuccessListener(snap -> show(snap, myUid))
                .addOnFailureListener(e -> { statusText.setText(R.string.connection_lost); statusText.setTextColor(Palette.CORAL); });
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

    /** Mêmes seuils que le serveur (kadenz-back/functions/src/config.js, LEAGUES). */
    static String leagueOf(long rating) {
        if (rating < 1100) return "BRONZE";
        if (rating < 1250) return "ARGENT";
        if (rating < 1400) return "OR";
        if (rating < 1550) return "PLATINE";
        return "DIAMANT";
    }
}
