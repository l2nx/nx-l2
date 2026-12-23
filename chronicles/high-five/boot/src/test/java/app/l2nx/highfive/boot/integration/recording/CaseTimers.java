/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.timers.TimerHolder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.TimerScope;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * The timers a case starts in the quest. The world loop fires none of them, since a quest is one pass: they run here when
 * a move lets time pass. Known by their time alone: a rewritten script gives them no names.
 */
final class CaseTimers {
    // Twice a second for an hour is more than any quest does.
    private static final int MOST_AT_ONCE = 7_200;

    private final Quest quest;
    private final boolean isNew;
    private final TimerQueue queue = WorldPartition.loop().timers(TimeBase.GAME);
    private final long firstSequence = nextSequence();
    private final Set<Object> ofTheWorld;
    private final Map<Object, Long> dueAt = new LinkedHashMap<>();
    private final Set<Object> fired = new HashSet<>();
    /** Milliseconds since the start of the case. */
    private long now;

    /** @param isNew whether the script is a rewritten one, whose timers only the loop knows */
    CaseTimers(Quest quest, boolean isNew) {
        this.quest = quest;
        this.isNew = isNew;
        ofTheWorld = isNew ? Set.of() : Set.copyOf(ofAnOldScript());
    }

    /** To call after every move: a timer is due from the moment it was started. */
    void notice() {
        final List<Object> running = running();
        dueAt.keySet().retainAll(new HashSet<>(running));
        running.forEach(timer -> dueAt.putIfAbsent(timer, now + delayOf(timer)));
    }

    List<Object> running() {
        return isNew
                ? ofANewScript()
                : ofAnOldScript().stream()
                        .filter(timer -> !ofTheWorld.contains(timer))
                        .toList();
    }

    /** Their delays. */
    List<String> startedSince(Set<Object> before) {
        return running().stream()
                .filter(timer -> !before.contains(timer))
                .map(CaseTimers::delayOf)
                .sorted()
                .map(delay -> delay + " ms")
                .toList();
    }

    /** @return the wait for the next timer that has not run out yet, {@code null} when there is none */
    QuestMove next() {
        return dueAt.entrySet().stream()
                .filter(due -> !fired.contains(due.getKey()))
                .map(Map.Entry::getValue)
                .min(Comparator.naturalOrder())
                .map(due -> QuestMove.waitFor(due - now))
                .orElse(null);
    }

    /** @return the names of the timers that ran out, as far as they have one */
    Set<String> pass(QuestMove wait) {
        final long until = now + wait.millis();
        final Set<String> names = new HashSet<>();
        for (int count = 0; count < MOST_AT_ONCE; count++) {
            final Object timer = dueAt.entrySet().stream()
                    .filter(due -> due.getValue() <= until)
                    .min(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse(null);
            if (timer == null) {
                if (count == 0) {
                    throw new NotThereException(wait);
                }
                now = until;
                return names;
            }
            now = dueAt.get(timer);
            dueAt.put(timer, now + delayOf(timer));
            fired.add(timer);
            nameOf(timer, names);
            fire(timer);
            notice();
        }
        throw new IllegalStateException("No end of the timers within " + wait);
    }

    void end() {
        for (Object timer : running()) {
            if (timer instanceof QuestTimer questTimer) {
                questTimer.cancel();
            } else if (timer instanceof TimerHolder<?> holder) {
                holder.cancelTimer();
            } else {
                ((TimerScope) ReflectionTestUtils.getField(taskOf(timer), "this$0")).cancelAll();
            }
        }
    }

    private void fire(Object timer) {
        if (timer instanceof QuestTimer questTimer) {
            if (!questTimer.isRepeating()) {
                questTimer.cancel();
            }
            quest.showResult(
                    questTimer.getPlayer(),
                    quest.onEvent(questTimer.toString(), questTimer.getNpc(), questTimer.getPlayer()),
                    questTimer.getNpc());
        } else if (timer instanceof TimerHolder<?> holder) {
            holder.run();
        } else {
            if ((long) ReflectionTestUtils.getField(timer, "periodMillis") == 0) {
                ((ScheduledFuture<?>) timer).cancel(false);
            }
            ((Runnable) taskOf(timer)).run();
        }
    }

    private static void nameOf(Object timer, Set<String> names) {
        if (timer instanceof QuestTimer) {
            names.add(timer.toString());
        } else if (timer instanceof TimerHolder<?> holder) {
            names.add(String.valueOf(holder.getEvent()));
        }
    }

    // The executor does not list its timers.
    private List<Object> ofAnOldScript() {
        final List<Object> timers = new ArrayList<>(quest.getQuestTimers());
        final Map<?, ?> named = (Map<?, ?>) ReflectionTestUtils.getField(quest.getTimers(), "timers");
        named.values().forEach(holders -> timers.addAll((Collection<?>) holders));
        return timers;
    }

    /** From the timers of the whole world, which are many: only when any was started. */
    private List<Object> ofANewScript() {
        if (nextSequence() == firstSequence) {
            return List.of();
        }
        final List<Object> timers = new ArrayList<>();
        queue.forEach(entry -> {
            if ((long) ReflectionTestUtils.getField(entry, "sequence") < firstSequence) {
                return;
            }
            final Object scheduled = entry.getSpec().handler();
            if ((scheduled instanceof ScheduledFuture<?>)
                    && taskOf(scheduled).getClass().getName().startsWith(TimerScope.class.getName() + "$")) {
                timers.add(scheduled);
            }
        });
        timers.sort(Comparator.comparingLong(timer ->
                (long) ReflectionTestUtils.getField(ReflectionTestUtils.getField(timer, "entry"), "sequence")));
        return timers;
    }

    private long nextSequence() {
        return (long) ReflectionTestUtils.getField(queue, "nextSequence");
    }

    private static Object taskOf(Object scheduled) {
        return ReflectionTestUtils.getField(scheduled, "task");
    }

    // No kind tells it.
    private static long delayOf(Object timer) {
        final boolean old = (timer instanceof QuestTimer) || (timer instanceof TimerHolder<?>);
        return (long) ReflectionTestUtils.getField(timer, old ? "time" : "delayMillis");
    }
}
