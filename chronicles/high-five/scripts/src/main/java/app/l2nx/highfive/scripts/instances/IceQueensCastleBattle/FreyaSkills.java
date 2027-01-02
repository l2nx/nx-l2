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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MountType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What Freya answers a blow with, on her throne and as she herself. */
@Component
@RequiredArgsConstructor
class FreyaSkills {
    private static final int FREYA_ON_THE_THRONE = 29177;
    private static final SkillHolder HINDER_STRIDER = new SkillHolder(4258, 1);
    private static final SkillHolder ICE_BALL = new SkillHolder(6278, 1);
    private static final SkillHolder SUMMON_SPIRITS = new SkillHolder(6277, 1);
    private static final SkillHolder ATTACK_NEARBY_RANGE = new SkillHolder(6279, 1);
    private static final SkillHolder REFLECT_MAGIC = new SkillHolder(6282, 1);
    private static final int REACH = 800;

    /** @param chance out of 10,000; the next row is asked only when it is missed, and a hit without a cast is spent */
    private record Answer(int chance, SkillHolder skill, boolean onHerself) {}

    private static final List<Answer> ON_THE_THRONE = List.of(
            new Answer(3_333, ICE_BALL, false),
            new Answer(800, SUMMON_SPIRITS, false),
            new Answer(1_500, ATTACK_NEARBY_RANGE, true));
    private static final List<Answer> HERSELF = List.of(
            new Answer(3_333, ICE_BALL, false),
            new Answer(1_333, SUMMON_SPIRITS, false),
            new Answer(1_500, ATTACK_NEARBY_RANGE, true),
            new Answer(1_333, REFLECT_MAGIC, true));

    private final NpcAi ai;
    private final Casting casting;

    void answer(Attack blow) {
        final Npc freya = blow.npc();
        final Player player = blow.player();
        if (freya.isDead()) {
            return;
        }
        if ((Mounts.typeOf(player) == MountType.STRIDER)
                && !player.isAffectedBySkill(HINDER_STRIDER.getSkillId())
                && isFreeFor(freya, HINDER_STRIDER)) {
            casting.cast(freya, player, HINDER_STRIDER);
        }

        final List<Answer> answers = freya.getId() == FREYA_ON_THE_THRONE ? ON_THE_THRONE : HERSELF;
        answers.stream()
                .filter(answer -> random().nextInt(10_000) < answer.chance())
                .findFirst()
                .ifPresent(answer -> cast(freya, player, answer));
    }

    private boolean isFreeFor(Npc freya, SkillHolder skill) {
        return casting.canCast(freya, skill) && !freya.isCastingNow();
    }

    private void cast(Npc freya, Player player, Answer answer) {
        final SkillHolder skill = answer.skill();
        final Creature target = answer.onHerself() ? freya : enemyOf(freya, player);
        if ((target == null) || !isFreeFor(freya, skill)) {
            return;
        }
        if (!answer.onHerself() || !freya.isAffectedBySkill(skill.getSkillId())) {
            casting.cast(freya, target, skill);
        }
    }

    /** @return one in two the player who struck, else whom she hates most; {@code null} when that one is not to be reached */
    private Creature enemyOf(Npc freya, Player player) {
        if (random().nextInt(2) == 0) {
            return freya.calculateDistance3D(player) <= REACH ? player : null;
        }
        final Creature hated = ai.enemyOf(freya);
        return (hated != null) && !hated.isDead() && (freya.calculateDistance3D(hated) <= REACH) ? hated : null;
    }

    private static RandomGenerator random() {
        return ClockBridge.random();
    }
}
