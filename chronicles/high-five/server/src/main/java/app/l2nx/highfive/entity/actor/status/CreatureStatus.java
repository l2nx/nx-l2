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
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Creature;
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

    private byte flagsRegenActive = 0;

    public static final byte REGEN_HP = 1;
    public static final byte REGEN_MP = 2;
    public static final byte REGEN_CP = 4;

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

    /** The price of a skill; the caster has more. */
    public final void payHp(double price) {
        WorldPartition.assertOwner();
        Damage.pay(activeChar, price);
    }

    public void reduceMp(double value) {
        WorldPartition.assertOwner();
        Health.giveMp(activeChar, -value);
    }

    public void startHpMpRegeneration() {
        WorldPartition.assertOwner();
        if ((regTask == null) && !vitals.isDead() && activeChar.isSpawned()) {
            final int period = Formulas.REGENERATION_MILLIS;
            if (Boolean.getBoolean("l2nx.cleaning")) { System.out.println("RESTART|" + activeChar + "|" + StackWalker.getInstance().walk(f -> f.skip(1).limit(9).map(x -> x.getClassName().replaceAll(".*\\.", "") + "." + x.getMethodName() + ":" + x.getLineNumber()).toList())); }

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

    /** What lacks something grows back, as long as anything does. */
    public void regenerate(byte what, boolean lacks) {
        WorldPartition.assertOwner();
        if (lacks) {
            flagsRegenActive |= what;
            startHpMpRegeneration();
            return;
        }
        flagsRegenActive &= ~what;
        if (flagsRegenActive == 0) {
            stopHpMpRegeneration();
        }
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
            Health.setHp(activeChar, vitals.hp());
            // The same health is another share of the new maximum, and some stats depend on the share.
            StatChanges.hpChanged(activeChar);
        }
        if (vitals.mp() != activeChar.getMaxMp()) {
            Health.setMp(activeChar, vitals.mp());
        }
    }

    protected void doRegeneration() {
        if (!vitals.isDead()
                && ((vitals.hp() < activeChar.getMaxRecoverableHp())
                        || (vitals.mp() < activeChar.getMaxRecoverableMp()))) {
            final double newHp = vitals.hp() + Formulas.calcHpRegen(activeChar);
            final double newMp = vitals.mp() + Formulas.calcMpRegen(activeChar);
            Health.setHp(activeChar, newHp);
            Health.setMp(activeChar, newMp);
        } else {
            stopHpMpRegeneration();
        }
    }
}
