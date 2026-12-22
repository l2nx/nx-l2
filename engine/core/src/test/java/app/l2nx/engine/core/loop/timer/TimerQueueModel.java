/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reference for {@link TimerQueue}: a plain list, scanned for its first entry at every step. */
final class TimerQueueModel {
    /** Id offset of the entry a firing entry schedules from inside its handler. */
    static final int CHILD = 1_000_000;

    private static final Comparator<Entry> ORDER =
            Comparator.comparingLong((Entry entry) -> entry.deadline).thenComparingLong(entry -> entry.sequence);

    private final List<Entry> pending = new ArrayList<>();
    private final Map<Integer, Entry> byId = new HashMap<>();
    private long nextSequence;
    private int lastOverdue;
    private Entry firing;
    private final List<Integer> ids = new ArrayList<>();
    private final List<Boolean> cancelled = new ArrayList<>();

    /**
     * @param childDelay {@code null} for none, else the handler schedules a child at its deadline plus it
     * @param victim {@code null} for none, else the handler then cancels this one of all entries ever scheduled
     */
    void schedule(int id, long deadline, long period, Long childDelay, Integer victim) {
        pending.add(create(id, deadline, period, childDelay, victim));
    }

    boolean cancel(int id) {
        final Entry entry = byId.get(id);
        if (entry == firing && entry.period > 0 && !entry.stopped) {
            entry.stopped = true;
            return true;
        }
        return pending.remove(entry);
    }

    /** What the cancels from inside the handlers of the last run answered. */
    List<Boolean> cancelled() {
        return cancelled;
    }

    long nextDeadline() {
        return pending.stream().mapToLong(entry -> entry.deadline).min().orElse(Long.MAX_VALUE);
    }

    int size() {
        return pending.size();
    }

    int lastOverdue() {
        return lastOverdue;
    }

    List<Integer> runDue(long now, int cap, long lateBefore) {
        final List<Integer> fired = new ArrayList<>();
        lastOverdue = 0;
        cancelled.clear();
        while (true) {
            final Entry first = pending.stream().min(ORDER).orElse(null);
            if (first == null || first.deadline > now) {
                break;
            }
            if (fired.size() == cap) {
                break;
            }
            pending.remove(first);
            if (first.deadline < lateBefore) {
                lastOverdue++;
            }
            fired.add(first.id);
            firing = first;
            if (first.childDelay != null) {
                final long deadline = Math.max(first.deadline + first.childDelay, now + 1);
                pending.add(create(first.id + CHILD, deadline, 0, null, null));
            }
            if (first.victim != null) {
                cancelled.add(cancel(ids.get(first.victim % ids.size())));
            }
            firing = null;
            if (first.period > 0 && !first.stopped) {
                first.deadline += first.period * ((now - first.deadline) / first.period + 1);
                pending.add(first);
            }
        }
        return fired;
    }

    private Entry create(int id, long deadline, long period, Long childDelay, Integer victim) {
        final Entry entry = new Entry(id, nextSequence++, period, childDelay, victim);
        entry.deadline = deadline;
        byId.put(id, entry);
        ids.add(id);
        return entry;
    }

    private static final class Entry {
        private final int id;
        private final long sequence;
        private final long period;
        private final Long childDelay;
        private final Integer victim;
        private long deadline;
        private boolean stopped;

        private Entry(int id, long sequence, long period, Long childDelay, Integer victim) {
            this.id = id;
            this.sequence = sequence;
            this.period = period;
            this.childDelay = childDelay;
            this.victim = victim;
        }
    }
}
