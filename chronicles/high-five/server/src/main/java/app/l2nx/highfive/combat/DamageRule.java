/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;

/** Of a target that decides for itself who can hurt it, and how much: a wall, a flag of a siege. */
public interface DamageRule {
    /**
     * @param attacker {@code null} for nobody
     * @param overTime a wound that goes on, not a blow
     * @param skill {@code null} for a plain blow
     */
    boolean canBeHurtBy(Creature attacker, boolean overTime, Skill skill);

    default double takenOf(double damage) {
        return damage;
    }

    /** After a blow or a skill, not after a wound that goes on. */
    default void struck() {}
}
