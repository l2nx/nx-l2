/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What a Beleth casts, the true one as well as a false one, and at what.
 *
 * @author Treat, Sahar
 */
@Component
@RequiredArgsConstructor
class BelethSkills {
    private static final SkillHolder BLEED = new SkillHolder(5495, 1);
    private static final SkillHolder FIREBALL = new SkillHolder(5496, 1);
    private static final SkillHolder HORN_OF_RISING = new SkillHolder(5497, 1);
    private static final SkillHolder LIGHTENING = new SkillHolder(5499, 1);

    private static final int REACH_OF_THE_FIREBALL = 890;
    private static final int FIREBALL_AT_AN_ATTACKER = 900;
    private static final int FIREBALL_AT_ANYBODY = 950;
    private static final int FAR_FROM_THE_ATTACKER = 500;
    private static final int BESIDE_HIM = 200;
    private static final int NEAR_WHEN_HE_COMES = 300;

    private final Timers timers;
    private final Neighbours neighbours;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;

    void appear(Npc beleth) {
        movements.run(beleth);
        if (isFree(beleth) && (neighbours.anyPlayer(beleth, NEAR_WHEN_HE_COMES) != null) && isDrawn(60)) {
            casting.cast(beleth, BLEED);
        }
    }

    /** @param allBeleths who are in the chamber: a blow at one of them may bring the fire of all */
    void answer(Attack hit, List<Npc> allBeleths) {
        if (isDrawn(40)) {
            return;
        }
        final Npc struck = hit.npc();
        final Player attacker = hit.player();
        if (!LocationUtil.checkIfInRange(FAR_FROM_THE_ATTACKER, struck, attacker, false) || isDrawn(80)) {
            allBeleths.stream()
                    .filter(BelethSkills::isFree)
                    .filter(one -> LocationUtil.checkIfInRange(FIREBALL_AT_AN_ATTACKER, one, attacker, false))
                    .forEach(one -> casting.cast(one, attacker, FIREBALL));
        } else if (isFree(struck)) {
            if (neighbours.anyPlayer(struck, BESIDE_HIM) != null) {
                casting.cast(struck, LIGHTENING);
            } else {
                ai.forgetHate(struck);
            }
        }
    }

    void punishAHeal(SkillSeen seen) {
        if (isFree(seen.npc()) && seen.skill().hasEffectType(EffectType.HEAL) && isDrawn(80)) {
            casting.cast(seen.npc(), seen.caster(), HORN_OF_RISING);
        }
    }

    void meet(Approach approach) {
        final Npc beleth = approach.npc();
        if (isFree(beleth) && isDrawn(40) && (neighbours.anyPlayer(beleth, BESIDE_HIM) != null)) {
            casting.cast(beleth, BLEED);
        }
    }

    void goOn(Cast cast) {
        final Npc beleth = cast.npc();
        if (!isFree(beleth)) {
            return;
        }
        final Player target = cast.target();
        if ((target != null) && !target.isDead()) {
            burn(beleth, target);
            return;
        }

        if (isDrawn(40) && (neighbours.anyPlayer(beleth, BESIDE_HIM) != null)) {
            casting.cast(beleth, LIGHTENING);
            return;
        }
        final Player another = neighbours.anyPlayer(beleth, FIREBALL_AT_ANYBODY);
        if (another != null) {
            casting.cast(beleth, another, FIREBALL);
        } else {
            ai.forgetHate(beleth);
        }
    }

    /** He runs after one who is too far, and casts when he should have come near enough. */
    private void burn(Npc beleth, Player target) {
        final double tooFar = beleth.calculateDistance2D(target) - REACH_OF_THE_FIREBALL;
        if (tooFar <= 0) {
            casting.cast(beleth, target, FIREBALL);
        } else if (!beleth.isMovementDisabled()) {
            movements.follow(beleth, target);
            final double speed = beleth.isRunning() ? beleth.getRunSpeed() : beleth.getWalkSpeed();
            timers.with(beleth, target).after(Duration.ofMillis((long) ((tooFar / speed) * 1_000)), () -> {
                if (isFree(beleth)) {
                    casting.cast(beleth, target, FIREBALL);
                }
            });
        }
    }

    /** Those of a scene do nothing by themselves. */
    private static boolean isFree(Npc beleth) {
        return !beleth.isDead() && !beleth.isCastingNow() && !beleth.isCoreAIDisabled();
    }

    private static boolean isDrawn(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }
}
