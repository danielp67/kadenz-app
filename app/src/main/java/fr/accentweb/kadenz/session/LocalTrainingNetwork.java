package fr.accentweb.kadenz.session;

import fr.accentweb.kadenz.engine.Card;
import fr.accentweb.kadenz.engine.DeckGenerator;
import fr.accentweb.kadenz.engine.GameConfig;
import fr.accentweb.kadenz.engine.GameEngine;
import fr.accentweb.kadenz.engine.GreedyPlayer;
import fr.accentweb.kadenz.engine.MoveResult;
import fr.accentweb.kadenz.engine.SplitMix64;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ligue d'entraînement (section 56) : des adversaires IA, simulés localement derrière l'interface GameNetwork.
 * Ce sont de vrais bots (ils jouent un vrai plateau avec le même moteur) et ils sont TOUJOURS identifiés
 * comme IA dans l'interface. Ils ne comptent jamais pour le classement (partie ranked = false).
 */
public final class LocalTrainingNetwork implements GameNetwork {

    public static final class BotSpec {
        public final PlayerInfo info;
        public final Difficulty difficulty;
        public BotSpec(PlayerInfo info, Difficulty difficulty) { this.info = info; this.difficulty = difficulty; }
    }

    private static final class Bot {
        final BotSpec spec;
        final GameEngine engine;
        final GreedyPlayer brain = new GreedyPlayer();
        final SplitMix64 rng;
        int idleDraws = 0;
        long lastAttackMs = Long.MIN_VALUE / 2;
        Bot(BotSpec spec, long seed) {
            this.spec = spec;
            this.engine = GameEngine.forPlayer(seed, spec.info.playerIndex);
            this.rng = new SplitMix64(seed ^ (spec.info.playerIndex * 0x9E3779B97F4A7C15L) ^ 0xB07L);
        }
        long nextDelay() {
            Difficulty d = spec.difficulty;
            return d.minDelayMs + rng.nextInt(d.maxDelayMs - d.minDelayMs + 1);
        }
    }

    private final long seed;
    private final String humanId;
    private final Scheduler scheduler;
    private final Clock clock;
    private final Map<String, Bot> bots = new LinkedHashMap<>();
    private final Map<String, Integer> remaining = new HashMap<>();
    private final Set<String> finished = new HashSet<>();
    private Listener listener;
    private boolean stopped;
    private long startMs;

    public LocalTrainingNetwork(long seed, String humanId, List<BotSpec> specs, Scheduler scheduler, Clock clock) {
        this.seed = seed;
        this.humanId = humanId;
        this.scheduler = scheduler;
        this.clock = clock;
        remaining.put(humanId, GameConfig.MAIN_PILE_SIZE);
        for (BotSpec s : specs) {
            Bot b = new Bot(s, seed);
            bots.put(s.info.id, b);
            remaining.put(s.info.id, b.engine.cardsRemaining());
        }
    }

    @Override public void start(Listener l) {
        this.listener = l;
        this.startMs = clock.nowMs();
        for (final Bot b : bots.values()) {
            scheduler.post(new Runnable() { @Override public void run() { step(b); } }, b.nextDelay());
        }
    }

    private long gameTime() { return clock.nowMs() - startMs; }

    private void step(final Bot b) {
        if (stopped || b.engine.isFinished()) return;

        GreedyPlayer.Action a = b.brain.next(b.engine);
        // Hésitation : parfois le bot pioche au lieu de jouer le coup évident (rend les bots humains/battables).
        if (a.move != null && b.rng.nextDouble() < b.spec.difficulty.mistakeRate
                && b.engine.stockSize() + b.engine.wasteSize() > 0) {
            a = GreedyPlayer.Action.DRAW;
        }

        if (a.move != null) {
            MoveResult r = b.engine.apply(a.move);
            b.idleDraws = 0;
            if (r.success) {
                publish(b);
                if (r.finished) {
                    finished.add(b.spec.info.id);
                    listener.onFinished(b.spec.info.id, gameTime());
                    return;
                }
                maybeAttack(b);
            }
        } else if (a.draw) {
            b.engine.draw();
            if (++b.idleDraws > b.engine.stockSize() + b.engine.wasteSize() + 2) return; // bloqué : il ne rejoue plus
        } else {
            return; // plus aucun coup
        }
        scheduler.post(new Runnable() { @Override public void run() { step(b); } }, b.nextDelay());
    }

    private void publish(Bot b) {
        remaining.put(b.spec.info.id, b.engine.cardsRemaining());
        listener.onProgress(b.spec.info.id, b.engine.cardsRemaining(), gameTime());
    }

    private void maybeAttack(Bot b) {
        long now = clock.nowMs();
        if (!b.engine.gaugeFull() || now - b.lastAttackMs < GameConfig.ATTACK_COOLDOWN_MS) return;
        String target = leaderOtherThan(b.spec.info.id);
        if (target == null || !b.engine.tryConsumeAttack()) return;
        b.lastAttackMs = now;
        deliverAttack(b.spec.info.id, target);
    }

    /** Cible par défaut : le joueur en tête (le moins de cartes restantes), hors soi-même. */
    private String leaderOtherThan(String selfId) {
        String best = null; int bestRem = Integer.MAX_VALUE;
        for (Map.Entry<String, Integer> e : remaining.entrySet()) {
            if (e.getKey().equals(selfId) || finished.contains(e.getKey())) continue;
            if (e.getValue() < bestRem) { bestRem = e.getValue(); best = e.getKey(); }
        }
        return best;
    }

    private void deliverAttack(String fromId, String toId) {
        Bot target = bots.get(toId);
        if (target != null) {
            Card malus = DeckGenerator.malusCard(seed, target.spec.info.playerIndex, target.engine.malusReceived());
            if (target.engine.receiveMalus(malus)) publish(target);
        }
        listener.onAttack(fromId, toId);   // si la cible est l'humain, GameSession applique le malus
    }

    // ---- côté "serveur" : ce que le joueur humain nous envoie ------------------------------

    @Override public void sendProgress(String playerId, int cardsRemaining, long gameTimeMs) {
        remaining.put(playerId, cardsRemaining);
    }

    @Override public void sendFinished(String playerId, long gameTimeMs, FinishProof proof) {
        finished.add(playerId);
    }

    @Override public void requestFinalize() { /* local : GameSession clôt elle-même la manche */ }

    @Override public boolean isAuthoritative() { return false; }

    @Override public void sendAttack(String fromId, String toId) {
        if (stopped) return;
        Bot target = bots.get(toId);
        if (target != null) {
            Card malus = DeckGenerator.malusCard(seed, target.spec.info.playerIndex, target.engine.malusReceived());
            if (target.engine.receiveMalus(malus)) publish(target);
        }
    }

    @Override public void stop() { stopped = true; }
}
