/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VehicleTest {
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
                    Named.of("addPassenger", boat -> boat.addPassenger(mock(Player.class))),
                    Named.of("oustPlayers", Vehicle::oustPlayers),
                    Named.of("isEmpty", Vehicle::isEmpty));
        }
    }

    @Nested
    class Passengers {
        @Test
        void getPassengers_shouldKeepBoardingOrder() {
            final Player first = mock(Player.class);
            final Player second = mock(Player.class);
            final Player third = mock(Player.class);

            final Collection<Player> actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.addPassenger(first);
                boat.addPassenger(second);
                boat.addPassenger(third);
                return boat.getPassengers();
            });

            assertThat(actual).containsExactly(first, second, third);
        }

        @ParameterizedTest(name = "{0} units from the boat, instance {1}: with it {2}")
        @CsvSource({"900, 0, true", "1100, 0, false", "900, 7, false"})
        void isWith_shouldEndFarAwayAndInAnotherInstance(int away, int instance, boolean expected) {
            final Player player = mock(Player.class);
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
        void getPassengers_shouldNotFollowLaterBoarding() {
            final Player first = mock(Player.class);
            final Player second = mock(Player.class);

            final Collection<Player> actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.addPassenger(first);
                final Collection<Player> passengers = boat.getPassengers();
                boat.addPassenger(second);
                boat.removePassenger(first);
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

        @Test
        void payForRide_shouldLeaveBehind_whoBoardedAndWalkedOff() {
            final Player aboard = mock(Player.class);
            final Player walkedOff = mock(Player.class);

            WorldLoopExtension.runInPass(() -> {
                final Vehicle boat = newBoat();
                boat.addPassenger(aboard);
                when(aboard.getVehicle()).thenReturn(boat);
                when(walkedOff.getVehicle()).thenReturn(boat);
                try (MockedStatic<World> world = mockStatic(World.class)) {
                    when(aboard.isInBoat()).thenReturn(true);
                    when(aboard.getBoat()).thenReturn((Boat) boat);
                    world.when(() -> World.forEachVisibleObjectInRange(eq(boat), eq(Player.class), anyInt(), any()))
                            .thenAnswer(call -> {
                                call.<Consumer<Player>>getArgument(3).accept(aboard);
                                return null;
                            });
                    world.when(World::getPlayers).thenReturn(List.of(aboard, walkedOff));
                    boat.payForRide(0, 0, 0, 0, 0);
                }
            });

            verify(walkedOff).setVehicle(null);
            verify(aboard, never()).setVehicle(any());
        }

        /** It was taken along again from wherever it was, and did not pay. */
        @Test
        void payForRide_shouldLeaveBehind_whoRodeTheLastTime() {
            final Player rider = mock(Player.class);

            final boolean empty = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.addPassenger(rider);
                when(rider.getVehicle()).thenReturn(boat);
                try (MockedStatic<World> world = mockStatic(World.class)) {
                    world.when(World::getPlayers).thenReturn(List.of(rider));
                    boat.payForRide(0, 0, 0, 0, 0);
                }
                return boat.isEmpty();
            });

            assertThat(empty).isTrue();
            verify(rider).setVehicle(null);
        }

        @ParameterizedTest(name = "{0} units from the boat, left: {1}")
        @CsvSource({"900, false", "1100, true"})
        void leaveBehind_shouldTakeOffWhoHasWalkedAway(int away, boolean left) {
            final Player player = mock(Player.class);
            when(player.getX()).thenReturn(away);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                when(player.getZ()).thenReturn(boat.getZ());
                return boat.leaveBehind(player);
            });

            assertThat(actual).isEqualTo(left);
            verify(player, times(left ? 1 : 0)).setVehicle(null);
        }

        @Test
        void setVehicle_shouldGiveUpTheOldBoat_andCountThePeaceOfABoatOnce() {
            final Player player = mock(Player.class);
            doCallRealMethod().when(player).setVehicle(any());
            final InOrder peace = inOrder(player);

            WorldLoopExtension.runInPass(() -> {
                final Vehicle first = newBoat();
                final Vehicle second = newBoat();
                player.setVehicle(first);
                first.addPassenger(player);
                player.setVehicle(first);
                player.setVehicle(second);
                assertThat(first.isEmpty()).isTrue();
                player.setVehicle(null);
            });

            peace.verify(player).setInsideZone(ZoneId.PEACE, true);
            peace.verify(player).setInsideZone(ZoneId.PEACE, false);
            peace.verify(player).setInsideZone(ZoneId.PEACE, true);
            peace.verify(player).setInsideZone(ZoneId.PEACE, false);
            verify(player, times(4)).setInsideZone(any(), anyBoolean());
        }

        @Test
        void addPassenger_shouldRefuse_whenAlreadyAboard() {
            final Player passenger = mock(Player.class);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.addPassenger(passenger);
                return boat.addPassenger(passenger);
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class OustPlayers {
        // Each oust removes its passenger from the set the loop walks.
        @Test
        void oustPlayers_shouldOustEveryPassenger() {
            final Player first = mock(Player.class);
            final Player second = mock(Player.class);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle boat = newBoat();
                boat.setOustLoc(new Location(10, 20, 30));
                boat.addPassenger(first);
                boat.addPassenger(second);
                boat.oustPlayers();
                return boat.isEmpty();
            });

            assertThat(actual).isTrue();
            verify(first).setVehicle(null);
            verify(second).setVehicle(null);
        }
    }

    @Nested
    class RunEngine {
        @Test
        void runEngine_shouldFireEveryPendingRun_whileTheEngineIsSet() {
            final Runnable engine = mock(Runnable.class);

            WorldLoopExtension.runInPass(() -> {
                final Vehicle boat = newBoat();
                boat.registerEngine(engine);
                boat.runEngine(1000);
                boat.runEngine(5000);
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(6));

            verify(engine, times(2)).run();
        }
    }

    @Nested
    class StopEngine {
        @Test
        void stopEngine_shouldTurnEveryPendingRunIntoANoOp() {
            final Runnable engine = mock(Runnable.class);

            WorldLoopExtension.runInPass(() -> {
                final Vehicle boat = newBoat();
                boat.registerEngine(engine);
                boat.runEngine(1000);
                boat.runEngine(5000);
                boat.stopEngine();
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(6));

            verifyNoInteractions(engine);
        }
    }

    private static Vehicle boatOnTheLoop() {
        final Vehicle boat = WorldLoopExtension.callInPass(VehicleTest::newBoat);
        assertThat(boat).as("boat built on the loop").isNotNull();
        return boat;
    }

    private static Vehicle newBoat() {
        return new Boat(new CreatureTemplate(new StatSet()));
    }
}
