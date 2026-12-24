/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * Health, mana and CP of one creature, whether it is dead, and whether it plays dead. Only the state: each value stays
 * between zero and its limit, and what a change brings with it (packets, regeneration, stats that depend on the health,
 * a death) is up to whoever makes it.
 */
@SingleWriter
public final class Vitals {
    private double hp;
    private double mp;
    private double cp;
    private boolean dead;
    private boolean playingDead;
    // Null while nobody has begun it: it counts as moved whenever somebody asks then.
    private BarSteps hpBar;
    private BarSteps mpBar;
    private BarSteps cpBar;

    public double hp() {
        WorldPartition.assertOwner();
        return hp;
    }

    public double mp() {
        WorldPartition.assertOwner();
        return mp;
    }

    /** Always 0 of anybody but a player. */
    public double cp() {
        WorldPartition.assertOwner();
        return cp;
    }

    public boolean isDead() {
        WorldPartition.assertOwner();
        return dead;
    }

    public boolean isPlayingDead() {
        WorldPartition.assertOwner();
        return playingDead;
    }

    /** Dead or as good as dead for whoever looks at it. */
    public boolean isLying() {
        WorldPartition.assertOwner();
        return dead || playingDead;
    }

    public void setHp(double value, double limit) {
        WorldPartition.assertOwner();
        hp = Math.clamp(value, 0, limit);
    }

    public void setMp(double value, double limit) {
        WorldPartition.assertOwner();
        mp = Math.clamp(value, 0, limit);
    }

    public void setCp(double value, double limit) {
        WorldPartition.assertOwner();
        cp = Math.clamp(value, 0, limit);
    }

    public void setDead(boolean dead) {
        WorldPartition.assertOwner();
        this.dead = dead;
    }

    public void setPlayingDead(boolean playingDead) {
        WorldPartition.assertOwner();
        this.playingDead = playingDead;
    }

    public void beginHpBar(double maxHp) {
        WorldPartition.assertOwner();
        hpBar = new BarSteps(maxHp);
    }

    public void beginBars(double maxHp, double maxMp, double maxCp) {
        WorldPartition.assertOwner();
        beginHpBar(maxHp);
        mpBar = new BarSteps(maxMp);
        cpBar = new BarSteps(maxCp);
    }

    /** Whether a client would draw the bar differently than after the last {@code true}. */
    public boolean hasHpBarMoved(double maxHp) {
        WorldPartition.assertOwner();
        return hpBar == null || hpBar.moveTo(hp, maxHp);
    }

    /** As {@link #hasHpBarMoved}. */
    public boolean hasMpBarMoved(double maxMp) {
        WorldPartition.assertOwner();
        return mpBar == null || mpBar.moveTo(mp, maxMp);
    }

    /** As {@link #hasHpBarMoved}. */
    public boolean hasCpBarMoved(double maxCp) {
        WorldPartition.assertOwner();
        return cpBar == null || cpBar.moveTo(cp, maxCp);
    }
}
