package fr.accentweb.kadenz.session;

import java.util.PriorityQueue;

/** Horloge + planificateur virtuels : on "fait avancer le temps" sans attendre. */
final class VirtualTime implements Clock, Scheduler {
    private static final class Task implements Comparable<Task> {
        final long at; final long seq; final Runnable r;
        Task(long at, long seq, Runnable r) { this.at = at; this.seq = seq; this.r = r; }
        @Override public int compareTo(Task o) { return at != o.at ? Long.compare(at, o.at) : Long.compare(seq, o.seq); }
    }

    private final PriorityQueue<Task> queue = new PriorityQueue<>();
    private long now = 0, seq = 0;

    @Override public long nowMs() { return now; }
    @Override public void post(Runnable task, long delayMs) { queue.add(new Task(now + delayMs, seq++, task)); }

    void runUntil(long targetMs) {
        while (!queue.isEmpty() && queue.peek().at <= targetMs) {
            Task t = queue.poll();
            now = t.at;
            t.r.run();
        }
        now = targetMs;
    }
}
