/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.world.casting.PressedSkills;
import java.util.List;
import java.util.concurrent.ScheduledFuture;

/** One use of a skill from its start to its end, or a wait in which the creature counts as casting. */
final class Cast {
    final Creature caster;
    /** {@code null} for a gesture held without a skill. */
    final Skill skill;
    /** Runs beside whatever else the creature does. */
    final boolean beside;
    /** What the player pressed, {@code null} for who is not a player or was made to cast. */
    final SkillUseHolder press;

    /** Both casts of the caster, once this one is among them. */
    RunningCasts running;

    List<WorldObject> targets = List.of();
    int millis;
    /** The game tick up to which damage may break it. */
    int breakableUntilTick;

    /** A gesture that keeps every skill turned off while it lasts. */
    boolean held;

    boolean shown;
    boolean channelled;
    boolean worked;
    boolean ended;
    ScheduledFuture<?> timer;

    Cast(Creature caster, Skill skill, boolean beside) {
        this.caster = caster;
        this.skill = skill;
        this.beside = beside;
        press = (!beside && (caster instanceof Player player)) ? PressedSkills.current(player) : null;
    }

    /** Drops the targets that left the world or went to another instance; {@code true} when the cast has nothing left to do. */
    boolean hasLostItsTargets() {
        boolean lost = false;
        for (WorldObject target : targets) {
            lost |= !caster.isInWorldWith(target);
        }
        if (!lost) {
            return false;
        }
        targets = targets.stream().filter(caster::isInWorldWith).toList();
        return targets.isEmpty() && !CastTargets.worksWithNobody(skill);
    }
}
