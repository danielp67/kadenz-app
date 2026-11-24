package fr.accentweb.kadenz.ui;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import fr.accentweb.kadenz.session.Clock;
import fr.accentweb.kadenz.session.Scheduler;

/** Horloge et planificateur Android (thread principal) pour GameSession / LocalTrainingNetwork. */
public final class AndroidTime implements Clock, Scheduler {
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override public long nowMs() { return SystemClock.elapsedRealtime(); }
    @Override public void post(Runnable task, long delayMs) { handler.postDelayed(task, delayMs); }
    public void cancelAll() { handler.removeCallbacksAndMessages(null); }
}
