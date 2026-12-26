/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.SiegeGuards;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeGuardsTest {
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);

    /** One NPC of each attack type of the data, and at least one of each list. */
    @ParameterizedTest(name = "{0} with {1} keeps its place: {2}")
    @CsvSource({
        "35064, SWORD, false",
        "35016, POLE, false",
        "35012, BOW, true",
        "35013, BLUNT, true",
        "35671, FIST, true",
    })
    void spawn_shouldForbidToWander_andHoldWhoFightsWithNeitherSwordNorPole(
            int npcId, WeaponType attack, boolean keepsItsPlace) {
        try (ScriptPlay play = new ScriptPlay(new SiegeGuards(ai, movements))) {
            final Npc guard = play.npc(npcId);
            guard.getTemplate().set(new StatSet(Map.of("id", npcId, "baseHpMax", 1_000, "baseAtkType", attack)));

            play.spawn(guard);

            verify(ai).letWander(guard, false);
            verify(movements, times(keepsItsPlace ? 1 : 0)).immobilize(guard);
        }
    }
}
