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

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** The fence reaches from 0, 0 to 100, 100. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FenceDataTest {
    private static final int INSTANCE = 7;

    private final FenceData fences = mock(FenceData.class, CALLS_REAL_METHODS);
    private final Fence fence = mock(Fence.class);
    private final WorldRegion region = mock(WorldRegion.class);
    private MockedStatic<World> world;

    @BeforeEach
    void putUpTheFence() {
        reaching(0, 0, 100, 100);
        when(fence.getInstanceId()).thenReturn(INSTANCE);
        when(fence.getState()).thenReturn(FenceState.CLOSED);
        when(region.anyFence(any()))
                .thenAnswer(call -> call.<Predicate<Fence>>getArgument(0).test(fence));
        world = mockStatic(World.class);
        world.when(() -> World.findRegion(anyInt(), anyInt(), anyInt())).thenReturn(region);
    }

    @AfterEach
    void releaseTheWorld() {
        world.close();
    }

    private void reaching(int xMin, int yMin, int xMax, int yMax) {
        when(fence.getXMin()).thenReturn(xMin);
        when(fence.getYMin()).thenReturn(yMin);
        when(fence.getXMax()).thenReturn(xMax);
        when(fence.getYMax()).thenReturn(yMax);
    }

    private boolean isBarred(int x, int y, int z, int tx, int ty) {
        return WorldLoopExtension.callInPass(() -> fences.checkIfFenceBetween(x, y, z, tx, ty, z, INSTANCE));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "through, -50, 50, 150, 50, true",
        "through a corner, -20, 30, 30, -20, true",
        "into, -50, 50, 50, 50, true",
        "out of, 50, 50, 150, 60, true",
        "from a side to the other one, 0, 50, 100, 50, true",
        "inside, 20, 20, 80, 80, false",
        "away from it, 50, 500, 60, 600, false",
        "towards it and not up to it, 50, 500, 50, 101, false",
        "past the end of a side, 150, -50, 150, 150, false",
        "past a corner, -60, 30, 30, -60, false",
        "in line with a side, -200, 0, -50, 0, false",
        "along a side, -50, 0, 150, 0, false",
        "from a side away, 0, 50, -50, 70, false",
        "up to a side, -50, 50, 0, 50, false"
    })
    void checkIfFenceBetween_shouldBarOnlyAWayThroughASide(String way, int x, int y, int tx, int ty, boolean expected) {
        assertThat(isBarred(x, y, 0, tx, ty)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "from {0} to {1}: {2}")
    @CsvSource({"-50, 50, true", "-50, -10, false", "10, 50, false"})
    void checkIfFenceBetween_shouldBarTheWayAcrossAFenceThatIsALine(int x, int tx, boolean expected) {
        reaching(0, 0, 0, 100);

        assertThat(isBarred(x, 50, 0, tx, 50)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} above it: {1}")
    @CsvSource({"99, true", "100, false", "-99, true", "-100, false"})
    void checkIfFenceBetween_shouldLetPassHighAboveAndBelow(int z, boolean expected) {
        assertThat(isBarred(-50, 50, z, 150, 50)).isEqualTo(expected);
    }

    @Test
    void checkIfFenceBetween_shouldBarNobody_whenTheFenceIsOpenOrInAnotherInstance() {
        when(fence.getState()).thenReturn(FenceState.OPENED);
        assertThat(isBarred(-50, 50, 0, 150, 50)).as("open").isFalse();

        when(fence.getState()).thenReturn(FenceState.CLOSED);
        when(fence.getInstanceId()).thenReturn(INSTANCE + 1);
        assertThat(isBarred(-50, 50, 0, 150, 50)).as("in another instance").isFalse();
    }
}
