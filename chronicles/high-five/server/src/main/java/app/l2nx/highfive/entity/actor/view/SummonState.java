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
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.world.view.SummonStateView;

public record SummonState(Summon summon) implements SummonStateView {
    @Override
    public int level() {
        return summon.getLevel();
    }

    @Override
    public long exp() {
        return summon.getStat().getExp();
    }

    @Override
    public long levelExp() {
        return Math.min(exp(), summon.getExpForThisLevel());
    }

    @Override
    public long nextLevelExp() {
        return summon.getExpForNextLevel();
    }

    @Override
    public long sp() {
        return summon.getStat().getSp();
    }

    @Override
    public int feed() {
        return summon.isPet()
                ? summon.asPet().getCurrentFed()
                : summon.asServitor().getLifeTimeRemaining();
    }

    @Override
    public int maxFeed() {
        return summon.isPet() ? summon.asPet().getMaxFed() : summon.asServitor().getLifeTime();
    }

    @Override
    public int load() {
        return summon.isPet() ? summon.getInventory().getTotalWeight() : 0;
    }

    @Override
    public int maxLoad() {
        return summon.getMaxLoad();
    }

    @Override
    public boolean mountable() {
        return summon.isMountable();
    }

    @Override
    public int soulshotsPerHit() {
        return summon.getSoulShotsPerHit();
    }

    @Override
    public int spiritshotsPerHit() {
        return summon.getSpiritShotsPerHit();
    }
}
