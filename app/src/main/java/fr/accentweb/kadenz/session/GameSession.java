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
 * Règles de fin de manche (51.7 / 51.11) :
 *  - la manche s'arrête dès qu'UN joueur vide sa Pile Principale ;
 *  - ou à l'expiration du timeout si personne n'a fini ;
 *  - classement : les finisseurs d'abord (temps de jeu logique), puis cartes restantes.
 */
public final class GameSession implements GameNetwork.Listener {

    public interface Listener {
        void onStateChanged();
        void onAttackEvent(String fromName, String toName, boolean targetsMe);
        void onRoundEnded(RoundResult result);
    }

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

    private boolean running;
    private boolean ended;
    private boolean timedOut;
    private long startMs;
    private long lastAttackAt = Long.MIN_VALUE / 2;

    public GameSession(long seed, PlayerInfo me, List<PlayerInfo> everyone, GameEngine engine,
                       GameNetwork net, Clock clock, Listener listener) {
        this.seed = seed; this.me = me; this.engine = engine;
        this.net = net; this.clock = clock; this.listener = listener;
        for (PlayerInfo p : everyone) entries.put(p.id, new Entry(p));
    }

    // ------------------------------------------------------------------ cycle de vie

    public void start() {
        running = true;
        startMs = clock.nowMs();
        net.start(this);
        net.sendProgress(me.id, engine.cardsRemaining(), 0);
        listener.onStateChanged();
    }

    public boolean isRunning() { return running; }
    public long elapsedMs()    { return running || ended ? clock.nowMs() - startMs : 0; }

    /** À appeler régulièrement (UI) : applique le timeout de manche. */
    public void tick() {
        if (running && elapsedMs() >= GameConfig.ROUND_TIMEOUT_MS) {
            timedOut = true;
            endRound();
        }
    }

    /** Le joueur quitte la manche : on coupe tout sans produire de classement. */
    public void abort() {
        if (!running) return;
        running = false;
        ended = true;
        net.stop();
    }

    // ------------------------------------------------------------------ actions du joueur

    public boolean play(Move move) {
        if (!running) return false;
        MoveResult r = engine.apply(move);
        if (!r.success) { listener.onStateChanged(); return false; }
        Entry mine = entries.get(me.id);
        mine.remaining = engine.cardsRemaining();
        net.sendProgress(me.id, mine.remaining, elapsedMs());
        if (r.finished) {
            mine.finished = true;
            mine.finishedAt = elapsedMs();
            net.sendFinished(me.id, mine.finishedAt);
            endRound();
            return true;
        }
        listener.onStateChanged();
        return true;
    }

    public void draw() {
        if (!running) return;
        engine.draw();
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
        net.sendAttack(me.id, target);
        listener.onAttackEvent(me.name, entries.get(target).info.name, false);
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
        if (running) listener.onStateChanged();
    }

    @Override public void onFinished(String playerId, long gameTimeMs) {
        Entry e = entries.get(playerId);
        if (e == null || playerId.equals(me.id)) return;
        e.finished = true;
        e.finishedAt = gameTimeMs;
        e.remaining = 0;
        endRound();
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
        listener.onAttackEvent(from.info.name, to.info.name, targetsMe);
        listener.onStateChanged();
    }

    // ------------------------------------------------------------------ fin de manche

    private void endRound() {
        if (!running) return;
        running = false;
        ended = true;
        entries.get(me.id).remaining = engine.cardsRemaining();
        net.stop();
        listener.onRoundEnded(buildResult());
    }

    private RoundResult buildResult() {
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
        return new RoundResult(rows, timedOut, elapsedMs(), myRank);
    }

    // ------------------------------------------------------------------ lecture pour l'UI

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
