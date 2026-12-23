/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;

/**
 * Changes HP, MP and CP outside a fight: a heal, a rest, a stored value, an order of a game master. Whoever looks on sees the
 * change, and what is missing grows back. The dead keep what they have; damage goes its own way, since it can kill.
 */
public final class Health {
    private Health() {}

    /** Everything to its maximum; only players have CP. */
    public static void fill(Creature creature) {
        fillHpMp(creature);
        setCp(creature, creature.getMaxCp());
    }

    public static void fillHpMp(Creature creature) {
        setHp(creature, creature.getMaxHp());
        setMp(creature, creature.getMaxMp());
    }

    /** @param by below zero takes some */
    public static void giveHp(Damageable target, double by) {
        setHp(target, target.vitals().hp() + by);
    }

    /** @param by below zero takes some */
    public static void giveMp(Creature creature, double by) {
        setMp(creature, creature.vitals().mp() + by);
    }

    /** @param by below zero takes some */
    public static void giveCp(Creature creature, double by) {
        setCp(creature, creature.vitals().cp() + by);
    }

    public static void setHp(Damageable target, double value) {
        final Vitals vitals = target.vitals();
        if (vitals.isDead()) {
            return;
        }
        final double before = vitals.hp();
        final double limit = target.getMaxHp();
        vitals.setHp(value, limit);
        final boolean changed = before != vitals.hp();
        if (target instanceof Creature creature) {
            creature.getStatus().regenerate(CreatureStatus.REGEN_HP, vitals.hp() < limit);
            if (changed) {
                creature.broadcastStatusUpdate();
                StatChanges.hpChanged(creature);
            }
        } else if (changed && (target instanceof Door door)) {
            // It is repaired and does not heal.
            door.broadcastStatusUpdate();
        }
    }

    public static void setMp(Creature creature, double value) {
        final Vitals vitals = creature.vitals();
        if (vitals.isDead()) {
            return;
        }
        final double before = vitals.mp();
        final double limit = creature.getMaxMp();
        vitals.setMp(value, limit);
        creature.getStatus().regenerate(CreatureStatus.REGEN_MP, vitals.mp() < limit);
        if (before != vitals.mp()) {
            creature.broadcastStatusUpdate();
        }
    }

    public static void setCp(Creature creature, double value) {
        final Vitals vitals = creature.vitals();
        if (vitals.isDead() || !creature.isPlayer()) {
            return;
        }
        final double before = vitals.cp();
        final double limit = creature.getMaxCp();
        vitals.setCp(value, limit);
        creature.getStatus().regenerate(CreatureStatus.REGEN_CP, vitals.cp() < limit);
        if (before != vitals.cp()) {
            creature.broadcastStatusUpdate();
        }
    }
}
