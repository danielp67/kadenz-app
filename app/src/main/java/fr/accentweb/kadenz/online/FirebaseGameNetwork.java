package fr.accentweb.kadenz.online;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import fr.accentweb.kadenz.session.Clock;
import fr.accentweb.kadenz.session.FinishProof;
import fr.accentweb.kadenz.session.GameNetwork;
import fr.accentweb.kadenz.session.Scheduler;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Réseau EN LIGNE : de vrais joueurs, le serveur arbitre ("réseau autoritaire").
 *
 *  - progression : chaque joueur écrit SEULEMENT son compteur de cartes (rooms/{code}/progress/{uid}), au plus 4 fois par seconde ;
 *  - événements  : les attaques arrivent par rooms/{code}/events (écrites par le serveur, qui impose la recharge) ;
 *  - victoire    : envoyée par la fonction reportFinish avec le journal de coups, que le serveur REJOUE avant de la croire ;
 *  - classement  : lu dans rooms/{code}/result, publié par le serveur (jamais calculé par le client).
 */
public final class FirebaseGameNetwork implements GameNetwork {

    public interface ErrorHandler { void onError(String message); }

    private static final long PROGRESS_MIN_INTERVAL_MS = 250;
    private static final int FINISH_RETRIES = 3;
    private static final int FINALIZE_RETRIES = 6;

    private final String code, myUid;
    private final DatabaseReference room;
    private final Scheduler scheduler;
    private final Clock clock;
    private final ProgressThrottle throttle = new ProgressThrottle(PROGRESS_MIN_INTERVAL_MS);
    private final Set<String> seenEvents = new HashSet<>();

    private Listener listener;
    private ErrorHandler errorHandler;
    private boolean stopped, dirty;
    private int latestRemaining, seq;
    private long latestT;

    private ChildEventListener progressL, finishL, eventsL;
    private ValueEventListener resultL;

    public FirebaseGameNetwork(String code, String myUid, DatabaseReference room, Scheduler scheduler, Clock clock) {
        this.code = code; this.myUid = myUid; this.room = room; this.scheduler = scheduler; this.clock = clock;
    }

    public void setErrorHandler(ErrorHandler h) { this.errorHandler = h; }

    private void error(String message) { if (errorHandler != null && !stopped) errorHandler.onError(message); }

    // ------------------------------------------------------------------ réception

    @Override public void start(Listener l) {
        this.listener = l;

        progressL = new SimpleChildListener() {
            @Override void onSnapshot(DataSnapshot s) {
                if (stopped || s.getKey() == null || s.getKey().equals(myUid)) return;
                Object r = s.child("remaining").getValue(), t = s.child("t").getValue();
                if (r instanceof Number) listener.onProgress(s.getKey(), ((Number) r).intValue(), t instanceof Number ? ((Number) t).longValue() : 0);
            }
        };
        room.child("progress").addChildEventListener(progressL);

        finishL = new SimpleChildListener() {
            @Override void onSnapshot(DataSnapshot s) {
                if (stopped || s.getKey() == null || s.getKey().equals(myUid)) return;
                Object at = s.child("at").getValue();
                listener.onFinished(s.getKey(), at instanceof Number ? ((Number) at).longValue() : 0);
            }
        };
        room.child("finishes").addChildEventListener(finishL);

        eventsL = new SimpleChildListener() {
            @Override void onSnapshot(DataSnapshot s) {
                if (stopped || s.getKey() == null || !seenEvents.add(s.getKey())) return;   // une même attaque ne s'applique qu'une fois
                Object type = s.child("type").getValue(), from = s.child("from").getValue(), to = s.child("to").getValue();
                if ("ATTACK".equals(type) && from instanceof String && to instanceof String) listener.onAttack((String) from, (String) to);
            }
        };
        room.child("events").addChildEventListener(eventsL);

        resultL = new ValueEventListener() {
            @SuppressWarnings("unchecked")
            @Override public void onDataChange(DataSnapshot s) {
                if (stopped || !s.exists()) return;
                Object v = s.getValue();
                if (v instanceof Map) listener.onResult(ResultParser.parse((Map<String, Object>) v));
            }
            @Override public void onCancelled(DatabaseError e) { }
        };
        room.child("result").addValueEventListener(resultL);
    }

    /** Écouteur d'enfants qui traite "ajouté" et "modifié" de la même façon. */
    private abstract static class SimpleChildListener implements ChildEventListener {
        abstract void onSnapshot(DataSnapshot s);
        @Override public void onChildAdded(DataSnapshot s, String prev) { onSnapshot(s); }
        @Override public void onChildChanged(DataSnapshot s, String prev) { onSnapshot(s); }
        @Override public void onChildRemoved(DataSnapshot s) { }
        @Override public void onChildMoved(DataSnapshot s, String prev) { }
        @Override public void onCancelled(DatabaseError e) { }
    }

    // ------------------------------------------------------------------ envoi

    @Override public void sendProgress(String playerId, int cardsRemaining, long gameTimeMs) {
        if (stopped || !playerId.equals(myUid)) return;
        latestRemaining = cardsRemaining;
        latestT = Math.max(0, gameTimeMs);
        dirty = true;
        long wait = throttle.onChange(clock.nowMs());
        if (wait == 0) flush();
        else if (wait > 0) scheduler.post(new Runnable() { @Override public void run() { flush(); } }, wait);
    }

    private void flush() {
        if (!stopped && dirty) {
            dirty = false;
            Map<String, Object> value = new HashMap<>();
            value.put("remaining", latestRemaining);
            value.put("t", latestT);
            value.put("seq", ++seq);
            room.child("progress").child(myUid).setValue(value);     // objet entier : c'est ce que valident les règles de sécurité
        }
        throttle.onSent(clock.nowMs());
    }

    @Override public void sendFinished(String playerId, final long gameTimeMs, final FinishProof proof) {
        reportFinish(gameTimeMs, proof, FINISH_RETRIES);
    }

    private void reportFinish(final long t, final FinishProof proof, final int retriesLeft) {
        OnlineApi.reportFinish(code, t, proof.actions, proof.log, proof.malusReceived, new OnlineApi.Callback<Boolean>() {
            @Override public void onSuccess(Boolean v) { }
            @Override public void onError(String message, String errCode) {
                boolean network = "UNAVAILABLE".equals(errCode) || "DEADLINE_EXCEEDED".equals(errCode) || "UNKNOWN".equals(errCode);
                if (network && retriesLeft > 0 && !stopped) {              // la victoire est critique : on réessaie
                    scheduler.post(new Runnable() { @Override public void run() { reportFinish(t, proof, retriesLeft - 1); } }, 1500);
                } else {
                    error(message);
                }
            }
        });
    }

    @Override public void sendAttack(String fromId, String toId) {
        OnlineApi.sendAttack(code, toId, new OnlineApi.Callback<Boolean>() {
            @Override public void onSuccess(Boolean v) { }
            @Override public void onError(String message, String errCode) { error(message); }
        });
    }

    @Override public void requestFinalize() { finalizeRound(FINALIZE_RETRIES); }

    private void finalizeRound(final int retriesLeft) {
        OnlineApi.finalizeRound(code, new OnlineApi.Callback<Boolean>() {
            @Override public void onSuccess(Boolean v) { }
            @Override public void onError(String message, String errCode) {
                // "FAILED_PRECONDITION" : le chrono serveur n'est pas encore écoulé (quelques centaines de ms d'écart d'horloge)
                if (retriesLeft > 0 && !stopped) {
                    scheduler.post(new Runnable() { @Override public void run() { finalizeRound(retriesLeft - 1); } }, 2000);
                }
            }
        });
    }

    @Override public boolean isAuthoritative() { return true; }

    @Override public void stop() {
        stopped = true;
        if (progressL != null) room.child("progress").removeEventListener(progressL);
        if (finishL != null) room.child("finishes").removeEventListener(finishL);
        if (eventsL != null) room.child("events").removeEventListener(eventsL);
        if (resultL != null) room.child("result").removeEventListener(resultL);
    }
}
