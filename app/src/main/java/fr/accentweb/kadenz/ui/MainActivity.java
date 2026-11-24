package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.BuildConfig;
import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.Firebases;
import fr.accentweb.kadenz.online.OnlineSession;

/** Écran d'accueil (DA) : JOUER / PARTIE PRIVÉE / ENTRAÎNEMENT, et en bas profil, classement, réglages. */
public class MainActivity extends AppCompatActivity {

    private static boolean tutorialOffered;     // on ne le propose qu'une fois par lancement de l'app

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Fonts.apply(findViewById(android.R.id.content));

        findViewById(R.id.btnPlay).setOnClickListener(v -> requireOnline(QuickMatchActivity.class));
        findViewById(R.id.btnPrivate).setOnClickListener(v -> requireOnline(PrivateRoomActivity.class));
        findViewById(R.id.btnTraining).setOnClickListener(v -> startActivity(new Intent(this, GameActivity.class)));
        findViewById(R.id.btnProfile).setOnClickListener(v -> requireOnline(ProfileActivity.class));
        findViewById(R.id.btnStats).setOnClickListener(v -> requireOnline(LeaderboardActivity.class));
        findViewById(R.id.btnSettings).setOnClickListener(v -> showSettings());
    }

    @Override protected void onResume() {
        super.onResume();
        if (!Prefs.tutorialDone(this) && !tutorialOffered) {
            tutorialOffered = true;
            new AlertDialog.Builder(this)
                    .setTitle(R.string.tuto_offer_title)
                    .setMessage(R.string.tuto_offer_message)
                    .setPositiveButton(R.string.tuto_offer_yes, (d, w) -> startActivity(new Intent(this, TutorialActivity.class)))
                    .setNegativeButton(R.string.later, null)
                    .show();
        }
    }

    /** Les modes en ligne exigent Firebase et un pseudo ; sinon on l'explique au lieu de planter. */
    private void requireOnline(final Class<?> target) {
        if (!Firebases.isConfigured(this)) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.online_unavailable_title)
                    .setMessage(OnlineSession.NOT_CONFIGURED)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        if (Prefs.name(this).isEmpty()) {
            Ui.promptName(this, "", name -> {
                Prefs.setName(this, name);
                startActivity(new Intent(this, target));
            });
        } else {
            startActivity(new Intent(this, target));
        }
    }

    private void showSettings() {
        String[] items = {getString(R.string.settings_tutorial), getString(R.string.settings_name), getString(R.string.settings_about)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings)
                .setItems(items, (d, which) -> {
                    if (which == 0) startActivity(new Intent(this, TutorialActivity.class));
                    else if (which == 1) Ui.promptName(this, Prefs.name(this), name -> Prefs.setName(this, name));
                    else showAbout();
                })
                .show();
    }

    private void showAbout() {
        String online = Firebases.isConfigured(this) ? getString(R.string.online_on) : getString(R.string.online_off);
        new AlertDialog.Builder(this)
                .setTitle(R.string.app_name)
                .setMessage(getString(R.string.about_message, BuildConfig.VERSION_NAME, online))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
