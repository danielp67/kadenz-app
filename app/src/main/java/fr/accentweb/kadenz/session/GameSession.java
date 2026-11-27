package fr.accentweb.kadenz.session;

import fr.accentweb.kadenz.engine.Card;
import fr.accentweb.kadenz.engine.DeckGenerator;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.Move;
import fr.accentweb.kadenz.engine.MoveResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Une manche vue par le joueur local : fait le lien entre son moteur de jeu, le réseau et l'interface.
 * Pur Java (horloge injectée) => testable sans téléphone.
 *
 * Fin de manche (51.7 / 51.11) :
 *  - la manche s'arrête dès qu'UN joueur vide sa Pile Principale, ou au timeout si personne n'a fini ;
 *  - réseau local : la session calcule elle-même le classement ;
 *  - réseau autoritaire (en ligne) : la session GÈLE le plateau et attend le classement officiel du serveur
 *    (onResult). Si le serveur ne répond pas à temps, un classement local provisoire est affiché.
 */
public final class GameSession implements GameNetwork.Listener {

    public interface Listener {
        void onStateChanged();
        /** Une attaque a lieu (envoyée par moi, reçue par moi, ou entre deux adversaires). Les identifiants servent aux effets visuels. */
        void onAttackEvent(String fromId, String fromName, String toId, String toName, boolean targetsMe);
        void onRoundEnded(RoundResult result);
    }

    /** Au-delà, on affiche un classement local provisoire si le serveur n'a pas répondu. */
    public static final long RESULT_WAIT_MS = 10_000L;

    private static final class Entry {
        final PlayerInfo info;
        int remaining = GameConfig.MAIN_PILE_SIZE;
        boolean finished;
        long finishedAt = Long.MAX_VALUE;
        Entry(PlayerInfo info) { this.info = info; }
    }

    private final long seed;
    private final PlayerInfo me;
    private final GameEngine engine;
    private final GameNetwork net;
    private final Clock clock;
    private final Listener listener;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final MoveLog log = new MoveLog();

    private boolean running;
    private boolean waiting;          // plateau gelé, on attend le classement officiel
    private boolean ended;
    private boolean timedOut;
    private long startMs;
    private long frozenElapsed = -1;
    private long waitingSince;
    private long lastAttackAt = Long.MIN_VALUE / 2;
    private String lastTarget;

    public GameSession(long seed, PlayerInfo me, List<PlayerInfo> everyone, GameEngine engine,
                       GameNetwork net, Clock clock, Listener listener) {
        this.seed = seed; this.me = me; this.engine = engine;
        this.net = net; this.clock = clock; this.listener = listener;
        for (PlayerInfo p : everyone) entries.put(p.id, new Entry(p));
    }

    // ------------------------------------------------------------------ cycle de vie

    /** Départ immédiat (entraînement). */
    public void start() { startAt(clock.nowMs()); }

    /** Départ à un instant donné de l'horloge de la session (en ligne : l'instant fixé par le serveur). */
    public void startAt(long startMs) {
        this.startMs = startMs;
        running = true;
        net.start(this);
        net.sendProgress(me.id, engine.cardsRemaining(), 0);
        listener.onStateChanged();
    }

    public boolean isRunning()          { return running; }
    public boolean isWaitingForResult() { return waiting; }
    public boolean isOver()             { return ended; }

    public long elapsedMs() {
        if (frozenElapsed >= 0) return frozenElapsed;
        if (!running && !waiting && !ended) return 0;
        return Math.max(0, clock.nowMs() - startMs);
    }

    /** À appeler régulièrement (UI) : chrono de manche et délai de secours. */
    public void tick() {
        if (running && elapsedMs() >= GameConfig.ROUND_TIMEOUT_MS) {
            timedOut = true;
            if (net.isAuthoritative()) { net.requestFinalize(); beginWaiting(); }
            else endRound(null);
        } else if (waiting && !ended && clock.nowMs() - waitingSince >= RESULT_WAIT_MS) {
            endRound(null);   // le serveur ne répond pas : classement local provisoire
        }
    }

    /** Le joueur quitte la manche : on coupe tout sans produire de classement. */
    public void abort() {
        if (ended) return;
        running = false; waiting = false; ended = true;
        net.stop();
    }

    // ------------------------------------------------------------------ actions du joueur

    public boolean play(Move move) {
        if (!running) return false;
        MoveResult r = engine.apply(move);
        if (!r.success) { listener.onStateChanged(); return false; }
        log.addMove(move);
        Entry mine = entries.get(me.id);
        mine.remaining = engine.cardsRemaining();
        net.sendProgress(me.id, mine.remaining, elapsedMs());
        if (r.finished) {
            mine.finished = true;
            mine.finishedAt = elapsedMs();
            net.sendFinished(me.id, mine.finishedAt,
                    new FinishProof(log.size(), log.encode(), engine.malusReceived()));
            if (net.isAuthoritative()) beginWaiting(); else endRound(null);
            return true;
        }
        listener.onStateChanged();
        return true;
    }

    public void draw() {
        if (!running) return;
        if (engine.draw()) log.addDraw();
        listener.onStateChanged();
    }

    public boolean canAttack() {
        return running && engine.gaugeFull() && attackCooldownLeftMs() == 0 && pickTarget() != null;
    }

    public long attackCooldownLeftMs() {
        long left = GameConfig.ATTACK_COOLDOWN_MS - (elapsedMs() - lastAttackAt);
        return Math.max(0, left);
    }

    /** Envoie une Carte Malus au joueur en tête (cible par défaut, 51.6). */
    public boolean attack() {
        if (!canAttack()) return false;
        String target = pickTarget();
        if (!engine.tryConsumeAttack()) return false;
        lastAttackAt = elapsedMs();
        lastTarget = target;
        net.sendAttack(me.id, target);
        // En ligne, l'événement revient du serveur : on ne l'annonce pas deux fois.
        if (!net.isAuthoritative()) listener.onAttackEvent(me.id, me.name, target, entries.get(target).info.name, false);
        listener.onStateChanged();
        return true;
    }

    private String pickTarget() {
        String best = null; int bestRem = Integer.MAX_VALUE;
        for (Entry e : entries.values()) {
            if (e.info.id.equals(me.id) || e.finished) continue;
            if (e.remaining < bestRem) { bestRem = e.remaining; best = e.info.id; }
        }
        return best;
    }

    // ------------------------------------------------------------------ callbacks réseau

    @Override public void onProgress(String playerId, int cardsRemaining, long gameTimeMs) {
        Entry e = entries.get(playerId);
        if (e == null || playerId.equals(me.id)) return;
        e.remaining = cardsRemaining;
        if (running || waiting) listener.onStateChanged();
    }

    @Override public void onFinished(String playerId, long gameTimeMs) {
        Entry e = entries.get(playerId);
        if (e == null || playerId.equals(me.id)) return;
        e.finished = true;
        e.finishedAt = gameTimeMs;
        e.remaining = 0;
        if (net.isAuthoritative()) beginWaiting(); else endRound(null);
    }

    @Override public void onAttack(String fromId, String toId) {
        Entry from = entries.get(fromId), to = entries.get(toId);
        if (from == null || to == null || !running) return;
        boolean targetsMe = toId.equals(me.id);
        if (targetsMe) {
            Card malus = DeckGenerator.malusCard(seed, me.playerIndex, engine.malusReceived());
            if (engine.receiveMalus(malus)) {
                Entry mine = entries.get(me.id);
                mine.remaining = engine.cardsRemaining();
                net.sendProgress(me.id, mine.remaining, elapsedMs());
            }
        }
        listener.onAttackEvent(fromId, from.info.name, toId, to.info.name, targetsMe);
        listener.onStateChanged();
    }

    @Override public void onResult(FinalResult result) {
        if (ended) return;
        endRound(result);
    }

    // ------------------------------------------------------------------ fin de manche

    /** Gèle le plateau et attend le classement officiel. */
    private void beginWaiting() {
        if (!running) return;
        frozenElapsed = clock.nowMs() - startMs;
        running = false;
        waiting = true;
        waitingSince = clock.nowMs();
        entries.get(me.id).remaining = engine.cardsRemaining();
        listener.onStateChanged();
    }

    private void endRound(FinalResult official) {
        if (ended) return;
        if (frozenElapsed < 0) frozenElapsed = Math.max(0, clock.nowMs() - startMs);
        running = false; waiting = false; ended = true;
        entries.get(me.id).remaining = engine.cardsRemaining();
        net.stop();
        listener.onRoundEnded(official != null ? fromOfficial(official) : buildLocalResult());
    }

    private RoundResult fromOfficial(FinalResult res) {
        List<RoundResult.Row> rows = new ArrayList<>();
        int myRank = 0;
        for (FinalResult.Entry fe : res.ranking) {
            Entry e = entries.get(fe.id);
            if (e == null) continue;
            boolean isMe = e.info.id.equals(me.id);
            if (isMe) myRank = rows.size();
            rows.add(new RoundResult.Row(e.info.id, e.info.name, e.info.isBot, isMe,
                    fe.cardsRemaining, fe.finished, fe.finishedAtMs, fe.ratingDelta, fe.xp, fe.coins));
        }
        return new RoundResult(rows, res.timedOut, res.durationMs, myRank, res.ranked);
    }

    private RoundResult buildLocalResult() {
        List<Entry> list = new ArrayList<>(entries.values());
        Collections.sort(list, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                if (a.finished != b.finished) return a.finished ? -1 : 1;
                if (a.finished) return Long.compare(a.finishedAt, b.finishedAt);
                return Integer.compare(a.remaining, b.remaining);   // égalité : ordre d'origine (tri stable)
            }
        });
        List<RoundResult.Row> rows = new ArrayList<>();
        int myRank = 0;
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            boolean isMe = e.info.id.equals(me.id);
            if (isMe) myRank = i;
            rows.add(new RoundResult.Row(e.info.id, e.info.name, e.info.isBot, isMe,
                    e.remaining, e.finished, e.finishedAt));
        }
        return new RoundResult(rows, timedOut, Math.max(0, frozenElapsed), myRank, false);
    }

    // ------------------------------------------------------------------ lecture pour l'UI

    /** Cible de ma dernière attaque (pour l'effet visuel immédiat, sans attendre l'écho du serveur). */
    public String lastAttackTarget() { return lastTarget; }

    public GameEngine engine() { return engine; }
    public PlayerInfo me()     { return me; }

    /** Lignes de la course (ordre fixe de la table). */
    public List<RoundResult.Row> liveRows() {
        List<RoundResult.Row> rows = new ArrayList<>();
        for (Entry e : entries.values()) {
            boolean isMe = e.info.id.equals(me.id);
            rows.add(new RoundResult.Row(e.info.id, e.info.name, e.info.isBot, isMe,
                    isMe ? engine.cardsRemaining() : e.remaining, e.finished, e.finishedAt));
        }
        return rows;
    }
}
