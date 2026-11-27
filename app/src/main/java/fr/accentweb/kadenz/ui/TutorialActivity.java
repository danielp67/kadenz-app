package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.Move;
import fr.accentweb.kadenz.tutorial.TutorialScript;

/**
 * Tutoriel interactif : un petit plateau scénarisé où le joueur fait lui-même chaque geste, le coup attendu pulse en or.
 * Les autres coups sont refusés (la carte clignote en corail). Toute la progression est dans TutorialScript (testé).
 */
public class TutorialActivity extends AppCompatActivity implements BoardView.Listener {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final TutorialScript script = new TutorialScript();
    private BoardView board;
    private GaugeView gauge;
    private Button attackButton, nextButton;
    private TextView titleText, bodyText, stepText, tickerText;
    private AttackFxView fx;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tutorial);
        Fonts.apply(findViewById(android.R.id.content));

        board = findViewById(R.id.boardView);
        gauge = findViewById(R.id.gaugeView);
        attackButton = findViewById(R.id.btnAttack);
        nextButton = findViewById(R.id.btnNext);
        titleText = findViewById(R.id.tvCoachTitle);
        bodyText = findViewById(R.id.tvCoachText);
        stepText = findViewById(R.id.tvStep);
        tickerText = findViewById(R.id.tvTicker);
        fx = findViewById(R.id.attackFx);

        board.setEngine(script.engine());
        board.setListener(this);
        board.setInputEnabled(true);

        nextButton.setOnClickListener(v -> { script.onNext(); render(); });
        attackButton.setOnClickListener(v -> {
            if (script.onAttack()) {
                int[] f = new int[2], b = new int[2];
                fx.getLocationInWindow(f);
                attackButton.getLocationInWindow(b);
                // l'adversaire fictif est "en haut de l'écran" : le trait de lumière y monte
                fx.playOutgoing(b[0] - f[0] + attackButton.getWidth() / 2f, b[1] - f[1] + attackButton.getHeight() / 2f,
                        fx.getWidth() / 2f, Ui.dp(this, 70), getString(R.string.fx_sent));
                tickerText.setText(R.string.tuto_attack_done);
                ui.postDelayed(() -> tickerText.setText(""), 2500);
                render();
            }
        });
        findViewById(R.id.btnSkip).setOnClickListener(v -> finishTutorial(false));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { finishTutorial(false); }
        });
        render();
    }

    // ------------------------------------------------------------------ BoardView.Listener

    @Override public void onDrawStock() {
        if (script.onDraw()) render();
        else board.invalidate();
    }

    @Override public boolean onMove(Move move) {
        boolean ok = script.onMove(move);
        if (ok) render();
        return ok;                  // false : BoardView fait clignoter la cible en corail
    }

    // ------------------------------------------------------------------ affichage

    private String text(String key, String suffix) {
        int id = getResources().getIdentifier(key + suffix, "string", getPackageName());
        return id == 0 ? key + suffix : getString(id);
    }

    private void render() {
        TutorialScript.Step step = script.current();
        if (step == null) { finishTutorial(true); return; }

        titleText.setText(text(step.key, "_title"));
        bodyText.setText(text(step.key, "_text"));
        int total = script.steps().size();
        stepText.setText(getString(R.string.tuto_step, script.index() + 1, total));

        boolean info = step.kind == TutorialScript.Kind.INFO;
        nextButton.setVisibility(info ? View.VISIBLE : View.GONE);
        nextButton.setText(script.index() == total - 1 ? R.string.tuto_play : R.string.tuto_next);

        boolean attackStep = step.kind == TutorialScript.Kind.ATTACK;
        attackButton.setEnabled(attackStep);
        GameEngine e = script.engine();
        gauge.setValue(attackStep ? GameConfig.ATTACK_GAUGE_MAX : e.gauge());

        board.setGuide(step.kind == TutorialScript.Kind.MOVE ? step.expected : null, step.kind == TutorialScript.Kind.DRAW);
        board.invalidate();
    }

    private void finishTutorial(boolean completed) {
        Prefs.setTutorialDone(this);
        if (completed) startActivity(new Intent(this, GameActivity.class));   // on enchaîne sur une vraie manche d'entraînement
        finish();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
    }
}
