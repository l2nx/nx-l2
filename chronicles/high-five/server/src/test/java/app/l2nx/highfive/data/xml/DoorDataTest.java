/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.geo.ClosedDoor;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class DoorDataTest {
    @Test
    void anyDoorBarsTheWay_shouldNotAskAboutTheDoorAttacked() {
        final Door gate = mock(Door.class);
        final WorldRegion region = mock(WorldRegion.class);
        when(region.anyDoor(any()))
                .thenAnswer(call -> call.<Predicate<Door>>getArgument(0).test(gate));
        final DoorData doors = mock(DoorData.class, CALLS_REAL_METHODS);
        final GeoPoint from = new GeoPoint(0, 0, 0);
        final GeoPoint to = new GeoPoint(100, 0, 0);

        try (MockedStatic<World> world = mockStatic(World.class);
                MockedStatic<ClosedDoor> closed = mockStatic(ClosedDoor.class)) {
            world.when(() -> World.findRegion(anyInt(), anyInt(), anyInt())).thenReturn(region);
            closed.when(() -> ClosedDoor.barsTheWay(gate, from, to, 0)).thenReturn(true);

            assertThat(doors.anyDoorBarsTheWay(from, to, 0, null)).isTrue();
            assertThat(doors.anyDoorBarsTheWay(from, to, 0, gate)).isFalse();
        }
    }
}
