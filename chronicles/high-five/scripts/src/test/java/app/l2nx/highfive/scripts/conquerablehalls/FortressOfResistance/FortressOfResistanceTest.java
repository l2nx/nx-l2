/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls.FortressOfResistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallBattle;
import app.l2nx.highfive.mechanics.siege.clanhalls.HallSieges;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortressOfResistanceTest {
    private static final int NURKA = 35375;
    private static final int HANDLE = 7;

    @ParameterizedTest(name = "a roll of {0}")
    @CsvSource({"0, 45109", "29, 45109", "30, 47653", "69, 47653", "70, 47247", "99, 47247"})
    void nurka_shouldComeToOneOfHisThreePlaces(int roll, int x) {
        assertThat(FortressOfResistance.placeOfNurka(roll).getX()).isEqualTo(x);
    }

    /** The battle of a siege is made when it begins. */
    @Test
    void nurka_shouldComeWithTheSiege_andLeaveWithItsEnd() {
        final HallSieges sieges = mock(HallSieges.class);
        final Spawns spawns = mock(Spawns.class);
        final Npc nurka = mock(Npc.class);
        when(nurka.getObjectId()).thenReturn(HANDLE);
        when(nurka.getId()).thenReturn(NURKA);
        when(spawns.spawn(eq(NURKA), any())).thenReturn(nurka);
        new FortressOfResistance(sieges, spawns);
        final ArgumentCaptor<Supplier<HallBattle>> battles = ArgumentCaptor.captor();
        verify(sieges).of(eq(ClanHallSiege.FORTRESS_OF_RESISTANCE), any(), any(), battles.capture());
        verifyNoInteractions(spawns);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.findObject(HANDLE)).thenReturn(nurka);
            WorldLoopExtension.runInPass(() -> {
                final HallBattle battle = battles.getValue().get();
                verify(spawns).spawn(eq(NURKA), any());

                battle.ends();
            });
        }

        verify(spawns).despawn(nurka);
    }
}
