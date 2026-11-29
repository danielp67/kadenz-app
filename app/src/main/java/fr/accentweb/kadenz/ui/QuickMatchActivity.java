package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.online.OnlineApi;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.Profile;

import java.util.Map;

/**
 * Partie rapide classée : le serveur forme les groupes par niveau proche, la fourchette s'élargit avec l'attente.
 * On "pingue" le serveur toutes les ~2,5 s : c'est à la fois notre signe de présence et notre tentative de match.
 * Jamais de bot ici : en l'absence de joueurs, on attend (ou on annule).
 */
public class QuickMatchActivity extends AppCompatActivity {
    private static final long POLL_MS = 2500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView statusText, timerText, detailText;
    private boolean inFlight, matched, finishing;
    private long startedAt;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quick_match);
        Fonts.apply(findViewById(android.R.id.content));

        statusText = findViewById(R.id.tvSearching);
        timerText = findViewById(R.id.tvTimer);
        detailText = findViewById(R.id.tvDetail);
        findViewById(R.id.btnCancel).setOnClickListener(v -> cancel());
        // Android 16 (targetSdk 36) n'appelle plus onBackPressed() : il faut passer par le dispatcher
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { cancel(); }
        });
        startedAt = System.currentTimeMillis();

        OnlineSession.ensure(this, Prefs.name(this), new OnlineSession.Callback() {
            @Override public void onReady(String uid, Profile profile) { poll(); tick(); }
            @Override public void onError(String message) { statusText.setText(Ui.errorText(QuickMatchActivity.this, message)); statusText.setTextColor(Palette.CORAL); }
        });
    }

    private void tick() {
        if (matched || finishing) return;
        long s = (System.currentTimeMillis() - startedAt) / 1000;
        timerText.setText(String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60));
        handler.postDelayed(this::tick, 500);
    }

    private void poll() {
        if (matched || finishing || inFlight) return;
        inFlight = true;
        OnlineApi.quickMatch(new OnlineApi.Callback<Map<String, Object>>() {
            @Override public void onSuccess(Map<String, Object> r) {
                inFlight = false;
                if (finishing) return;
                if ("MATCHED".equals(r.get("status"))) {
                    matched = true;
                    String code = (String) r.get("code");
                    statusText.setText(R.string.match_found);
                    OnlineApi.cancelQuickMatch(null);          // libère l'assignation côté serveur
                    Intent i = new Intent(QuickMatchActivity.this, GameActivity.class);
                    i.putExtra(GameActivity.EXTRA_ONLINE_CODE, code);
                    startActivity(i);
                    finish();
                    return;
                }

                if ("TIMEOUT".equals(r.get("status"))) {
                    finishing = true;
                    statusText.setText(R.string.match_not_found);
                    detailText.setText(R.string.match_try_later);
                    return;
                }

                Object w = r.get("window");
                detailText.setText(getString(R.string.search_detail, w instanceof Number ? ((Number) w).intValue() : 100));
                handler.postDelayed(QuickMatchActivity.this::poll, POLL_MS);
            }
            @Override public void onError(String message, String code) {
                inFlight = false;
                detailText.setText(Ui.errorText(QuickMatchActivity.this, message));   // coupure réseau passagère : on réessaie
                handler.postDelayed(QuickMatchActivity.this::poll, POLL_MS + 1500);
            }
        });
    }

    private void cancel() {
        finishing = true;
        OnlineApi.cancelQuickMatch(null);
        finish();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (!matched && !finishing) OnlineApi.cancelQuickMatch(null);
    }
}
