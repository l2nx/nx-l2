/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.areas.DenOfEvil.FrightenedRagnaOrc;
import app.l2nx.highfive.scripts.ai.areas.PaganTemple.AndreasVanHalter;
import app.l2nx.highfive.scripts.ai.others.BlackdaggerWing.BlackdaggerWing;
import app.l2nx.highfive.scripts.ai.others.BleedingFly.BleedingFly;
import app.l2nx.highfive.scripts.ai.others.CrimsonHatuOtis.CrimsonHatuOtis;
import app.l2nx.highfive.scripts.ai.others.DustRider.DustRider;
import app.l2nx.highfive.scripts.ai.others.EmeraldHorn.EmeraldHorn;
import app.l2nx.highfive.scripts.ai.others.MuscleBomber.MuscleBomber;
import app.l2nx.highfive.scripts.ai.others.ShadowSummoner.ShadowSummoner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A script hears of the blow that kills when the NPC is dead already: the corpse stays where it fell. */
// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlowThatKillsTest {
    private final Npc npc = mock(Npc.class);

    @ParameterizedTest
    @ValueSource(
            classes = {
                BlackdaggerWing.class,
                BleedingFly.class,
                DustRider.class,
                EmeraldHorn.class,
                MuscleBomber.class,
                ShadowSummoner.class
            })
    void onAttack_shouldLeaveTheDeadFarFromHome(Class<? extends Script> type) {
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getX()).thenReturn(100_000);
        when(npc.getSpawn()).thenReturn(spawn);
        when(npc.isDead()).thenReturn(true);

        hit(type);

        verify(npc, never()).teleToLocation(anyInt(), anyInt(), anyInt());
    }

    @Test
    void onAttack_shouldLeaveTheDeadBelowTheFloorOfTheTemple() {
        when(npc.getId()).thenReturn(29_062);
        when(npc.getZ()).thenReturn(-11_000);
        when(npc.isDead()).thenReturn(true);

        hit(AndreasVanHalter.class);

        verify(npc, never()).teleToLocation(any(Location.class), anyBoolean());
    }

    /** They ask for their life, or threaten, at a part of their HP that the blow has gone past. */
    @ParameterizedTest
    @ValueSource(classes = {FrightenedRagnaOrc.class, CrimsonHatuOtis.class})
    void onAttack_shouldLeaveTheDeadSilent(Class<? extends Script> type) {
        when(npc.isScriptValue(1)).thenReturn(true);
        when(npc.getMaxHp()).thenReturn(100);
        when(npc.isDead()).thenReturn(true);

        hit(type);

        verify(npc, never()).say(any(), any(NpcStringId.class));
    }

    private void hit(Class<? extends Script> type) {
        final Script script = mock(type, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> script.onAttack(npc, mock(Player.class), 1, false));
    }
}
