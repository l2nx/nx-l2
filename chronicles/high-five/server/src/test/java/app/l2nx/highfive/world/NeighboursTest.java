/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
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

    @Test
    void nearest_shouldBeTheNearestInViewThatFits_orNobody() {
        final Npc guard = npc(RECRUIT, 0);
        final Monster near = mock(Monster.class);
        final Predicate<Monster> alive = monster -> !monster.isDead();

        try (MockedStatic<World> world = mockStatic(World.class)) {
            assertThat(new Neighbours().nearest(guard, Monster.class, alive)).isNull();

            world.when(() -> World.getNearestVisibleObject(guard, Monster.class, alive))
                    .thenReturn(near);
            assertThat(new Neighbours().nearest(guard, Monster.class, alive)).isSameAs(near);
        }
    }

    @Test
    void anyPlayer_shouldBeOneWithWhomAFightMayBegin() {
        final Npc guard = npc(RECRUIT, 0);
        final Player arrived = mock(Player.class);
        final Player fighter = mock(Player.class);
        when(guard.isLeavingAlone(arrived)).thenReturn(true);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getFirstVisibleObjectInRange(eq(guard), eq(Player.class), eq(500), any()))
                    .thenAnswer(call -> Stream.of(arrived, fighter)
                            .filter(call.<Predicate<Player>>getArgument(3))
                            .findFirst()
                            .orElse(null));

            assertThat(new Neighbours().anyPlayer(guard, 500)).isSameAs(fighter);
        }
    }

    private static Npc npc(int id, int reflection) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        when(npc.getInstanceId()).thenReturn(reflection);
        return npc;
    }
}
