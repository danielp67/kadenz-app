package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.Move;
import fr.accentweb.kadenz.session.Difficulty;
import fr.accentweb.kadenz.session.GameSession;
import fr.accentweb.kadenz.session.LocalTrainingNetwork;
import fr.accentweb.kadenz.session.PlayerInfo;
import fr.accentweb.kadenz.session.RoundResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Manche de la Ligue d'entraînement : le joueur contre 3 adversaires IA (toujours marqués "IA").
 * Phase 4 : remplacer LocalTrainingNetwork par une implémentation Firebase de GameNetwork, le reste ne change pas.
 */
public class GameActivity extends AppCompatActivity implements BoardView.Listener, GameSession.Listener {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private BoardView board;
    private RaceView race;
    private GaugeView gauge;
    private TextView timerText, tickerText, countdownText;
    private Button attackButton;

    private AndroidTime time;
    private GameSession session;
    private GameEngine engine;
    private long tickerUntil;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        board = findViewById(R.id.boardView);
        race = findViewById(R.id.raceView);
        gauge = findViewById(R.id.gaugeView);
        timerText = findViewById(R.id.tvTimer);
        tickerText = findViewById(R.id.tvTicker);
        countdownText = findViewById(R.id.tvCountdown);
        attackButton = findViewById(R.id.btnAttack);

        long seed = System.nanoTime();
        time = new AndroidTime();
        PlayerInfo me = new PlayerInfo("me", getString(R.string.you), false, 0);
        List<LocalTrainingNetwork.BotSpec> bots = new ArrayList<>();
        bots.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("bot1", "Alex", true, 1), Difficulty.NORMAL));
        bots.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("bot2", "Maria", true, 2), Difficulty.HARD));
        bots.add(new LocalTrainingNetwork.BotSpec(new PlayerInfo("bot3", "Tom", true, 3), Difficulty.EASY));
        List<PlayerInfo> table = new ArrayList<>();
        table.add(me);
        for (LocalTrainingNetwork.BotSpec b : bots) table.add(b.info);

        engine = GameEngine.forPlayer(seed, 0);
        LocalTrainingNetwork net = new LocalTrainingNetwork(seed, me.id, bots, time, time);
        session = new GameSession(seed, me, table, engine, net, time, this);

        board.setEngine(engine);
        board.setListener(this);
        board.setInputEnabled(false);
        race.setRows(session.liveRows());
        attackButton.setEnabled(false);
        attackButton.setOnClickListener(v -> { if (session.attack()) updateHud(); });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { confirmLeave(); }
        });

        showCountdown(0);
    }

    // ------------------------------------------------------------------ compte à rebours / boucle

    private void showCountdown(final int step) {
        final String[] labels = {"3", "2", "1", "GO"};
        if (step >= labels.length) {
            countdownText.setVisibility(View.GONE);
            beginRound();
            return;
        }
        countdownText.setVisibility(View.VISIBLE);
        countdownText.setText(labels[step]);
        countdownText.setTextColor(step == 3 ? Palette.CORAL : Palette.TEXT);
        ui.postDelayed(() -> showCountdown(step + 1), step == 3 ? 500 : 800);
    }

    private void beginRound() {
        board.setInputEnabled(true);
        session.start();
        ui.post(ticker);
    }

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            session.tick();
            if (!session.isRunning()) return;
            updateHud();
            ui.postDelayed(this, 200);
        }
    };

    private void updateHud() {
        long left = Math.max(0, GameConfig.ROUND_TIMEOUT_MS - session.elapsedMs());
        long sec = left / 1000;
        timerText.setText(String.format(java.util.Locale.FRANCE, "%02d:%02d", sec / 60, sec % 60));
        gauge.setValue(engine.gauge());
        attackButton.setEnabled(session.canAttack());
        race.setRows(session.liveRows());
        board.invalidate();

        if (SystemClock.uptimeMillis() >= tickerUntil) {
            tickerText.setText(engine.isDeadlocked() ? getString(R.string.deadlock) : "");
        }
    }

    private void showTicker(String message) {
        tickerText.setText(message);
        tickerUntil = SystemClock.uptimeMillis() + 2500;
    }

    // ------------------------------------------------------------------ BoardView.Listener

    @Override public void onDrawStock() { session.draw(); }
    @Override public boolean onMove(Move move) { return session.play(move); }

    // ------------------------------------------------------------------ GameSession.Listener

    @Override public void onStateChanged() {
        if (session != null && session.isRunning()) updateHud();
    }

    @Override public void onAttackEvent(String fromName, String toName, boolean targetsMe) {
        showTicker(targetsMe
                ? getString(R.string.attack_on_me, fromName)
                : getString(R.string.attack_between, fromName, toName));
    }

    @Override public void onRoundEnded(RoundResult result) {
        board.setInputEnabled(false);
        ui.removeCallbacksAndMessages(null);

        int n = result.ranking.size();
        String[] names = new String[n];
        int[] remaining = new int[n];
        boolean[] bots = new boolean[n], finished = new boolean[n], mine = new boolean[n];
        for (int i = 0; i < n; i++) {
            RoundResult.Row r = result.ranking.get(i);
            names[i] = r.name; remaining[i] = r.cardsRemaining;
            bots[i] = r.isBot; finished[i] = r.finished; mine[i] = r.isMe;
        }
        Intent intent = new Intent(this, ResultActivity.class);
        intent.putExtra(ResultActivity.EXTRA_NAMES, names);
        intent.putExtra(ResultActivity.EXTRA_REMAINING, remaining);
        intent.putExtra(ResultActivity.EXTRA_BOTS, bots);
        intent.putExtra(ResultActivity.EXTRA_FINISHED, finished);
        intent.putExtra(ResultActivity.EXTRA_MINE, mine);
        intent.putExtra(ResultActivity.EXTRA_WON, result.iWon());
        intent.putExtra(ResultActivity.EXTRA_TIMED_OUT, result.timedOut);
        intent.putExtra(ResultActivity.EXTRA_DURATION, result.durationMs);
        startActivity(intent);
        finish();
    }

    // ------------------------------------------------------------------ sortie

    private void confirmLeave() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.leave_title)
                .setMessage(R.string.leave_message)
                .setNegativeButton(R.string.stay, null)
                .setPositiveButton(R.string.leave, (d, w) -> finish())
                .show();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
        if (session != null) session.abort();
        if (time != null) time.cancelAll();
    }
}
