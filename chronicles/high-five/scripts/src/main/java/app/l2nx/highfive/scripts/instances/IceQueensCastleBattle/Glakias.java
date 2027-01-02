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
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Seconds;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** How the captain of the knights fights. */
@Component
@RequiredArgsConstructor
class Glakias {
    private static final SkillHolder POWER_STRIKE = new SkillHolder(6293, 1);
    private static final SkillHolder LEADERS_ROAR = new SkillHolder(6294, 1);
    private static final SkillHolder POINT_TARGET = new SkillHolder(6295, 1);
    private static final SkillHolder RUSH = new SkillHolder(6296, 1);
    private static final SkillHolder CYLINDER_THROW = new SkillHolder(6297, 1);
    private static final SkillHolder CANCEL_TARGET = new SkillHolder(4618, 1);

    /**
     * @param chance out of 10,000; the next row is asked only when it is missed, and a hit without a cast is spent
     * @param oneIn so often it is meant for who struck, else for whom he hates most
     */
    private record Answer(int chance, SkillHolder skill, int oneIn) {}

    private static final List<Answer> ANSWERS = List.of(
            new Answer(2_500, POWER_STRIKE, 4),
            new Answer(1_500, POINT_TARGET, 2),
            new Answer(1_500, CYLINDER_THROW, 2));

    private static final List<NpcStringId> SHOUTS = List.of(
            NpcStringId.ARCHER_GIVE_YOUR_BREATH_FOR_THE_INTRUDER,
            NpcStringId.MY_KNIGHTS_SHOW_YOUR_LOYALTY,
            NpcStringId.I_CAN_TAKE_IT_NO_LONGER,
            NpcStringId.ARCHER_HEED_MY_CALL);
    private static final int BREATHS = 3;

    private static final int REACH = 1_000;
    private static final double NEARLY_DEAD = 0.02;
    private static final Duration UNTIL_HE_ANSWERS = Duration.ofSeconds(5);
    private static final Seconds UNTIL_THE_ROAR = new Seconds(5, 30);
    private static final Duration UNTIL_THE_NEXT_ROAR = Duration.ofSeconds(30);
    private static final Duration BETWEEN_TWO_CHOICES = Duration.ofSeconds(25);
    private static final Duration UNTIL_THE_FIRST_RUSH = Duration.ofSeconds(5);
    private static final Duration BETWEEN_TWO_RUSHES = Duration.ofSeconds(10);
    private static final Duration UNTIL_THE_SHOUT = Duration.ofMinutes(1);

    private final CastleRuns runs;
    private final IceHall hall;
    private final Timers timers;
    private final Neighbours neighbours;
    private final NpcAi ai;
    private final Casting casting;
    private final Speech speech;
    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean answers;
        private boolean begun;
        /** Nearly dead once: from then on he fights no more. */
        private boolean done;
    }

    void register(ScriptRegistration on) {
        runs.npc(on, Run.Mode.EASY.glakias, Run.Mode.HARD.glakias).attack(this::struck);
    }

    /** He has just come. */
    void appear(Npc glakias) {
        final Fight fight = fights.of(glakias);
        timers.with(glakias).after(UNTIL_HE_ANSWERS, () -> fight.answers = true);
    }

    private void struck(Attack blow) {
        final Npc glakias = blow.npc();
        final Fight fight = fights.of(glakias);
        if (glakias.isDead()) {
            return;
        }
        if (glakias.getCurrentHp() < (glakias.getMaxHp() * NEARLY_DEAD)) {
            fight.done = true;
            casting.cast(glakias, blow.player(), CANCEL_TARGET);
        } else if (fight.answers && !fight.done) {
            if (!fight.begun) {
                fight.begun = true;
                begin(glakias, fight);
            }
            answer(glakias, blow.player());
        }
    }

    private void begin(Npc glakias, Fight fight) {
        final TimerScope time = timers.with(glakias);
        time.after(UNTIL_THE_ROAR.draw(), () -> roar(glakias, time));
        time.every(BETWEEN_TWO_CHOICES, () -> chooseAnew(glakias));
        time.every(UNTIL_THE_FIRST_RUSH, BETWEEN_TWO_RUSHES, () -> rush(glakias));
        time.after(UNTIL_THE_SHOUT, () -> shout(glakias, fight));
    }

    private void roar(Npc glakias, TimerScope time) {
        if (isFreeFor(glakias, LEADERS_ROAR)) {
            casting.cast(glakias, glakias, LEADERS_ROAR);
        } else {
            time.after(UNTIL_THE_NEXT_ROAR, () -> roar(glakias, time));
        }
    }

    private void chooseAnew(Npc glakias) {
        ai.forgetHate(glakias);
        neighbours.forEach(
                glakias, REACH, Player.class, player -> ai.hate(glakias, player, random().nextInt(10_000, 20_001)));
    }

    private void rush(Npc glakias) {
        if ((random().nextInt(2) != 0) || glakias.isCastingNow()) {
            return;
        }
        final Creature enemy = enemyInReach(glakias);
        if (enemy != null) {
            casting.cast(glakias, enemy, RUSH);
        }
    }

    private void shout(Npc glakias, Fight fight) {
        if (fight.done || glakias.isDead() || !runs.of(glakias).isInAnAct()) {
            return;
        }
        runs.show(glakias, NpcStringId.THE_SPACE_FEELS_LIKE_ITS_GRADUALLY_STARTING_TO_SHAKE);
        final NpcStringId line = SHOUTS.get(random().nextInt(SHOUTS.size()));
        speech.sayInShoutChat(glakias, line);
        if (line == NpcStringId.ARCHER_HEED_MY_CALL) {
            final Creature enemy = ai.enemyOf(glakias);
            for (int i = 0; i < BREATHS; i++) {
                hall.callABreath(glakias, enemy);
            }
        }
    }

    private void answer(Npc glakias, Player player) {
        ANSWERS.stream()
                .filter(answer -> random().nextInt(10_000) < answer.chance())
                .findFirst()
                .ifPresent(answer -> {
                    final Creature target = random().nextInt(answer.oneIn()) == 0 ? player : enemyInReach(glakias);
                    if ((target != null) && isFreeFor(glakias, answer.skill())) {
                        casting.cast(glakias, target, answer.skill());
                    }
                });
    }

    private boolean isFreeFor(Npc glakias, SkillHolder skill) {
        return casting.canCast(glakias, skill) && !glakias.isCastingNow();
    }

    /** @return whom he hates most, {@code null} when that one is dead or too far away */
    private Creature enemyInReach(Npc glakias) {
        final Creature enemy = ai.enemyOf(glakias);
        return (enemy != null) && !enemy.isDead() && (glakias.calculateDistance3D(enemy) < REACH) ? enemy : null;
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
