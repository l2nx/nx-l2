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
package app.l2nx.highfive.mechanics.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

@SingleWriter
public class SiegeClan {
    private final int clanId;
    private final Set<Npc> flag = new LinkedHashSet<>();
    private SiegeClanType type;

    public SiegeClan(int clanId, SiegeClanType type) {
        this.clanId = clanId;
        this.type = type;
    }

    public int getClanId() {
        WorldPartition.assertOwner();
        return clanId;
    }

    /** The first flag placed, null when none stands. */
    public Npc getFirstFlag() {
        WorldPartition.assertOwner();
        return flag.isEmpty() ? null : flag.iterator().next();
    }

    public Set<Npc> getFlag() {
        WorldPartition.assertOwner();
        return Collections.unmodifiableSet(new LinkedHashSet<>(flag));
    }

    public SiegeClanType getType() {
        WorldPartition.assertOwner();
        return type;
    }

    public void setType(SiegeClanType type) {
        WorldPartition.assertOwner();
        this.type = type;
    }

    public int getNumFlags() {
        WorldPartition.assertOwner();
        return flag.size();
    }

    public void addFlag(Npc flag) {
        WorldPartition.assertOwner();
        this.flag.add(flag);
    }

    public boolean removeFlag(Npc flag) {
        WorldPartition.assertOwner();
        final boolean ret = this.flag.remove(flag);
        flag.deleteMe();
        return ret;
    }

    public void removeFlags() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Npc> planted = ScratchBuffers.snapshot(flag)) {
            flag.clear();
            for (Npc npc : planted) {
                npc.decayMe();
            }
        }
    }
}
