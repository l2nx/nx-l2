/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class NeighboursTest {
    private static final int RECRUIT = 22_782;
    private static final int SOLDIER = 22_783;

    @Test
    void of_shouldBeTheLivingOnesOfTheKinds_inTheSameReflection() {
        final Npc chief = npc(RECRUIT, 0);
        final Npc recruit = npc(RECRUIT, 0);
        final Npc soldier = npc(SOLDIER, 0);
        final Npc dead = npc(RECRUIT, 0);
        when(dead.isDead()).thenReturn(true);
        final Npc elsewhere = npc(RECRUIT, 5);
        final Npc stranger = npc(20_001, 0);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getVisibleObjectsInRange(chief, Npc.class, 1_500))
                    .thenReturn(List.of(chief, recruit, soldier, dead, elsewhere, stranger));

            assertThat(new Neighbours().of(chief, 1_500, RECRUIT, SOLDIER)).containsExactly(recruit, soldier);
        }
    }

    private static Npc npc(int id, int reflection) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        when(npc.getInstanceId()).thenReturn(reflection);
        return npc;
    }
}
