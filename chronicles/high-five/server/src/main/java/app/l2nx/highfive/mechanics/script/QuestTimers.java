/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/** Until the quest registers, a timer is only kept, not scheduled: a staged load that fails leaves none running. */
@Slf4j
@SingleWriter
public class QuestTimers {
    private final Quest quest;
    private final Map<String, List<QuestTimer>> timers = new LinkedHashMap<>();
    private boolean registered;
    private boolean firing;

    QuestTimers(Quest quest) {
        this.quest = quest;
    }

    public void start(String name, long time, Npc npc, Player player, boolean repeating) {
        WorldPartition.assertOwner();
        start(name, time, npc, player, repeating, true);
    }

    public void startAfterDeath(String name, long time, Npc dead, Player player) {
        WorldPartition.assertOwner();
        start(name, time, dead, player, false, false);
    }

    private void start(String name, long time, Npc npc, Player player, boolean repeating, boolean endsWithNpc) {
        // A timer that a timer sets is most often a check that repeats itself, and has to end with the body.
        if (endsWithNpc && !firing && isGoneBy(npc, time)) {
            log.error(
                    "{} never fires its timer {}: it is set on the dead {}, whose body goes before.",
                    quest.getName(),
                    name,
                    npc);
        }
        if (find(name, npc, player) == null) {
            final QuestTimer timer = new QuestTimer(this, name, time, npc, player, repeating, endsWithNpc);
            timers.computeIfAbsent(name, _ -> new ArrayList<>()).add(timer);
            if (registered) {
                timer.schedule();
            }
        }
    }

    public void register() {
        WorldPartition.assertOwner();
        registered = true;
        timers.values().forEach(named -> named.forEach(QuestTimer::schedule));
    }

    public QuestTimer get(String name, Npc npc, Player player) {
        WorldPartition.assertOwner();
        return find(name, npc, player);
    }

    public void cancel(String name) {
        WorldPartition.assertOwner();
        final List<QuestTimer> named = timers.remove(name);
        if (named != null) {
            named.forEach(QuestTimer::cancel);
        }
    }

    public void cancel(String name, Npc npc, Player player) {
        WorldPartition.assertOwner();
        final QuestTimer timer = find(name, npc, player);
        if (timer != null) {
            timer.cancel();
        }
    }

    public void cancelAll() {
        WorldPartition.assertOwner();
        try (Snapshot<QuestTimer> running = ScratchBuffers.empty()) {
            timers.values().forEach(running::addAll);
            timers.clear();
            running.forEach(QuestTimer::cancel);
        }
    }

    public List<QuestTimer> getAll() {
        WorldPartition.assertOwner();
        final List<QuestTimer> all = new ArrayList<>();
        timers.values().forEach(all::addAll);
        return List.copyOf(all);
    }

    private static boolean isGoneBy(Npc npc, long time) {
        return (npc != null) && npc.isDead() && (DecayTaskManager.getInstance().getRemainingTime(npc) < time);
    }

    void fire(String name, Npc npc, Player player) {
        firing = true;
        try {
            quest.notifyEvent(name, npc, player);
        } finally {
            firing = false;
        }
    }

    void remove(QuestTimer timer) {
        final List<QuestTimer> named = timers.get(timer.toString());
        if (named != null) {
            named.remove(timer);
            if (named.isEmpty()) {
                timers.remove(timer.toString());
            }
        }
    }

    private QuestTimer find(String name, Npc npc, Player player) {
        final List<QuestTimer> named = timers.get(name);
        if (named == null) {
            return null;
        }

        for (QuestTimer timer : named) {
            if (timer.matches(name, npc, player)) {
                return timer;
            }
        }

        return null;
    }
}
