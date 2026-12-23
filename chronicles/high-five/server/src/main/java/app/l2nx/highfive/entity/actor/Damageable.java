/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;
import org.jspecify.annotations.Nullable;

/** What a blow or a skill can take health from. It says what they read of their target, and does nothing by itself. */
@SingleWriter
public abstract sealed class Damageable extends WorldObject permits Creature, Door {
    private final Vitals vitals = new Vitals();

    protected Damageable(int objectId) {
        super(objectId);
    }

    public Vitals vitals() {
        WorldPartition.assertOwner();
        return vitals;
    }

    public double getCurrentHp() {
        WorldPartition.assertOwner();
        return vitals().hp();
    }

    public boolean isDead() {
        WorldPartition.assertOwner();
        return vitals().isDead();
    }

    /** Dead, or it looks so. */
    public abstract boolean isAlikeDead();

    public abstract boolean isInvul();

    public abstract CreatureTemplate getTemplate();

    /** Who comes up to it stops this far from its middle. */
    public int bodyRadius() {
        WorldPartition.assertOwner();
        return getTemplate().getCollisionRadius();
    }

    public abstract int getLevel();

    public abstract int getMaxHp();

    /** @param attacker {@code null} for nobody, here and below */
    public abstract double getPDef(@Nullable Damageable attacker);

    public abstract double getMDef(@Nullable Damageable attacker, @Nullable Skill skill);

    /** What a shield adds when it blocks. */
    public abstract int getShldDef();

    public abstract int getEvasionRate(@Nullable Damageable attacker);

    public abstract int getDefenseElementValue(byte element);

    public abstract double calcStat(Stat stat, double base, @Nullable Damageable target, @Nullable Skill skill);
}
