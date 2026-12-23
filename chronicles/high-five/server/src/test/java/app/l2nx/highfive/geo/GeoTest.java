/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.classic.ClassicGeoEngine;
import app.l2nx.engine.geo.classic.ClassicGeoSettings;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GeoTest {
    private static final int INSTANCE = 300_000;
    // The door is a square from (90, -20) to (110, 20) across the line from the creature to the target.
    private static final int[] DOOR_X = {90, 110, 110, 90};
    private static final int[] DOOR_Y = {-20, -20, 20, 20};

    @TempDir
    private Path noTiles;

    private final Creature creature = creature(0, INSTANCE);
    private final Creature target = creature(200, INSTANCE);
    private final Door door = mock(Door.class);

    @BeforeEach
    void closeTheDoor() {
        when(door.getInstanceId()).thenReturn(INSTANCE);
        when(door.checkCollision()).thenReturn(true);
        when(door.getZMin()).thenReturn(-100);
        when(door.getZMax()).thenReturn(100);
        for (int corner = 0; corner < DOOR_X.length; corner++) {
            when(door.getX(corner)).thenReturn(DOOR_X[corner]);
            when(door.getY(corner)).thenReturn(DOOR_Y[corner]);
        }
    }

    private static Creature creature(int x, int instanceId) {
        final Creature creature = mock(Creature.class);
        when(creature.getX()).thenReturn(x);
        when(creature.getInstanceId()).thenReturn(instanceId);
        return creature;
    }

    /** Runs the body in a world without geodata, where only the door of the instance stands in the way. */
    private <T> T inInstance(Supplier<T> body) {
        return WorldLoopExtension.callInPass(() -> {
            final Instance instance = mock(Instance.class);
            when(instance.anyDoor(any()))
                    .thenAnswer(call -> call.<Predicate<Door>>getArgument(0).test(door));
            final InstanceManager instances = mock(InstanceManager.class);
            when(instances.getInstance(INSTANCE)).thenReturn(instance);
            final Geodata geodata = Geodata.load(noTiles);
            try (MockedStatic<InstanceManager> manager = mockStatic(InstanceManager.class);
                    MockedStatic<DoorData> doors = mockStatic(DoorData.class);
                    MockedStatic<FenceData> fences = mockStatic(FenceData.class)) {
                manager.when(InstanceManager::getInstance).thenReturn(instances);
                final DoorData doorData = mock(DoorData.class, CALLS_REAL_METHODS);
                doors.when(DoorData::getInstance).thenReturn(doorData);
                final FenceData fenceData = mock(FenceData.class);
                fences.when(FenceData::getInstance).thenReturn(fenceData);
                Geo.bind(
                        new ClassicGeoEngine(
                                geodata,
                                new DoorsAndFences(),
                                ClassicGeoSettings.builder()
                                        .pathBufferSizes(List.of())
                                        .build()),
                        geodata);
                return body.get();
            } finally {
                Geo.bind(null, null);
            }
        });
    }

    @Nested
    class CanMove {
        @ParameterizedTest(name = "door open: {0}")
        @ValueSource(booleans = {true, false})
        void canMove_shouldDependOnTheDoorOfTheInstance(boolean open) {
            when(door.isOpen()).thenReturn(open);

            assertThat(inInstance(() -> Geo.canMove(creature, target))).isEqualTo(open);
        }
    }

    @Nested
    class Reachable {
        @Test
        void reachable_shouldStayBeforeTheClosedDoorOfTheInstance() {
            assertThat(inInstance(() -> Geo.reachable(creature, 200, 0, 0))).isEqualTo(new Location(0, 0, 0));
        }
    }

    @Nested
    class OverAnEdge {
        @ParameterizedTest(name = "a way of {0} that ends {1} deeper: {2}")
        @CsvSource({"100, 1000, true", "100, 100, false", "100, 101, true", "5, 32, false", "5, -33, true"})
        void overAnEdge_shouldBeTrue_whenTheWayGoesFartherDownThanAhead(int way, int deeper, boolean expected) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final GeoEngine engine = mock(GeoEngine.class);
                when(engine.reachable(0, 0, 0, way, 0, 0, 0)).thenReturn(new GeoPoint(way, 0, -deeper));
                Geo.bind(engine, null);
                try {
                    return Geo.overAnEdge(0, 0, 0, way, 0, 0);
                } finally {
                    Geo.bind(null, null);
                }
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class CanSee {
        @ParameterizedTest(name = "door open: {0}")
        @ValueSource(booleans = {true, false})
        void canSee_shouldDependOnTheDoorOfTheInstance(boolean open) {
            when(door.isOpen()).thenReturn(open);

            assertThat(inInstance(() -> Geo.canSee(creature, target))).isEqualTo(open);
        }

        @Test
        void canSee_shouldBeFalse_whenTheTargetIsInAnotherInstance() {
            when(door.isOpen()).thenReturn(true);
            final Creature elsewhere = creature(200, INSTANCE + 1);

            assertThat(inInstance(() -> Geo.canSee(creature, elsewhere))).isFalse();
        }

        @Test
        void canSee_shouldBeTrue_whenTheTargetIsADoor() {
            when(target.isDoor()).thenReturn(true);

            assertThat(inInstance(() -> Geo.canSee(creature, target))).isTrue();
        }
    }
}
