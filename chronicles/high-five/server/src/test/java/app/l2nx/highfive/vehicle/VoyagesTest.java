/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.view.BoatStarted;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VoyagesTest {
    private static final VehiclePathPoint[] WAY = {
        new VehiclePathPoint(1_000, 0, 0, 100, 800),
        new VehiclePathPoint(1_000, 1_000, 0, 200, 800),
        new VehiclePathPoint(5_000, 5_000, 50, 0, 41_035)
    };

    private static final Set<GeoPoint> CORNERS = Set.of(new GeoPoint(1_000, 0, 0), new GeoPoint(1_000, 1_000, 0));

    private final Vehicle boat = mock(Vehicle.class);
    private final Voyage voyage = new Voyage();
    private final List<String> told = new ArrayList<>();
    private GeoPoint place = new GeoPoint(0, 0, 0);
    private double speed;

    @BeforeEach
    void aBoatAtItsPier() {
        when(boat.voyage()).thenReturn(voyage);
        when(boat.isBoat()).thenReturn(true);
        when(boat.kind()).thenReturn(VehicleKind.BOAT);
        when(boat.getX()).thenAnswer(_ -> place.x());
        when(boat.getY()).thenAnswer(_ -> place.y());
        when(boat.getZ()).thenAnswer(_ -> place.z());
        when(boat.speed()).thenAnswer(_ -> speed);
        doAnswer(call -> speed = call.<Integer>getArgument(0)).when(boat).setSpeeds(anyInt(), anyInt());
        doAnswer(call -> {
                    place = call.getArgument(0);
                    if (CORNERS.contains(place)) {
                        told.add("at " + place.x() + " " + place.y());
                    }
                    return null;
                })
                .when(boat)
                .carryTo(any());
        doAnswer(call -> {
                    place = new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2));
                    return told.add("teleport to " + place.x() + " " + place.y());
                })
                .when(boat)
                .spawnMe(anyInt(), anyInt(), anyInt());
        doAnswer(call -> told.add("heading " + call.getArgument(0))).when(boat).setHeading(41_035);
        WorldLoopExtension.runInPass(() -> Voyages.keepTimetable(boat, () -> told.add("timetable")));
    }

    /** The first leg takes 10 s, the second 5. */
    @Test
    void place_shouldFollowFromTheTime() {
        follow();

        pass(2_500);
        assertThat(place).isEqualTo(new GeoPoint(250, 0, 0));
        pass(7_400);
        assertThat(place).isEqualTo(new GeoPoint(990, 0, 0));
        pass(100);
        assertThat(place).isEqualTo(new GeoPoint(1_000, 0, 0));
        pass(1_000);
        assertThat(place).isEqualTo(new GeoPoint(1_000, 200, 0));
    }

    @ParameterizedTest(name = "a pass every {0} ms")
    @ValueSource(ints = {100, 700, 11_000, 60_000})
    void everyPoint_shouldBeCarriedOutInOrderAndOnce_howeverLateThePassIs(int every) {
        follow();
        for (int played = 0; played < 60_000; played += every) {
            pass(every);
        }
        pass(10);

        assertThat(told)
                .containsExactly(
                        "starts",
                        "sails to 1000 0",
                        "at 1000 0",
                        "sails to 1000 1000",
                        "at 1000 1000",
                        "heading 41035",
                        "teleport to 5000 5000",
                        "timetable");
        assertThat(WorldLoopExtension.callInPass(voyage::isUnderWay)).isFalse();
    }

    @Test
    void latePass_shouldPutTheShipWhereItHasToBeByThen() {
        follow();

        pass(12_000);

        assertThat(place).isEqualTo(new GeoPoint(1_000, 400, 0));
    }

    @Test
    void ship_shouldCrawlOnFromWhereItIs_whenItLosesItsSpeed() {
        follow();
        pass(5_000);

        speed = 5;
        pass(1_000);
        assertThat(place).isEqualTo(new GeoPoint(505, 0, 0));

        speed = 100;
        pass(1_000);
        assertThat(place).isEqualTo(new GeoPoint(605, 0, 0));
    }

    @Test
    void steer_shouldLeadOverHeightAlone_andTurnNobody() {
        speed = 280;
        play(() -> Voyages.steer(boat, 0, 0, 300));

        pass(1_000);

        assertThat(place).isEqualTo(new GeoPoint(0, 0, 280));
        assertThat(WorldLoopExtension.callInPass(voyage::followsAWay)).isFalse();
    }

    @Test
    void stop_shouldBeToldOnce_andEndTheWay() {
        follow();
        pass(2_500);

        play(() -> {
            Voyages.stop(boat);
            Voyages.stop(boat);
        });
        pass(60_000);

        assertThat(told).containsExactly("starts", "sails to 1000 0", "stops");
        assertThat(place).isEqualTo(new GeoPoint(250, 0, 0));
    }

    @Test
    void follow_shouldTakeTheShipOffItsWay_whereItIs() {
        follow();
        pass(5_000);

        play(() -> Voyages.follow(boat, new VehiclePathPoint(500, 1_000, 0, 100, 800)));
        pass(1_000);

        assertThat(place).isEqualTo(new GeoPoint(500, 100, 0));
        assertThat(told).containsExactly("starts", "sails to 1000 0", "sails to 500 1000");
    }

    @Test
    void timetable_shouldBeCalledEachTimeItHasAskedForIt_whileItIsKept() {
        play(() -> {
            Voyages.callTimetable(boat, 1_000);
            Voyages.callTimetable(boat, 5_000);
        });
        pass(2_000);
        assertThat(told).containsExactly("timetable");

        play(() -> Voyages.keepTimetable(boat, null));
        pass(5_000);
        assertThat(told).containsExactly("timetable");
    }

    private void follow() {
        play(() -> Voyages.follow(boat, WAY));
    }

    private void pass(int millis) {
        try (MockedStatic<Replication> replication = listen()) {
            WorldLoopExtension.passAfter(Duration.ofMillis(millis));
        }
    }

    private void play(Runnable order) {
        try (MockedStatic<Replication> replication = listen()) {
            WorldLoopExtension.runInPass(order);
        }
    }

    private MockedStatic<Replication> listen() {
        final MockedStatic<Replication> replication = mockStatic(Replication.class);
        replication.when(() -> Replication.emit(eq(boat), any())).thenAnswer(call -> {
            told.add(
                    switch (call.<Object>getArgument(1)) {
                        case BoatStarted _ -> "starts";
                        case VehicleSailed sailed -> "sails to " + sailed.x() + " " + sailed.y();
                        case VehicleStopped _ -> "stops";
                        default -> throw new IllegalArgumentException(call.toString());
                    });
            return null;
        });
        return replication;
    }
}
