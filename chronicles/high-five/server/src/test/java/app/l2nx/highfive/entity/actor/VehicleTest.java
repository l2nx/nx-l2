/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.Voyages;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VehicleTest {
    private static final Location DECK = new Location(1, 2, 3);

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<Vehicle> call) {
            final Vehicle boat = boatOnTheLoop();

            assertThatThrownBy(() -> call.accept(boat))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Vehicle>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getPassengers (accessor)", Vehicle::getPassengers),
                    Named.of("getDockId (accessor)", Vehicle::getDockId),
                    Named.of("carries", boat -> boat.carries(mock(Player.class))),
                    Named.of("isMoving", Vehicle::isMoving),
                    Named.of("isEmpty", Vehicle::isEmpty));
        }
    }

    @Nested
    class Passengers {
        private static Player passenger() {
            final Player player = mock(Player.class);
            WorldTestObjects.place(player);
            return player;
        }

        /** A boat is a peace zone, so a click on who is on board does another thing than on the pier. */
        @Test
        void passenger_shouldBeToldAnew_whenItComesAboardAndGoesAshore_notWithEveryStepOnTheDeck() {
            final Player player = passenger();

            WorldLoopExtension.runInPass(() -> {
                final Vehicle boat = newBoat();
                try (MockedStatic<RelationUpdates> relations = mockStatic(RelationUpdates.class)) {
                    boat.setOnDeck(player, DECK);
                    boat.setOnDeck(player, new Location(4, 5, 6));
                    relations.verify(() -> RelationUpdates.placeChanged(player), times(1));

                    boat.takeOff(player);
                    boat.takeOff(player);
                    relations.verify(() -> RelationUpdates.placeChanged(player), times(2));
                }
            });
        }

        @Test
        void getPassengers_shouldKeepBoardingOrder() {
            final Player first = passenger();
            final Player second = passenger();
            final Player third = passenger();

            final Collection<Player> actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.setOnDeck(first, DECK);
                boat.setOnDeck(second, DECK);
                boat.setOnDeck(third, DECK);
                return boat.getPassengers();
            });

            assertThat(actual).containsExactly(first, second, third);
        }

        @ParameterizedTest(name = "{0} units from the boat, instance {1}: with it {2}")
        @CsvSource({"900, 0, true", "1100, 0, false", "900, 7, false"})
        void isWith_shouldEndFarAwayAndInAnotherInstance(int away, int instance, boolean expected) {
            final Player player = passenger();
            when(player.getX()).thenReturn(away);
            when(player.getInstanceId()).thenReturn(instance);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                when(player.getZ()).thenReturn(boat.getZ());
                return boat.isWith(player);
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void isWith_shouldHoldForWhomItCarriesUnderWay_howeverFarBehind() {
            final Player player = passenger();
            when(player.getX()).thenReturn(5_000);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.setOnDeck(player, DECK);
                final boolean lyingStill = boat.isWith(player);
                boat.setSpeeds(100, 800);
                Voyages.steer(boat, 1_000, 0, 0);
                final boolean underWay = boat.isWith(player);
                Voyages.stop(boat);
                return List.of(lyingStill, underWay);
            });

            assertThat(actual).containsExactly(false, true);
        }

        @Test
        void carryTo_shouldQueueAPassengerOnce_howeverManyStepsItWaits() {
            final Player player = passenger();
            when(player.getWorldRegion()).thenReturn(mock(WorldRegion.class));
            // By this clock the time of every pass is spent at once.
            final long[] now = new long[1];
            final MassWork before =
                    WorldLoopExtension.callInPass(() -> MassWork.swap(new MassWork(() -> now[0] += 10_000_000)));
            try {
                WorldLoopExtension.runInPass(() -> {
                    final Vehicle boat = newBoat();
                    boat.setOnDeck(player, DECK);
                    MassWork.run(MassWork.Kind.CROWD, () -> {});
                    boat.carryTo(new GeoPoint(100, 0, 0));
                    boat.carryTo(new GeoPoint(200, 0, 0));
                    boat.carryTo(new GeoPoint(300, 0, 0));
                });
                verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());

                for (int i = 0; i < 10; i++) {
                    WorldLoopExtension.passAfter(Duration.ofMillis(100));
                }
            } finally {
                WorldLoopExtension.runInPass(() -> MassWork.swap(before));
            }

            verify(player, times(1)).setXYZ(anyInt(), anyInt(), anyInt());
        }

        @Test
        void getPassengers_shouldNotFollowLaterBoarding() {
            final Player first = passenger();
            final Player second = passenger();

            final Collection<Player> actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.setOnDeck(first, DECK);
                final Collection<Player> passengers = boat.getPassengers();
                boat.setOnDeck(second, DECK);
                boat.takeOff(first);
                return passengers;
            });

            assertThat(actual).containsExactly(first);
        }

        @Test
        void getPassengers_shouldRejectWrites() {
            final Collection<Player> actual =
                    WorldLoopExtension.callInPass(() -> newBoat().getPassengers());

            assertThatThrownBy(() -> actual.add(mock(Player.class))).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private static Vehicle boatOnTheLoop() {
        final Vehicle boat = WorldLoopExtension.callInPass(VehicleTest::newBoat);
        assertThat(boat).as("boat built on the loop").isNotNull();
        return boat;
    }

    private static Vehicle newBoat() {
        return new Vehicle(VehicleKind.BOAT);
    }
}
