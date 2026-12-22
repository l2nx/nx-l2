/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
