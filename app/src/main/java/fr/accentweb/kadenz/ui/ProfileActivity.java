package fr.accentweb.kadenz.ui;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.ErrorKeys;
import fr.accentweb.kadenz.online.Firebases;
import fr.accentweb.kadenz.online.Leagues;
import fr.accentweb.kadenz.online.OnlineApi;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.Profile;

import java.util.Map;

/**
 * Profil : pseudo, niveau, ligue, statistiques, LANGUE du jeu, règles, et suppression du compte.
 * Fonctionne aussi sans connexion (langue, pseudo local, suppression des données du téléphone).
 */
public class ProfileActivity extends AppCompatActivity {

    private AvatarView avatar;
    private TextView nameText, levelText, xpText, leagueText, ratingText,
            gamesText, winsText, coinsText, statusText, languageValue,
            quotaText, quotaCount;

    private ImageView leagueBadge;

    private View xpFill, xpTrack, quotaFill, quotaTrack, deleteButton;
    private boolean busy;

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
        languageValue = findViewById(R.id.tvLanguageValue);
        leagueBadge = findViewById(R.id.ivLeague);
        xpFill = findViewById(R.id.xpFill);
        xpTrack = findViewById(R.id.xpTrack);
        deleteButton = findViewById(R.id.btnDelete);
        quotaText = findViewById(R.id.tvOnlineQuota);
        quotaCount = findViewById(R.id.tvOnlineQuotaCount);
        quotaFill = findViewById(R.id.quotaFill);
        quotaTrack = findViewById(R.id.quotaTrack);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnEditName).setOnClickListener(v ->
                Ui.promptName(this, Prefs.name(this), name -> { Prefs.setName(this, name); nameText.setText(name); avatar.set(name, Palette.TEAL); load(name); }));
        findViewById(R.id.rowLanguage).setOnClickListener(v -> LanguageUi.showDialog(this, false, null));
        findViewById(R.id.btnRules).setOnClickListener(v -> startActivity(new Intent(this, RulesActivity.class)));
        deleteButton.setOnClickListener(v -> confirmDelete());

        languageValue.setText(LanguageUi.currentName(this));
        nameText.setText(Prefs.name(this));
        avatar.set(Prefs.name(this), Palette.TEAL);
        leagueText.setText(leagueName("BRONZE"));
        ratingText.setText(getString(R.string.rating_fmt, 1000));
        levelText.setText(getString(R.string.level_fmt, 1));
        xpText.setText(getString(R.string.xp_fmt, 0));
        load(Prefs.name(this));
    }

    private void load(String name) {
        if (!Firebases.isConfigured(this)) {                  // hors ligne : on reste utilisable, sans statistiques
            statusText.setText(Ui.errorText(this, ErrorKeys.NOT_CONFIGURED));
            return;
        }
        statusText.setTextColor(Palette.TEXT_DIM);
        statusText.setText(R.string.connecting);
        OnlineSession.ensure(this, name.isEmpty() ? null : name, new OnlineSession.Callback() {
            @Override public void onReady(String uid, Profile p) { show(p); }
            @Override public void onError(String message) {
                statusText.setText(Ui.errorText(ProfileActivity.this, message));
                statusText.setTextColor(Palette.CORAL);
            }
        });
    }

    private void loadOnlineQuota() {
        if (!Firebases.isConfigured(this) || OnlineSession.uid() == null) {
            quotaText.setVisibility(View.GONE);
            quotaCount.setVisibility(View.GONE);
            quotaTrack.setVisibility(View.GONE);
            return;
        }

        quotaText.setVisibility(View.VISIBLE);
        quotaCount.setVisibility(View.VISIBLE);
        quotaTrack.setVisibility(View.VISIBLE);

        quotaCount.setText("...");
        quotaText.setText(R.string.connecting);

        OnlineApi.getOnlineQuota(new OnlineApi.Callback<Map<String, Object>>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                int remaining = ((Number) data.get("remaining")).intValue();
                int limit = ((Number) data.get("limit")).intValue();

                quotaCount.setText(remaining + " / " + limit);

                quotaText.setText(getString(
                        R.string.online_games_remaining,
                        remaining,
                        limit
                ));

                // La barre représente les parties restantes
                quotaTrack.post(() -> {
                    int trackWidth = quotaTrack.getWidth();

                    if (trackWidth <= 0) return;

                    float ratio = limit > 0
                            ? Math.max(0f, Math.min(1f, remaining / (float) limit))
                            : 0f;

                    ViewGroup.LayoutParams params = quotaFill.getLayoutParams();
                    params.width = Math.round(trackWidth * ratio);
                    quotaFill.setLayoutParams(params);
                });
            }

            @Override
            public void onError(String message, String code) {
                quotaText.setVisibility(View.GONE);
                quotaCount.setVisibility(View.GONE);
                quotaTrack.setVisibility(View.GONE);
            }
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
        loadOnlineQuota();
    }

    // ------------------------------------------------------------------ suppression du compte

    private void confirmDelete() {
        if (busy) return;
        KDialog.with(this)
                .title(R.string.delete_title)
                .message(R.string.delete_message)
                .danger(true)
                .negative(R.string.cancel, null)
                .positive(R.string.delete_confirm, this::doDelete)
                .show();
    }

    private void doDelete() {
        boolean online = Firebases.isConfigured(this) && OnlineSession.uid() != null;
        if (!online) { finishDeletion(); return; }               // aucun compte en ligne : on efface seulement le téléphone
        busy = true;
        deleteButton.setEnabled(false);
        statusText.setTextColor(Palette.TEXT_DIM);
        statusText.setText(R.string.delete_working);
        OnlineApi.deleteAccount(new OnlineApi.Callback<Boolean>() {
            @Override public void onSuccess(Boolean v) {
                Firebases.auth().signOut();
                finishDeletion();
            }
            @Override public void onError(String message, String code) {
                busy = false;
                deleteButton.setEnabled(true);
                statusText.setTextColor(Palette.CORAL);
                statusText.setText(Ui.errorText(ProfileActivity.this, message));   // rien n'est perdu côté téléphone : on peut réessayer
            }
        });
    }

    /** Côté serveur c'est fait : on remet le téléphone à zéro, puis l'app se ferme. */
    private void finishDeletion() {
        KDialog.with(this)
                .title(R.string.delete_done_title)
                .message(R.string.delete_done_message)
                .cancelable(false)
                .positive(R.string.ok, this::wipeLocalData)
                .show();
    }

    private void wipeLocalData() {
        Prefs.clearAll(this);
        LanguageUi.apply("");                                    // retour à la langue du système
        boolean cleared = false;
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            cleared = am != null && am.clearApplicationUserData();   // efface tout (préférences, caches Firebase) et ferme l'app
        } catch (RuntimeException ignored) { /* repli ci-dessous */ }
        if (!cleared) {
            Intent home = new Intent(this, MainActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(home);
        }
    }

    // ------------------------------------------------------------------ ligues

    static int leagueDrawable(String league) {
        switch (Leagues.indexOfId(league)) {
            case 1:  return R.drawable.league_argent;
            case 2:  return R.drawable.league_or;
            case 3:  return R.drawable.league_platine;
            case 4:  return R.drawable.league_diamant;
            default: return R.drawable.league_bronze;
        }
    }

    String leagueName(String league) {
        switch (Leagues.indexOfId(league)) {
            case 1:  return getString(R.string.league_argent);
            case 2:  return getString(R.string.league_or);
            case 3:  return getString(R.string.league_platine);
            case 4:  return getString(R.string.league_diamant);
            default: return getString(R.string.league_bronze);
        }
    }
}
