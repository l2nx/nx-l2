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
package app.l2nx.highfive.entity.actor.status;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@SingleWriter
public class CreatureStatus {

    private final Creature activeChar;

    protected final Vitals vitals;

    // Created on the first listener: most creatures are never targeted. Linked for a stable send order.
    private ObjectLinkedOpenHashSet<Creature> statusListener;

    private ScheduledFuture<?> regTask;

    protected byte flagsRegenActive = 0;

    protected static final byte REGEN_FLAG_CP = 4;
    private static final byte REGEN_FLAG_HP = 1;
    private static final byte REGEN_FLAG_MP = 2;

    public CreatureStatus(Creature creature) {
        activeChar = creature;
        vitals = creature.vitals();
    }

    public Creature getActiveChar() {
        WorldPartition.assertOwner();
        return activeChar;
    }

    public double getCurrentHp() {
        WorldPartition.assertOwner();
        return vitals.hp();
    }

    public double getCurrentMp() {
        WorldPartition.assertOwner();
        return vitals.mp();
    }

    public void addStatusListener(Creature object) {
        WorldPartition.assertOwner();
        Objects.requireNonNull(object, "object");
        if (object == activeChar) {
            return;
        }

        if (statusListener == null) {
            statusListener = new ObjectLinkedOpenHashSet<>();
        }

        statusListener.add(object);
    }

    public void removeStatusListener(Creature object) {
        WorldPartition.assertOwner();
        if (statusListener != null) {
            statusListener.remove(object);
        }
    }

    public boolean hasStatusListeners() {
        WorldPartition.assertOwner();
        return (statusListener != null) && !statusListener.isEmpty();
    }

    /** Walks a copy, so the action may add or remove listeners. */
    public void forEachStatusListener(Consumer<Creature> action) {
        WorldPartition.assertOwner();
        if (statusListener == null) {
            return;
        }

        try (ScratchBuffers.Snapshot<Creature> listeners = ScratchBuffers.snapshot(statusListener)) {
            for (int i = 0; i < listeners.size(); i++) {
                action.accept(listeners.get(i));
            }
        }
    }

    // The CP methods are no-ops here: only PlayerStatus has CP.
    public void reduceCp(int value) {
        WorldPartition.assertOwner();
    }

    public final void reduceHp(double value, Creature attacker) {
        WorldPartition.assertOwner();
        reduceHp(value, attacker, true, false, false);
    }

    public final void reduceHp(double value, Creature attacker, boolean isHpConsumption) {
        WorldPartition.assertOwner();
        reduceHp(value, attacker, true, false, isHpConsumption);
    }

    public void reduceHp(double value, Creature attacker, boolean awake, boolean isDOT, boolean isHPConsumption) {
        WorldPartition.assertOwner();
        if (vitals.isDead()) {
            return;
        }

        if (activeChar.isInvul() && !(isDOT || isHPConsumption)) {
            return;
        }

        if (attacker != null) {
            final Player attackerPlayer = attacker.controller();
            if ((attackerPlayer != null)
                    && attackerPlayer.isGM()
                    && !attackerPlayer.getAccessLevel().canGiveDamage()) {
                return;
            }
        }

        if (!isDOT && !isHPConsumption) {
            activeChar.stopEffectsOnDamage(awake);
            if (activeChar.isStunned() && (ClockBridge.random().nextInt(10) == 0)) {
                activeChar.stopStunning(true);
            }
        }

        if (value > 0) {
            setCurrentHp(Math.max(vitals.hp() - value, 0), true);
        }

        if ((vitals.hp() < 0.5) && activeChar.isMortal()) {
            activeChar.abortAttack();
            activeChar.abortCast();

            activeChar.doDie(attacker);
        }
    }

    public void reduceMp(double value) {
        WorldPartition.assertOwner();
        setCurrentMp(Math.max(vitals.mp() - value, 0), true);
    }

    public void startHpMpRegeneration() {
        WorldPartition.assertOwner();
        if ((regTask == null) && !vitals.isDead() && activeChar.isSpawned()) {
            final int period = Formulas.getRegeneratePeriod(activeChar);

            regTask = WorldPartition.loop()
                    .scheduleAtFixedRate(this::doRegeneration, period, period, TimeUnit.MILLISECONDS);
        }
    }

    public void stopHpMpRegeneration() {
        WorldPartition.assertOwner();
        pauseRegeneration();
        flagsRegenActive = 0;
    }

    /** Keeps the flags for {@link #resumeRegeneration}; a timer would keep a creature out of the world in memory. */
    public void pauseRegeneration() {
        WorldPartition.assertOwner();
        if (regTask != null) {
            regTask.cancel(false);
            regTask = null;
        }
    }

    public void resumeRegeneration() {
        WorldPartition.assertOwner();
        if (flagsRegenActive != 0) {
            startHpMpRegeneration();
        }
    }

    public final double getCurrentCp() {
        WorldPartition.assertOwner();
        return vitals.cp();
    }

    public void setCurrentCp(double newCp) {
        WorldPartition.assertOwner();
    }

    public final void setCurrentHp(double newHp) {
        WorldPartition.assertOwner();
        setCurrentHp(newHp, true);
    }

    public boolean setCurrentHp(double newHp, boolean broadcastPacket) {
        WorldPartition.assertOwner();
        final int before = (int) vitals.hp();
        final double maxHp = activeChar.getMaxHp();

        if (vitals.isDead()) {
            return false;
        }

        if (newHp >= maxHp) {
            vitals.setHp(maxHp, maxHp);
            flagsRegenActive &= ~REGEN_FLAG_HP;

            if (flagsRegenActive == 0) {
                stopHpMpRegeneration();
            }
        } else {
            vitals.setHp(newHp, maxHp);
            flagsRegenActive |= REGEN_FLAG_HP;

            startHpMpRegeneration();
        }

        final boolean hpWasChanged = before != vitals.hp();

        if (hpWasChanged && broadcastPacket) {
            activeChar.broadcastStatusUpdate();
        }

        if (hpWasChanged) {
            StatChanges.hpChanged(activeChar);
        }

        return hpWasChanged;
    }

    public void setCurrentHpMp(double newHp, double newMp) {
        WorldPartition.assertOwner();
        final boolean hpChanged = setCurrentHp(newHp, false);
        final boolean mpChanged = setCurrentMp(newMp, false);
        if (hpChanged || mpChanged) {
            activeChar.broadcastStatusUpdate();
        }
    }

    public final void setCurrentMp(double newMp) {
        WorldPartition.assertOwner();
        setCurrentMp(newMp, true);
    }

    public final boolean setCurrentMp(double newMp, boolean broadcastPacket) {
        WorldPartition.assertOwner();
        final int before = (int) vitals.mp();
        final int maxMp = activeChar.getMaxMp();

        if (vitals.isDead()) {
            return false;
        }

        if (newMp >= maxMp) {
            vitals.setMp(maxMp, maxMp);
            flagsRegenActive &= ~REGEN_FLAG_MP;

            if (flagsRegenActive == 0) {
                stopHpMpRegeneration();
            }
        } else {
            vitals.setMp(newMp, maxMp);
            flagsRegenActive |= REGEN_FLAG_MP;

            startHpMpRegeneration();
        }

        final boolean mpWasChanged = before != vitals.mp();

        if (mpWasChanged && broadcastPacket) {
            activeChar.broadcastStatusUpdate();
        }

        return mpWasChanged;
    }

    /** Call after a maximum changes. The dead are clamped too, since dying can cost a level. */
    public void followMaximum() {
        WorldPartition.assertOwner();
        if (vitals.isDead()) {
            vitals.setHp(vitals.hp(), activeChar.getMaxHp());
            vitals.setMp(vitals.mp(), activeChar.getMaxMp());
            return;
        }

        if (vitals.hp() != activeChar.getMaxHp()) {
            setCurrentHp(vitals.hp());
        }
        if (vitals.mp() != activeChar.getMaxMp()) {
            setCurrentMp(vitals.mp());
        }
    }

    protected void doRegeneration() {
        if (!vitals.isDead()
                && ((vitals.hp() < activeChar.getMaxRecoverableHp())
                        || (vitals.mp() < activeChar.getMaxRecoverableMp()))) {
            final double newHp = vitals.hp() + Formulas.calcHpRegen(activeChar);
            final double newMp = vitals.mp() + Formulas.calcMpRegen(activeChar);
            setCurrentHpMp(newHp, newMp);
        } else {
            stopHpMpRegeneration();
        }
    }
}
