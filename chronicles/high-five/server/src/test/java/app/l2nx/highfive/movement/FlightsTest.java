/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.movement.view.Flown;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FlightsTest {
    private static final int REFLECTION = 5;

    private final GeoEngine geo = mock(GeoEngine.class);
    private final RecordingPort port = new RecordingPort();
    private final Creature baylor = mock(Creature.class);
    private final Player thrown = mock(Player.class);

    @BeforeEach
    void setUp() {
        when(baylor.getX()).thenReturn(1_000);
        when(baylor.getY()).thenReturn(2_000);
        when(thrown.getInstanceId()).thenReturn(REFLECTION);
        when(thrown.getPort()).thenReturn(port);
        doAnswer(call -> {
                    final ILocational place = call.getArgument(0);
                    standsAt(place.getX(), place.getY(), place.getZ());
                    return null;
                })
                .when(thrown)
                .setXYZ(any(ILocational.class));
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), eq(REFLECTION)))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    @ParameterizedTest(name = "{0}: from {1}, {2}, {3} with a reach of {4}")
    @CsvSource({
        "on the same height, 1300, 2400, 0, 300, 1480, 2640",
        "a higher place adds its height, 1300, 2400, 100, 300, 1540, 2720",
        "a lower place adds its depth, 900, 1950, -40, 300, 597, 1799",
        "at most 1400 from the thrower, 2000, 2800, 0, 300, 2093, 2874",
        "at least 5 from the thrower, 1002, 2000, 0, 0, 1005, 2000"
    })
    void throwUp_shouldLandBehindTheThrown_seenFromTheThrower(
            String theCase, int x, int y, int z, int reach, int landsAtX, int landsAtY) {
        standsAt(x, y, z);

        WorldLoopExtension.runInPass(() -> Flights.throwUp(baylor, thrown, reach));

        assertThat(place()).isEqualTo(new Location(landsAtX, landsAtY, z));
    }

    @Test
    void throwUp_shouldShowTheFlightFromTheOldPlace_andEndWhereTheGroundEnds() {
        standsAt(1_300, 2_400, 0);
        when(geo.reachable(1_300, 2_400, 0, 1_480, 2_640, 0, REFLECTION)).thenReturn(new GeoPoint(1_350, 2_466, -8));

        WorldLoopExtension.runInPass(() -> Flights.throwUp(baylor, thrown, 300));

        assertThat(place()).isEqualTo(new Location(1_350, 2_466, -8));
        assertThat(port.events())
                .containsExactly(
                        Flown.builder()
                                .x(1_350)
                                .y(2_466)
                                .z(-8)
                                .fromX(1_300)
                                .fromY(2_400)
                                .way(FlyType.THROW_UP)
                                .build(),
                        PositionCorrected.builder().x(1_350).y(2_466).z(-8).build());
        assertThat(WorldLoopExtension.callInPass(() -> Flights.isInFlight(thrown)))
                .isTrue();
    }

    @Test
    void throwUp_shouldLeaveWhoStandsInThePlaceOfTheThrower() {
        standsAt(1_000, 2_000, 50);

        WorldLoopExtension.runInPass(() -> Flights.throwUp(baylor, thrown, 300));

        assertThat(place()).isEqualTo(new Location(1_000, 2_000, 50));
        assertThat(port.events()).isEmpty();
    }

    private void standsAt(int x, int y, int z) {
        when(thrown.getX()).thenReturn(x);
        when(thrown.getY()).thenReturn(y);
        when(thrown.getZ()).thenReturn(z);
    }

    private Location place() {
        return new Location(thrown.getX(), thrown.getY(), thrown.getZ());
    }
}
