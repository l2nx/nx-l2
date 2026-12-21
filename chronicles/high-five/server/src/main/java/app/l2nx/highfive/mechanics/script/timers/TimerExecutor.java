/*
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
package app.l2nx.highfive.mechanics.script.timers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * @author UnAfraid, Mobius
 * @param <T>
 */
@SingleWriter
public class TimerExecutor<T> {
    private final Map<T, List<TimerHolder<T>>> timers = new LinkedHashMap<>();
    private final IEventTimerEvent<T> eventListener;
    private final IEventTimerCancel<T> cancelListener;

    public TimerExecutor(IEventTimerEvent<T> eventListener, IEventTimerCancel<T> cancelListener) {
        this.eventListener = eventListener;
        this.cancelListener = cancelListener;
    }

    /**
     * Adds timer
     * @param holder
     * @return {@code true} if timer were successfully added, {@code false} in case it exists already
     */
    private boolean addTimer(TimerHolder<T> holder) {
        final List<TimerHolder<T>> timers = this.timers.computeIfAbsent(holder.getEvent(), _ -> new ArrayList<>());
        removeAndCancelTimers(timers, holder::isEqual);
        return timers.add(holder);
    }

    /**
     * Adds non-repeating timer (Lambda is supported on the last parameter)
     * @param event
     * @param params
     * @param time
     * @param npc
     * @param player
     * @param eventTimer
     * @return {@code true} if timer were successfully added, {@code false} in case it exists already
     */
    public boolean addTimer(
            T event, StatSet params, long time, Npc npc, Player player, IEventTimerEvent<T> eventTimer) {
        WorldPartition.assertOwner();
        return addTimer(new TimerHolder<>(event, params, time, npc, player, false, eventTimer, cancelListener, this));
    }

    /**
     * Adds non-repeating timer (Lambda is supported on the last parameter)
     * @param event
     * @param time
     * @param eventTimer
     * @return {@code true} if timer were successfully added, {@code false} in case it exists already
     */
    public boolean addTimer(T event, long time, IEventTimerEvent<T> eventTimer) {
        WorldPartition.assertOwner();
        return addTimer(new TimerHolder<>(event, null, time, null, null, false, eventTimer, cancelListener, this));
    }

    /**
     * Adds non-repeating timer
     * @param event
     * @param params
     * @param time
     * @param npc
     * @param player
     * @return {@code true} if timer were successfully added, {@code false} in case it exists already
     */
    public boolean addTimer(T event, StatSet params, long time, Npc npc, Player player) {
        WorldPartition.assertOwner();
        return addTimer(
                new TimerHolder<>(event, params, time, npc, player, false, eventListener, cancelListener, this));
    }

    /**
     * Adds non-repeating timer
     * @param event
     * @param time
     * @param npc
     * @param player
     * @return {@code true} if timer were successfully added, {@code false} in case it exists already
     */
    public boolean addTimer(T event, long time, Npc npc, Player player) {
        WorldPartition.assertOwner();
        return addTimer(new TimerHolder<>(event, null, time, npc, player, false, eventListener, cancelListener, this));
    }

    /**
     * Adds repeating timer
     * @param event
     * @param time
     * @param npc
     * @param player
     * @return {@code true} if timer were successfully added, {@code false} in case it exists already
     */
    public boolean addRepeatingTimer(T event, long time, Npc npc, Player player) {
        WorldPartition.assertOwner();
        return addTimer(new TimerHolder<>(event, null, time, npc, player, true, eventListener, cancelListener, this));
    }

    /**
     * That method is executed right after notification to {@link IEventTimerEvent#onTimerEvent(TimerHolder)} in order to remove the holder from the timers map
     * @param holder
     */
    public void onTimerPostExecute(TimerHolder<T> holder) {
        WorldPartition.assertOwner();
        // Remove non repeating timer upon execute.
        if (!holder.isRepeating()) {
            final List<TimerHolder<T>> timers = this.timers.get(holder.getEvent());
            if ((timers == null) || timers.isEmpty()) {
                return;
            }

            // Remove the timer
            removeAndCancelTimers(timers, holder::isEqual);

            // If there's no events inside that set remove it.
            if (timers.isEmpty()) {
                this.timers.remove(holder.getEvent());
            }
        }
    }

    // Reached from TimerHolder#cancelTimer, so a holder its npc or player cancels leaves the map; the executor's own
    // removals take the holder out first and find nothing here.
    void removeTimer(TimerHolder<T> holder) {
        WorldPartition.assertOwner();
        final List<TimerHolder<T>> timers = this.timers.get(holder.getEvent());
        if ((timers != null) && timers.remove(holder) && timers.isEmpty()) {
            this.timers.remove(holder.getEvent());
        }
    }

    /**
     * Cancels and removes all timers from the timers map
     */
    public void cancelAllTimers() {
        WorldPartition.assertOwner();
        try (Snapshot<TimerHolder<T>> all = ScratchBuffers.empty()) {
            timers.values().forEach(all::addAll);
            timers.clear();
            all.forEach(TimerHolder::cancelTimer);
        }
    }

    /**
     * @param event
     * @param npc
     * @param player
     * @return {@code true} if there is a timer with the given event npc and player parameters, {@code false} otherwise
     */
    public boolean hasTimer(T event, Npc npc, Player player) {
        WorldPartition.assertOwner();
        final List<TimerHolder<T>> timers = this.timers.get(event);
        if ((timers == null) || timers.isEmpty()) {
            return false;
        }

        for (TimerHolder<T> holder : timers) {
            if (holder.isEqual(event, npc, player)) {
                return true;
            }
        }

        return false;
    }

    /**
     * @param event
     * @return {@code true} if at least one timer for the given event were stopped, {@code false} otherwise
     */
    public boolean cancelTimers(T event) {
        WorldPartition.assertOwner();
        final List<TimerHolder<T>> timers = this.timers.remove(event);
        if ((timers == null) || timers.isEmpty()) {
            return false;
        }

        timers.forEach(TimerHolder::cancelTimer);
        return true;
    }

    /**
     * @param event
     * @param npc
     * @param player
     * @return {@code true} if timer for the given event, npc, player were stopped, {@code false} otheriwse
     */
    public boolean cancelTimer(T event, Npc npc, Player player) {
        WorldPartition.assertOwner();
        final List<TimerHolder<T>> timers = this.timers.get(event);
        if ((timers == null) || timers.isEmpty()) {
            return false;
        }

        removeAndCancelTimers(timers, timer -> timer.isEqual(event, npc, player));
        return false;
    }

    /**
     * Cancel all timers of specified npc
     * @param npc
     */
    public void cancelTimersOf(Npc npc) {
        WorldPartition.assertOwner();
        try (Snapshot<List<TimerHolder<T>>> all = ScratchBuffers.snapshot(timers.values())) {
            for (List<TimerHolder<T>> timers : all) {
                removeAndCancelTimers(timers, timer -> timer.getNpc() == npc);
            }
        }
    }

    // A cancelled timer calls the script back, so the matches leave the list before any of them is cancelled.
    private void removeAndCancelTimers(List<TimerHolder<T>> timers, Predicate<TimerHolder<T>> condition) {
        try (Snapshot<TimerHolder<T>> removed = ScratchBuffers.empty()) {
            timers.removeIf(timer -> condition.test(timer) && removed.add(timer));
            removed.forEach(TimerHolder::cancelTimer);
        }
    }
}
