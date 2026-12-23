/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.effects;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.util.StatSet;

/** Damage done at once, to a creature or to a door. It is not started when {@link BuffInfo#mayDamage()} says no. */
public abstract class DamageEffect extends AbstractEffect {
    protected DamageEffect(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    /** Whether the target does not get out of its way. */
    protected boolean lands(Creature effector, Damageable target, Skill skill) {
        return true;
    }

    protected abstract void hurt(Creature effector, Damageable target, Skill skill);

    /** Magic that some turn back on the caster. */
    protected static void hurtByMagic(Creature effector, Damageable target, int damage, Skill skill, boolean critical) {
        if (damage <= 0) {
            return;
        }
        Damage.disturb(target, damage);
        final boolean turnedBack = target.calcStat(Stat.VENGEANCE_SKILL_MAGIC_DAMAGE, 0, target, skill)
                > ClockBridge.random().nextInt(100);
        if (turnedBack && (target instanceof Creature defender)) {
            Damage.strike(effector, damage, defender, skill);
            Damage.announce(effector, damage, defender, skill, critical, false);
            return;
        }
        Damage.strike(target, damage, effector, skill);
        Damage.announce(target, damage, effector, skill, critical, false);
        effector.sendDamageMessage(target, damage, critical, false, false);
    }

    @Override
    public final boolean calcSuccess(Creature effector, Creature effected, Skill skill) {
        return lands(effector, effected, skill);
    }

    @Override
    public final void onStart(Creature effector, Creature effected, Skill skill) {
        hurt(effector, effected, skill);
    }

    @Override
    public final void onDoor(Creature effector, Door door, Skill skill) {
        if (lands(effector, door, skill)) {
            hurt(effector, door, skill);
        }
    }

    @Override
    public final boolean isInstant() {
        return true;
    }
}
