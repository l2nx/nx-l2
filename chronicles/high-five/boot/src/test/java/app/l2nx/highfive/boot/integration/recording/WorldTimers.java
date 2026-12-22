/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerEntry;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * The timers of the world loop that cases left behind. A despawn timer holds its NPC until it is due, also one deleted long ago, and the
 * clock stands still while a quest is recorded. World loop only.
 */
final class WorldTimers {
    // The walk through the timers of the whole world costs more than a case.
    private static final int MANY = 20_000;

    private final List<Mark> marks = new ArrayList<>();

    WorldTimers() {
        for (TimeBase base : TimeBase.values()) {
            final TimerQueue queue = WorldPartition.loop().timers(base);
            marks.add(new Mark(queue, queue.size(), (long) ReflectionTestUtils.getField(queue, "nextSequence")));
        }
    }

    void cancelWhenMany() {
        marks.stream().filter(mark -> mark.queue().size() > mark.size() + MANY).forEach(Mark::cancelLater);
    }

    void cancelAll() {
        marks.forEach(Mark::cancelLater);
    }

    private record Mark(TimerQueue queue, int size, long sequence) {
        void cancelLater() {
            final List<TimerEntry> later = new ArrayList<>();
            queue.forEach(entry -> {
                if ((long) ReflectionTestUtils.getField(entry, "sequence") >= sequence) {
                    later.add(entry);
                }
            });
            later.forEach(queue::cancel);
        }
    }
}
