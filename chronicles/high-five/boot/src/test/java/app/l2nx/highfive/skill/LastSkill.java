/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static java.util.Objects.requireNonNull;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.skill.Skill;
import org.springframework.test.util.ReflectionTestUtils;

/** Lets a creature have cast a skill without a cast. */
public final class LastSkill {
    private LastSkill() {}

    public static void set(Creature creature, Skill skill) {
        // By the key of Casts: a key of our own would find another component.
        final RunningCasts running = ReflectionTestUtils.invokeMethod(Casts.class, "attached", creature);
        requireNonNull(running).lastMain = skill;
        if (Casts.lastSkillOf(creature) != skill) {
            throw new IllegalStateException("Casts does not see the last skill of " + creature);
        }
    }
}
