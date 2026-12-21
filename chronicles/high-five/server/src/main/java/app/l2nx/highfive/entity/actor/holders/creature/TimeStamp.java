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
package app.l2nx.highfive.entity.actor.holders.creature;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;

/**
 * Reuse of a skill or item kept across re-login. Storing short delays is redundant, so filter them.
 * @author Yesod, Zoey76, Mobius
 */
@SingleWriter
public class TimeStamp {
    private final int id1;
    private final int id2;

    private final long reuse;

    private long stamp;

    // Taken once: converting the game-time stamp at every save would follow the clock drift and rewrite the rows.
    private final Instant endsAt;

    private final int sharedReuseGroup;

    /** A reuse starting now. */
    public TimeStamp(Skill skill, long reuse) {
        this(skill.getId(), skill.getLevel(), -1, reuse, startingNow(reuse));
    }

    /** A reuse restored from the wall-clock instant it ends at. */
    public TimeStamp(Skill skill, long reuse, Instant endsAt) {
        this(skill.getId(), skill.getLevel(), -1, reuse, gameMillisAt(endsAt), endsAt);
    }

    public TimeStamp(Item item, long reuse) {
        this(item.getId(), item.getObjectId(), item.getSharedReuseGroup(), reuse, startingNow(reuse));
    }

    public TimeStamp(Item item, long reuse, Instant endsAt) {
        this(item.getId(), item.getObjectId(), item.getSharedReuseGroup(), reuse, gameMillisAt(endsAt), endsAt);
    }

    private TimeStamp(int id1, int id2, int sharedReuseGroup, long reuse, long stamp) {
        this(
                id1,
                id2,
                sharedReuseGroup,
                reuse,
                stamp,
                stamp != 0 ? Instant.ofEpochMilli(ClockBridge.clock().wallMillisAt(stamp)) : null);
    }

    private TimeStamp(int id1, int id2, int sharedReuseGroup, long reuse, long stamp, Instant endsAt) {
        this.id1 = id1;
        this.id2 = id2;
        this.sharedReuseGroup = sharedReuseGroup;
        this.reuse = reuse;
        this.stamp = stamp;
        this.endsAt = endsAt;
    }

    private static long startingNow(long reuse) {
        return reuse != 0 ? ClockBridge.gameMillis() + reuse : 0;
    }

    private static long gameMillisAt(Instant endsAt) {
        return ClockBridge.clock().gameMillisAtWall(endsAt.toEpochMilli());
    }

    public int getItemId() {
        WorldPartition.assertOwner();
        return id1;
    }

    public int getItemObjectId() {
        WorldPartition.assertOwner();
        return id2;
    }

    public int getSkillId() {
        WorldPartition.assertOwner();
        return id1;
    }

    public int getSkillLevel() {
        WorldPartition.assertOwner();
        return id2;
    }

    public long getReuse() {
        WorldPartition.assertOwner();
        return reuse;
    }

    public long getStamp() {
        WorldPartition.assertOwner();
        return stamp;
    }

    /** @return the wall-clock instant the reuse ends at, {@code null} for a reuse of no time */
    public Instant getEndsAt() {
        WorldPartition.assertOwner();
        return endsAt;
    }

    public int getSharedReuseGroup() {
        WorldPartition.assertOwner();
        return sharedReuseGroup;
    }

    public long getRemaining() {
        WorldPartition.assertOwner();
        if (stamp == 0) {
            return 0;
        }

        final long remainingTime = stamp - ClockBridge.gameMillis();
        if (remainingTime <= 0) {
            stamp = 0;
            return 0;
        }

        return remainingTime;
    }

    public boolean hasNotPassed() {
        WorldPartition.assertOwner();
        if (stamp == 0) {
            return false;
        }

        if (ClockBridge.gameMillis() >= stamp) {
            stamp = 0;
            return false;
        }

        return true;
    }
}
