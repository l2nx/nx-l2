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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius
 */
@SingleWriter
public class PvpFlagTaskManager implements Runnable {
    private final ObjectLinkedOpenHashSet<Player> players = new ObjectLinkedOpenHashSet<>();

    protected PvpFlagTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 1000, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (players.isEmpty()) {
            return;
        }

        final long currentTime = ClockBridge.gameMillis();
        // Snapshot: stopPvPFlag removes the player from the set mid-loop.
        try (ScratchBuffers.Snapshot<Player> flagged = ScratchBuffers.snapshot(players)) {
            for (Player player : flagged) {
                if (!players.contains(player)) {
                    continue;
                }

                if (currentTime > player.getPvpFlagLasts()) {
                    player.stopPvPFlag();
                } else if (currentTime > (player.getPvpFlagLasts() - 20000)) {
                    player.updatePvPFlag(2);
                } else {
                    player.updatePvPFlag(1);
                }
            }
        }
    }

    public void add(Player player) {
        WorldPartition.assertOwner();
        players.add(player);
    }

    public void remove(Player player) {
        WorldPartition.assertOwner();
        players.remove(player);
    }

    public static PvpFlagTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final PvpFlagTaskManager INSTANCE = new PvpFlagTaskManager();
    }
}
