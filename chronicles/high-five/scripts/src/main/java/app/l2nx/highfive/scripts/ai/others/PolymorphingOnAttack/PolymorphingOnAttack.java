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
package app.l2nx.highfive.scripts.ai.others.PolymorphingOnAttack;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Some monsters become a stronger one while they are struck.
 *
 * @author Slyce
 */
@RequiredArgsConstructor
public final class PolymorphingOnAttack implements Script {
    private static final List<NpcStringId> FIRST_WORDS = List.of(
            NpcStringId.ENOUGH_FOOLING_AROUND_GET_READY_TO_DIE,
            NpcStringId.YOU_IDIOT_I_VE_JUST_BEEN_TOYING_WITH_YOU,
            NpcStringId.NOW_THE_FUN_STARTS);
    private static final List<NpcStringId> SECOND_WORDS = List.of(
            NpcStringId.I_MUST_ADMIT_NO_ONE_MAKES_MY_BLOOD_BOIL_QUITE_LIKE_YOU_DO,
            NpcStringId.NOW_THE_BATTLE_BEGINS,
            NpcStringId.WITNESS_MY_TRUE_POWER);
    private static final List<NpcStringId> THIRD_WORDS = List.of(
            NpcStringId.PREPARE_TO_DIE,
            NpcStringId.I_LL_DOUBLE_MY_STRENGTH,
            NpcStringId.YOU_HAVE_MORE_SKILL_THAN_I_THOUGHT);
    private static final List<NpcStringId> SILENT = List.of();

    /** By the NPC that changes. */
    private static final Map<Integer, Change> CHANGES = Map.ofEntries(
            // Fallen Orc Shaman, Sharp Talon Tiger
            Map.entry(21258, new Change(21259, 100, 100, SILENT)),
            // Ol Mahum Transcender
            Map.entry(21261, new Change(21262, 100, 20, FIRST_WORDS)),
            Map.entry(21262, new Change(21263, 100, 10, SECOND_WORDS)),
            Map.entry(21263, new Change(21264, 100, 5, THIRD_WORDS)),
            // Cave Ant Larva, Cave Ant, Cave Ant Soldier, Cave Noble Ant
            Map.entry(21265, new Change(21271, 100, 33, FIRST_WORDS)),
            Map.entry(21266, new Change(21269, 100, 100, SILENT)),
            Map.entry(21267, new Change(21270, 100, 100, SILENT)),
            Map.entry(21271, new Change(21272, 66, 10, SECOND_WORDS)),
            Map.entry(21272, new Change(21273, 33, 5, THIRD_WORDS)),
            // Those of Splendor
            Map.entry(21521, new Change(21522, 100, 30, SILENT)),
            Map.entry(21524, new Change(21525, 100, 30, SILENT)),
            Map.entry(21527, new Change(21528, 100, 30, SILENT)),
            Map.entry(21531, new Change(21658, 100, 30, SILENT)),
            Map.entry(21533, new Change(21534, 100, 30, SILENT)),
            Map.entry(21537, new Change(21538, 100, 30, SILENT)),
            Map.entry(21539, new Change(21540, 100, 30, SILENT)));

    private static final int HATE = 500;

    private final Speech speech;
    private final Spawns spawns;
    private final NpcAi ai;

    /**
     * @param health at most so much, in percent
     * @param chance with each blow, in percent
     */
    private record Change(int into, int health, int chance, List<NpcStringId> words) {}

    @Override
    public void register(ScriptRegistration on) {
        CHANGES.forEach((npcId, change) -> on.npc(npcId).attack(attack -> struck(attack, change)));
    }

    private void struck(Attack attack, Change change) {
        final Npc npc = attack.npc();
        if (!npc.isSpawned()
                || npc.isDead()
                || (npc.getCurrentHp() > ((npc.getMaxHp() * change.health()) / 100.0))
                || (ClockBridge.random().nextInt(100) >= change.chance())) {
            return;
        }
        if (!change.words().isEmpty()) {
            speech.say(
                    npc,
                    change.words()
                            .get(ClockBridge.random().nextInt(change.words().size())));
        }
        spawns.despawn(npc);
        final Location place = new Location(npc.getX(), npc.getY(), npc.getZ() + 20, npc.getHeading());
        ai.attack(spawns.spawn(change.into(), place, 0, false, true), attack.attacker(), HATE);
    }
}
