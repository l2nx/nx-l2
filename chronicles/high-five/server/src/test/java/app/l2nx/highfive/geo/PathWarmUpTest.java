/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PathWarmUpTest {
    private static final int LONGEST = 3_200;

    private final GeoEngine geo = mock(GeoEngine.class);
    private final PathSearch search = mock(PathSearch.class);
    private final List<Door> doors =
            IntStream.range(0, 7).mapToObj(PathWarmUpTest::door).toList();
    private final List<String> searched = new ArrayList<>();

    private static Door door(int number) {
        final Door door = mock(Door.class);
        when(door.getId()).thenReturn(1_000 + number);
        when(door.getX()).thenReturn(number * 10_000);
        return door;
    }

    /** Every straight way ends where it begins, every search finds two turns. */
    @BeforeEach
    void wallsEverywhere() {
        when(geo.pathfinding()).thenReturn(true);
        when(geo.longestPath()).thenReturn(LONGEST);
        when(geo.covers(anyInt(), anyInt())).thenReturn(true);
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        when(geo.pathSearch()).thenReturn(search);
        when(geo.straighten(any(), any(), anyInt(), anyBoolean())).thenAnswer(call -> call.getArgument(0));
        when(search.findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> {
                    searched.add(Arrays.toString(call.getArguments()));
                    return new GeoPath(List.of(new GeoPoint(1, 2, 3), new GeoPoint(4, 5, 6)), true);
                });
        WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    private int run(List<Door> places) {
        return WorldLoopExtension.callInPass(() -> PathWarmUp.run(places));
    }

    @Test
    void run_shouldSearchTheSameWaysAtEveryStart_whateverTheOrderOfTheDoors() {
        final int actual = run(doors);
        final List<String> first = List.copyOf(searched);
        searched.clear();

        run(doors.reversed());

        assertThat(actual).isEqualTo(PathWarmUp.SEARCHES).isEqualTo(first.size());
        assertThat(searched).isEqualTo(first).doesNotHaveDuplicates();
    }

    /** A blocked turn is a question to the doors, asked when a way has been found. */
    @Test
    void run_shouldAskForTheDoorsBetweenTheTurns() {
        run(doors);

        verify(geo, times(PathWarmUp.SEARCHES)).obstructed(1, 2, 3, 4, 5, 6, 0);
    }

    @Test
    void run_shouldEnd_whenEveryWayIsOpen() {
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));

        assertThat(run(doors)).isZero();
    }

    @Test
    void run_shouldAskForNothing_withoutGeodata() {
        when(geo.pathfinding()).thenReturn(false);

        assertThat(run(doors)).isZero();
        verify(geo, never()).covers(anyInt(), anyInt());
    }
}
