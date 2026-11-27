package fr.accentweb.kadenz.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.animation.ObjectAnimator;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import fr.accentweb.kadenz.R;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.Move;
import fr.accentweb.kadenz.online.Firebases;
import fr.accentweb.kadenz.online.FirebaseGameNetwork;
import fr.accentweb.kadenz.online.OnlineApi;
import fr.accentweb.kadenz.online.OnlineSession;
import fr.accentweb.kadenz.online.RoomState;
import fr.accentweb.kadenz.online.ServerClock;
import fr.accentweb.kadenz.session.Clock;
import fr.accentweb.kadenz.session.Difficulty;
import fr.accentweb.kadenz.session.GameSession;
import fr.accentweb.kadenz.session.LocalTrainingNetwork;
import fr.accentweb.kadenz.session.PlayerInfo;
import fr.accentweb.kadenz.session.TrainingSetup;
import fr.accentweb.kadenz.session.RoundResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Une manche. Deux modes, la même interface :
 *  - ENTRAÎNEMENT (par défaut) : 3 adversaires IA toujours marqués "IA", partie non classée ;
 *  - EN LIGNE (EXTRA_ONLINE_CODE) : vrais joueurs, départ au GO fixé par le serveur, classement officiel du serveur.
 */
public class GameActivity extends AppCompatActivity implements BoardView.Listener, GameSession.Listener {
    public static final String EXTRA_ONLINE_CODE = "onlineCode";
    public static final String EXTRA_DIFFICULTY = "difficulty";   // indice dans Difficulty (entraînement)
    private static final long TRAINING_COUNTDOWN_MS = 3200;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private BoardView board;
    private RaceView race;
    private GaugeView gauge;
    private TextView timerText, tickerText, countdownText, countdownLabel;
    private View countdownOverlay;
    private AttackFxView fx;
    private Button attackButton;

    private AndroidTime androidTime;
    private Clock clock;
    private GameSession session;
    private GameEngine engine;

    private String onlineCode;
    private boolean online, roundStarted, roundEnded;
    private long goAtMs, tickerUntil;
    private DatabaseReference offsetRef;
    private ValueEventListener offsetListener;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Fonts.apply(findViewById(android.R.id.content));

        board = findViewById(R.id.boardView);
        race = findViewById(R.id.raceView);
        gauge = findViewById(R.id.gaugeView);
        timerText = findViewById(R.id.tvTimer);
        tickerText = findViewById(R.id.tvTicker);
        countdownText = findViewById(R.id.tvCountdown);
        countdownLabel = findViewById(R.id.tvCountdownLabel);
        countdownOverlay = findViewById(R.id.countdownOverlay);
        attackButton = findViewById(R.id.btnAttack);
        fx = findViewById(R.id.attackFx);

        board.setListener(this);
        board.setInputEnabled(false);
        attackButton.setEnabled(false);
        attackButton.setOnClickListener(v -> {
            if (session != null && session.attack()) { updateHud(); playOutgoingFx(session.lastAttackTarget()); }
        });
        findViewById(R.id.btnMenu).setOnClickListener(v -> confirmLeave());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { confirmLeave(); }
        });

        androidTime = new AndroidTime();
        onlineCode = getIntent().getStringExtra(EXTRA_ONLINE_CODE);
        online = onlineCode != null;
        if (online) startOnline(); else startTraining();
    }

    // ------------------------------------------------------------------ mise en place

    private void startTraining() {
        long seed = System.nanoTime();
        clock = androidTime;
        PlayerInfo me = new PlayerInfo("me", getString(R.string.you), false, 0);
        int level = Math.max(0, Math.min(Difficulty.values().length - 1, getIntent().getIntExtra(EXTRA_DIFFICULTY, Prefs.difficulty(this))));
        List<LocalTrainingNetwork.BotSpec> bots = TrainingSetup.bots(Difficulty.values()[level]);
        List<PlayerInfo> table = new ArrayList<>();
        table.add(me);
        for (LocalTrainingNetwork.BotSpec b : bots) table.add(b.info);

        engine = GameEngine.forPlayer(seed, 0);
        LocalTrainingNetwork net = new LocalTrainingNetwork(seed, me.id, bots, androidTime, androidTime);
        session = new GameSession(seed, me, table, engine, net, clock, this);
        board.setEngine(engine);
        race.setRows(session.liveRows());

        goAtMs = clock.nowMs() + TRAINING_COUNTDOWN_MS;
        ui.post(countdownTick);
    }

    private void startOnline() {
        showOverlay(getString(R.string.connecting), "");
        final String uid = OnlineSession.uid();
        if (uid == null) { fail(getString(R.string.room_unavailable)); return; }

        // Horloge alignée sur celle du serveur : tout le monde démarre exactement au même instant
        final ServerClock serverClock = new ServerClock(androidTime, System.currentTimeMillis());
        clock = serverClock;
        offsetRef = Firebases.database().getReference(".info/serverTimeOffset");
        offsetListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot s) {
                Object v = s.getValue();
                if (v instanceof Number) serverClock.setOffsetMs(((Number) v).longValue(), System.currentTimeMillis());
            }
            @Override public void onCancelled(DatabaseError e) { }
        };
        offsetRef.addValueEventListener(offsetListener);

        final DatabaseReference room = Firebases.database().getReference("rooms").child(onlineCode);
        room.get().addOnSuccessListener(snap -> {
            Object v = snap.getValue();
            @SuppressWarnings("unchecked")
            RoomState st = RoomState.fromMap(v instanceof Map ? (Map<String, Object>) v : null);
            if (st == null || !st.isPlaying() || st.player(uid) == null) { fail(getString(R.string.room_unavailable)); return; }
            buildOnlineSession(st, uid, room, serverClock);
        }).addOnFailureListener(e -> fail(getString(R.string.connection_lost)));
    }

    private void buildOnlineSession(RoomState st, String uid, DatabaseReference room, Clock serverClock) {
        RoomState.Player mine = st.player(uid);
        PlayerInfo me = new PlayerInfo(uid, mine.name, false, mine.playerIndex);
        List<PlayerInfo> table = new ArrayList<>();
        table.add(me);                                           // moi en premier, puis les autres dans l'ordre de la partie
        List<RoomState.Player> others = new ArrayList<>(st.players);
        java.util.Collections.sort(others, (a, b) -> Integer.compare(a.playerIndex, b.playerIndex));
        for (RoomState.Player p : others) if (!p.uid.equals(uid)) table.add(new PlayerInfo(p.uid, p.name, false, p.playerIndex));

        engine = GameEngine.forPlayer(st.seed, mine.playerIndex);          // même paquet que celui que le serveur rejouera
        FirebaseGameNetwork net = new FirebaseGameNetwork(onlineCode, uid, room, androidTime, serverClock);
        net.setErrorHandler(msg -> showTicker(Ui.errorText(this, msg)));
        session = new GameSession(st.seed, me, table, engine, net, serverClock, this);
        board.setEngine(engine);
        race.setRows(session.liveRows());

        goAtMs = st.startAt;
        ui.post(countdownTick);
    }

    private void fail(String message) {
        Ui.toast(this, message);
        finish();
    }

    // ------------------------------------------------------------------ compte à rebours / boucle

    private void showOverlay(String label, String number) {
        countdownOverlay.setVisibility(View.VISIBLE);
        countdownLabel.setText(label);
        countdownText.setText(number);
    }

    private final Runnable countdownTick = new Runnable() {
        @Override public void run() {
            if (roundStarted || roundEnded || session == null) return;
            long left = goAtMs - clock.nowMs();
            if (left > 0) {
                countdownText.setTextColor(Palette.TEXT);
                countdownText.setTextSize(120);
                showOverlay(getString(R.string.countdown_label), String.valueOf(Math.min(9, (left + 999) / 1000)));
                ui.postDelayed(this, 100);
                return;
            }
            roundStarted = true;
            String go = getString(R.string.go_label);
            countdownText.setTextColor(Palette.CORAL);
            countdownText.setTextSize(go.length() <= 3 ? 96 : 60);        // "GO" est court, "СТАРТ!" ou "开始!" moins
            showOverlay("", go);
            board.setInputEnabled(true);
            session.startAt(goAtMs);
            ui.post(ticker);
            ui.postDelayed(() -> countdownOverlay.setVisibility(View.GONE), 650);
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            session.tick();
            if (roundEnded) return;
            updateHud();
            ui.postDelayed(this, 200);
        }
    };

    private void updateHud() {
        long left = Math.max(0, GameConfig.ROUND_TIMEOUT_MS - session.elapsedMs());
        long sec = left / 1000;
        timerText.setText(String.format(java.util.Locale.ROOT, "%02d:%02d", sec / 60, sec % 60));
        gauge.setValue(engine.gauge());
        attackButton.setEnabled(session.canAttack());
        race.setRows(session.liveRows());
        board.invalidate();

        if (SystemClock.uptimeMillis() >= tickerUntil) {
            if (session.isWaitingForResult()) tickerText.setText(R.string.waiting_result);
            else tickerText.setText(engine.isDeadlocked() ? getString(R.string.deadlock) : "");
        }
    }

    private void showTicker(String message) {
        tickerText.setText(message);
        tickerUntil = SystemClock.uptimeMillis() + 3500;
    }

    // ------------------------------------------------------------------ BoardView.Listener

    @Override public void onDrawStock() { if (session != null) session.draw(); }
    @Override public boolean onMove(Move move) { return session != null && session.play(move); }

    // ------------------------------------------------------------------ GameSession.Listener

    @Override public void onStateChanged() {
        if (session != null && !roundEnded && roundStarted) updateHud();
    }

    @Override public void onAttackEvent(String fromId, String fromName, String toId, String toName, boolean targetsMe) {
        if (targetsMe) {
            showTicker(getString(R.string.attack_on_me, fromName));
            fx.playIncoming(getString(R.string.fx_incoming), getString(R.string.fx_plus_one) + "  ·  " + fromName);
            shakeBoard();
        } else if (!fromId.equals(session.me().id)) {
            showTicker(getString(R.string.attack_between, fromName, toName));     // entre deux adversaires
        }
        // une attaque de ma part : l'effet a déjà été joué au toucher du bouton (pas d'attente du serveur)
    }

    /** Le plateau tremble et le téléphone vibre brièvement : impossible de rater une attaque, même sans regarder le texte. */
    private void shakeBoard() {
        float d = Ui.dp(this, 1);
        ObjectAnimator a = ObjectAnimator.ofFloat(board, "translationX", 0f, -14 * d, 14 * d, -10 * d, 10 * d, -5 * d, 5 * d, 0f);
        a.setDuration(420);
        a.start();
        board.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    }

    /** Trait de lumière du bouton ATTAQUE vers la ligne de l'adversaire visé. */
    private void playOutgoingFx(String targetId) {
        if (targetId == null) return;
        int idx = -1;
        List<RoundResult.Row> rows = session.liveRows();
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).id.equals(targetId)) idx = i;
        if (idx < 0) return;
        int[] fxLoc = new int[2], btnLoc = new int[2], raceLoc = new int[2];
        fx.getLocationInWindow(fxLoc);
        attackButton.getLocationInWindow(btnLoc);
        race.getLocationInWindow(raceLoc);
        float fromX = btnLoc[0] - fxLoc[0] + attackButton.getWidth() / 2f, fromY = btnLoc[1] - fxLoc[1] + attackButton.getHeight() / 2f;
        float toX = raceLoc[0] - fxLoc[0] + race.getWidth() * 0.5f, toY = raceLoc[1] - fxLoc[1] + race.rowCenterY(idx);
        fx.playOutgoing(fromX, fromY, toX, toY, getString(R.string.fx_sent));
    }

    @Override public void onRoundEnded(RoundResult result) {
        roundEnded = true;
        board.setInputEnabled(false);
        ui.removeCallbacksAndMessages(null);

        int n = result.ranking.size();
        String[] names = new String[n];
        int[] remaining = new int[n], deltas = new int[n], xp = new int[n], coins = new int[n];
        boolean[] bots = new boolean[n], finished = new boolean[n], mine = new boolean[n];
        for (int i = 0; i < n; i++) {
            RoundResult.Row r = result.ranking.get(i);
            names[i] = r.name; remaining[i] = r.cardsRemaining; bots[i] = r.isBot;
            finished[i] = r.finished; mine[i] = r.isMe;
            deltas[i] = r.ratingDelta; xp[i] = r.xp; coins[i] = r.coins;
        }
        Intent intent = new Intent(this, ResultActivity.class);
        intent.putExtra(ResultActivity.EXTRA_NAMES, names);
        intent.putExtra(ResultActivity.EXTRA_REMAINING, remaining);
        intent.putExtra(ResultActivity.EXTRA_BOTS, bots);
        intent.putExtra(ResultActivity.EXTRA_FINISHED, finished);
        intent.putExtra(ResultActivity.EXTRA_MINE, mine);
        intent.putExtra(ResultActivity.EXTRA_DELTAS, deltas);
        intent.putExtra(ResultActivity.EXTRA_XP, xp);
        intent.putExtra(ResultActivity.EXTRA_COINS, coins);
        intent.putExtra(ResultActivity.EXTRA_WON, result.iWon());
        intent.putExtra(ResultActivity.EXTRA_RANKED, result.ranked);
        intent.putExtra(ResultActivity.EXTRA_ONLINE, online);
        intent.putExtra(ResultActivity.EXTRA_TIMED_OUT, result.timedOut);
        intent.putExtra(ResultActivity.EXTRA_DURATION, result.durationMs);
        startActivity(intent);
        finish();
    }

    // ------------------------------------------------------------------ sortie

    private void confirmLeave() {
        KDialog.with(this)
                .title(R.string.leave_title)
                .message(online ? R.string.leave_message_online : R.string.leave_message)
                .danger(true)
                .negative(R.string.stay, null)
                .positive(R.string.leave, this::finish)
                .show();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
        if (session != null) session.abort();
        androidTime.cancelAll();
        if (offsetRef != null && offsetListener != null) offsetRef.removeEventListener(offsetListener);
        if (online && !roundEnded && onlineCode != null) OnlineApi.leaveRoom(onlineCode, null);   // on a quitté en cours de manche
    }
}
