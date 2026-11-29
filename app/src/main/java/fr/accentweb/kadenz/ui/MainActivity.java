package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import java.util.Map;

import fr.accentweb.kadenz.online.OnlineApi;
import fr.accentweb.kadenz.BuildConfig;
import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.AppUpdateManager;
import fr.accentweb.kadenz.online.Firebases;
import fr.accentweb.kadenz.session.Difficulty;

/**
 * Écran d'accueil (DA). Au tout premier lancement : choix de la langue, puis proposition du tutoriel.
 * Entraînement : choix du niveau des adversaires IA.
 */
public class MainActivity extends AppCompatActivity {

    private static boolean languagePrompted, tutorialOffered;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView quotaWarning;
    private boolean updateCheckInProgress = false;
    private boolean startupPromptsHandled = false;
    private boolean updateCheckFinished = false;
    private int updateCheckGeneration = 0;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Fonts.apply(findViewById(android.R.id.content));

        findViewById(R.id.btnPlay).setOnClickListener(v ->
                checkQuotaAndOpen(QuickMatchActivity.class));

        findViewById(R.id.btnPrivate).setOnClickListener(v ->
                checkQuotaAndOpen(PrivateRoomActivity.class));
        findViewById(R.id.btnTraining).setOnClickListener(v -> chooseDifficulty());
        findViewById(R.id.btnProfile).setOnClickListener(v -> startActivity(new Intent(this, ProfileActivity.class)));
        findViewById(R.id.btnStats).setOnClickListener(v -> requireOnline(LeaderboardActivity.class));
        findViewById(R.id.btnSettings).setOnClickListener(v -> showSettings());
        quotaWarning = findViewById(R.id.tvQuotaWarning);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (startupPromptsHandled) return;

        if (updateCheckFinished) {
            continueStartupIfResumed();
            return;
        }

        if (updateCheckInProgress) return;

        updateCheckInProgress = true;
        final int generation = ++updateCheckGeneration;

        AppUpdateManager.check(this, () -> {
            if (generation != updateCheckGeneration) return;

            updateCheckInProgress = false;
            updateCheckFinished = true;

            continueStartupIfResumed();
        });
    }

    private void continueStartupIfResumed() {
        if (!updateCheckFinished
                || startupPromptsHandled
                || isFinishing()
                || isDestroyed()
                || !getLifecycle().getCurrentState()
                .isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
            return;
        }

        updateCheckFinished = false;
        startupPromptsHandled = true;
        continueStartup();
    }
    private void continueStartup() {
        if (!Prefs.languageChosen(this)) {
            if (!languagePrompted) {
                languagePrompted = true;
                LanguageUi.showDialog(this, true,
                        () -> handler.postDelayed(this::offerTutorial, 400));
            }
            return;
        }

        offerTutorial();
    }
    private void offerTutorial() {
        if (isFinishing() || isDestroyed() || Prefs.tutorialDone(this) || tutorialOffered) return;
        tutorialOffered = true;
        KDialog.with(this)
                .title(R.string.tuto_offer_title)
                .message(R.string.tuto_offer_message)
                .positive(R.string.tuto_offer_yes, () -> startActivity(new Intent(this, TutorialActivity.class)))
                .negative(R.string.later, null)
                .show();
    }

    private void checkQuotaAndOpen(Class<?> target) {
        quotaWarning.setVisibility(View.GONE);

        if (!Firebases.isConfigured(this)) {
            requireOnline(target);
            return;
        }

        OnlineApi.getOnlineQuota(new OnlineApi.Callback<Map<String, Object>>() {
            @Override
            public void onSuccess(Map<String, Object> data) {
                int remaining = ((Number) data.get("remaining")).intValue();

                if (remaining <= 0) {
                    quotaWarning.setText(R.string.daily_limit_reached);
                    quotaWarning.setVisibility(View.VISIBLE);
                    return;
                }

                requireOnline(target);
            }

            @Override
            public void onError(String message, String code) {
                // En cas d'erreur réseau, on laisse le backend décider.
                requireOnline(target);
            }
        });
    }
    /** Les modes en ligne exigent Firebase et un pseudo ; sinon on l'explique au lieu de planter. */
    private void requireOnline(final Class<?> target) {
        if (!Firebases.isConfigured(this)) {
            KDialog.with(this).title(R.string.online_unavailable_title).message(R.string.err_not_configured).show();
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

    /** Niveau des adversaires IA : on laisse le joueur choisir et on retient son choix. */
    private void chooseDifficulty() {
        CharSequence[] names = {getString(R.string.diff_easy), getString(R.string.diff_normal), getString(R.string.diff_hard), getString(R.string.diff_expert)};
        CharSequence[] details = {getString(R.string.diff_easy_desc), getString(R.string.diff_normal_desc), getString(R.string.diff_hard_desc), getString(R.string.diff_expert_desc)};
        KDialog.with(this)
                .title(R.string.training_level_title)
                .items(names, details, Prefs.difficulty(this), index -> {
                    Prefs.setDifficulty(this, Math.min(index, Difficulty.values().length - 1));
                    Intent i = new Intent(this, GameActivity.class);
                    i.putExtra(GameActivity.EXTRA_DIFFICULTY, index);
                    startActivity(i);
                })
                .negative(R.string.cancel, null)
                .show();
    }

    private void showSettings() {
        CharSequence[] items = {"🎓 " +getString(R.string.settings_tutorial), "📖 " + getString(R.string.settings_rules), "🌐 " + getString(R.string.settings_language),
                "\uD83D\uDC64 " + getString(R.string.settings_name), "ℹ\uFE0F " + getString(R.string.settings_about)};
        KDialog.with(this)
                .title(R.string.settings)
                .items(items, null, -1, which -> {
                    if (which == 0) startActivity(new Intent(this, TutorialActivity.class));
                    else if (which == 1) startActivity(new Intent(this, RulesActivity.class));
                    else if (which == 2) LanguageUi.showDialog(this, false, null);
                    else if (which == 3) Ui.promptName(this, Prefs.name(this), name -> Prefs.setName(this, name));
                    else showAbout();
                })
                .negative(R.string.cancel, null)
                .show();
    }

    private void showAbout() {
        String online = Firebases.isConfigured(this) ? getString(R.string.online_on) : getString(R.string.online_off);
        KDialog.with(this)
                .title(R.string.app_name)
                .message(getString(R.string.about_message, BuildConfig.VERSION_NAME, online))
                .positive(R.string.settings_rules, () -> startActivity(new Intent(this, RulesActivity.class)))
                .negative(R.string.ok, null)
                .show();
    }

    @Override
    protected void onPause() {
        if (!startupPromptsHandled) {
            updateCheckGeneration++;
            updateCheckInProgress = false;
            updateCheckFinished = false;
        }

        super.onPause();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }
}
