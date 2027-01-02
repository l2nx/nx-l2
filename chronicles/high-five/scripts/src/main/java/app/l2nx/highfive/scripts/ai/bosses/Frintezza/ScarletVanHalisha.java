/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.ai.bosses.Frintezza;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * How Scarlet van Halisha chooses whom she strikes and with what, in both her shapes.
 *
 * @author Micr0, Zerox, Mobius
 */
@Component
@RequiredArgsConstructor
class ScarletVanHalisha {
    private static final int FIRST_SHAPE = 29046;

    private static final int DAEMON_ATTACK = 5014;
    private static final int DAEMON_CHARGE = 5015;
    private static final int YOKE = 5016;
    private static final int DAEMON_FIELD = 5018;
    private static final int DAEMON_DRAIN = 5019;
    /** How near somebody has to be when she decides for the skill. */
    private static final Map<Integer, Integer> REACHES =
            Map.of(DAEMON_ATTACK, 150, DAEMON_CHARGE, 400, YOKE, 200, DAEMON_FIELD, 550, DAEMON_DRAIN, 550);

    private static final int CHANCE_OF_ANOTHER_SKILL = 30;
    private static final int WEAK_HATE = 1;
    private static final Duration BETWEEN_TWO_ACTS = Duration.ofMillis(500);
    /** For the two skills that strike everybody around her. */
    private static final Duration REST_OF_THE_FIELD = Duration.ofMinutes(1);

    private final Timers timers;
    private final Neighbours neighbours;
    private final Movements movements;
    private final NpcAi ai;
    private final Casting casting;
    private final ScriptState<Aim> aims = ScriptState.of(Aim.class, Aim::new);

    private static final class Aim {
        private boolean isFighting;
        /** 0 for nobody. */
        private int targetHandle;

        private SkillHolder skill;
        private long lastField;
    }

    /** @param raid those who may be struck, asked anew each time */
    void fight(Npc her, Function<Npc, List<Player>> raid) {
        final Aim aim = aims.of(her);
        if (!aim.isFighting) {
            aim.isFighting = true;
            timers.with(her).every(BETWEEN_TWO_ACTS, () -> act(her, raid));
        }
    }

    void act(Npc her, Function<Npc, List<Player>> raid) {
        if (her.isDead() || her.isInvul() || her.isCastingNow()) {
            return;
        }
        final Aim aim = aims.of(her);
        Player target = targetOf(aim);
        if ((target == null) || her.isLeavingAlone(target) || (random().nextInt(100) < CHANCE_OF_ANOTHER_SKILL)) {
            aim.skill = chooseSkill(her, aim);
            target = chooseTarget(her, raid.apply(her), aim);
        }
        if ((target == null) || her.isPhysicalMuted()) {
            return;
        }

        if (LocationUtil.checkIfInRange(aim.skill.getSkill().getCastRange(), her, target, true)) {
            aim.targetHandle = 0;
            movements.stay(her);
            casting.cast(her, target, aim.skill);
        } else {
            ai.attack(her, target, WEAK_HATE);
        }
    }

    /** @return {@code null} when she has to choose another one */
    private static Player targetOf(Aim aim) {
        final Player target = World.getPlayer(aim.targetHandle);
        return (target == null) || target.isDead() ? null : target;
    }

    private Player chooseTarget(Npc her, List<Player> raid, Aim aim) {
        final int reach = REACHES.get(aim.skill.getSkillId());
        final List<Player> near = raid.stream()
                .filter(player -> !player.isDead() && !player.isInvisible() && !her.isLeavingAlone(player))
                .filter(player -> LocationUtil.checkIfInRange(reach, her, player, true))
                .filter(player -> neighbours.canSee(her, player))
                .toList();
        final Player target = near.isEmpty() ? null : near.get(random().nextInt(near.size()));
        aim.targetHandle = target == null ? 0 : target.getObjectId();
        return target;
    }

    /** Each chance is drawn only when the one before has failed. */
    private static SkillHolder chooseSkill(Npc her, Aim aim) {
        if (her.getId() == FIRST_SHAPE) {
            if (isDrawn(10)) {
                return new SkillHolder(DAEMON_CHARGE, 2);
            } else if (isDrawn(10)) {
                return new SkillHolder(DAEMON_CHARGE, 5);
            }
            return isDrawn(2) ? new SkillHolder(YOKE, 1) : new SkillHolder(DAEMON_ATTACK, 2);
        }

        if (isDrawn(10)) {
            return new SkillHolder(DAEMON_CHARGE, 3);
        } else if (isDrawn(10)) {
            return new SkillHolder(DAEMON_CHARGE, 6);
        } else if (isDrawn(10)) {
            return new SkillHolder(DAEMON_CHARGE, 2);
        }
        final long now = ClockBridge.gameMillis();
        if ((now - aim.lastField) > REST_OF_THE_FIELD.toMillis()) {
            if (isDrawn(10)) {
                aim.lastField = now;
                return new SkillHolder(DAEMON_DRAIN, 1);
            } else if (isDrawn(10)) {
                aim.lastField = now;
                return new SkillHolder(DAEMON_FIELD, 1);
            }
        }
        return isDrawn(2) ? new SkillHolder(YOKE, 1) : new SkillHolder(DAEMON_ATTACK, 3);
    }

    private static boolean isDrawn(int percent) {
        return random().nextInt(100) < percent;
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
