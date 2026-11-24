package fr.accentweb.kadenz.ui;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.Profile;

/** Profil : pseudo (modifiable), niveau et XP, ligue et classement, statistiques. */
public class ProfileActivity extends AppCompatActivity {

    private AvatarView avatar;
    private TextView nameText, levelText, xpText, leagueText, ratingText, gamesText, winsText, coinsText, statusText;
    private ImageView leagueBadge;
    private android.view.View xpFill, xpTrack;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        Fonts.apply(findViewById(android.R.id.content));

        avatar = findViewById(R.id.avatar);
        nameText = findViewById(R.id.tvName);
        levelText = findViewById(R.id.tvLevel);
        xpText = findViewById(R.id.tvXp);
        leagueText = findViewById(R.id.tvLeague);
        ratingText = findViewById(R.id.tvRating);
        gamesText = findViewById(R.id.tvGames);
        winsText = findViewById(R.id.tvWins);
        coinsText = findViewById(R.id.tvCoins);
        statusText = findViewById(R.id.tvStatus);
        leagueBadge = findViewById(R.id.ivLeague);
        xpFill = findViewById(R.id.xpFill);
        xpTrack = findViewById(R.id.xpTrack);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnEditName).setOnClickListener(v ->
                Ui.promptName(this, Prefs.name(this), name -> { Prefs.setName(this, name); load(name); }));

        nameText.setText(Prefs.name(this));
        avatar.set(Prefs.name(this), Palette.TEAL);
        load(Prefs.name(this));
    }

    private void load(String name) {
        statusText.setText(R.string.connecting);
        OnlineSession.ensure(this, name.isEmpty() ? null : name, new OnlineSession.Callback() {
            @Override public void onReady(String uid, Profile p) { show(p); }
            @Override public void onError(String message) { statusText.setText(message); statusText.setTextColor(Palette.CORAL); }
        });
    }

    private void show(final Profile p) {
        statusText.setText("");
        Prefs.setName(this, p.name);
        nameText.setText(p.name);
        avatar.set(p.name, Palette.TEAL);
        levelText.setText(getString(R.string.level_fmt, p.level));
        xpText.setText(getString(R.string.xp_fmt, p.xp));
        leagueText.setText(leagueName(p.league));
        leagueBadge.setImageResource(leagueDrawable(p.league));
        ratingText.setText(getString(R.string.rating_fmt, p.rating));
        gamesText.setText(String.valueOf(p.games));
        winsText.setText(String.valueOf(p.wins));
        coinsText.setText(String.valueOf(p.coins));
        xpTrack.post(() -> {
            android.view.ViewGroup.LayoutParams lp = xpFill.getLayoutParams();
            lp.width = Math.max(1, (int) (xpTrack.getWidth() * p.levelProgress()));
            xpFill.setLayoutParams(lp);
        });
    }

    static int leagueDrawable(String league) {
        switch (league) {
            case "ARGENT":  return R.drawable.league_argent;
            case "OR":      return R.drawable.league_or;
            case "PLATINE": return R.drawable.league_platine;
            case "DIAMANT": return R.drawable.league_diamant;
            default:        return R.drawable.league_bronze;
        }
    }

    String leagueName(String league) {
        switch (league) {
            case "ARGENT":  return getString(R.string.league_argent);
            case "OR":      return getString(R.string.league_or);
            case "PLATINE": return getString(R.string.league_platine);
            case "DIAMANT": return getString(R.string.league_diamant);
            default:        return getString(R.string.league_bronze);
        }
    }
}
