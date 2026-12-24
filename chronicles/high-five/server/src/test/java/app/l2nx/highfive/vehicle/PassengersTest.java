/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.movement.TeleportStarted;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
class PassengersTest {
    private static final Location PIER = new Location(1, 2, 3);
    private static final int TICKET = 1_074;

    private Vehicle boat;
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class, CALLS_REAL_METHODS);

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void aBoat() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        boat = WorldLoopExtension.callInPass(() -> new Vehicle(VehicleKind.BOAT));
    }

    private Player onBoard(int away) {
        return onBoard(boat, away);
    }

    private Player onBoard(Vehicle ship, int away) {
        final Player player = mock(Player.class);
        WorldTestObjects.place(player);
        when(player.isOnline()).thenReturn(true);
        final int height = WorldLoopExtension.callInPass(boat::getZ);
        when(player.getX()).thenReturn(away);
        when(player.getZ()).thenReturn(height);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        ships.when(() -> Vehicle.of(player)).thenReturn(ship);
        WorldLoopExtension.runInPass(() -> ship.setOnDeck(player, new Location(0, 0, 0)));
        return player;
    }

    private static boolean isAboard(Player player) {
        return WorldLoopExtension.callInPass(() -> Vehicle.isAboard(player));
    }

    @Test
    void takeFares_shouldLeaveBehind_whoBoardedAndWalkedOff() {
        final Player aboard = onBoard(900);
        final Player walkedOff = onBoard(1_100);

        WorldLoopExtension.runInPass(() -> Passengers.takeFares(boat, 0, PIER, () -> {}));

        assertThat(isAboard(aboard)).isTrue();
        assertThat(isAboard(walkedOff)).isFalse();
        assertThat(WorldLoopExtension.callInPass(boat::getPassengers)).containsExactly(aboard);
    }

    @Test
    void takeFares_shouldPutOnThePier_whoHasNoTicket() {
        final Player rider = onBoard(0);
        final Player stowaway = onBoard(0);
        try (MockedStatic<ItemTransfers> transfers = mockStatic(ItemTransfers.class)) {
            transfers
                    .when(() -> ItemTransfers.take(ItemProcessType.FEE, rider, TICKET, 1L, boat))
                    .thenReturn(true);
            WorldLoopExtension.runInPass(() -> Passengers.takeFares(boat, TICKET, PIER, () -> {}));
        }

        verify(rider, never()).teleToLocation(any(Location.class), anyBoolean());
        verify(stowaway).tell(MessageKey.YOU_DO_NOT_POSSESS_THE_CORRECT_TICKET_TO_BOARD_THE_BOAT);
        verify(stowaway).teleToLocation(PIER, true);
    }

    /** Whichever way the teleport is called: each tells of itself. */
    @ParameterizedTest(name = "the boat teleports: {0}, still aboard: {0}")
    @ValueSource(booleans = {false, true})
    void teleport_shouldTakeThePassengerOff_unlessTheBoatItselfTeleports(boolean boatTeleports) {
        final Player player = onBoard(0);

        WorldLoopExtension.runInPass(() -> {
            boat.setTeleporting(boatTeleports);
            new TeleportedPassengers().on(new TeleportStarted(player));
        });

        assertThat(isAboard(player)).isEqualTo(boatTeleports);
    }

    @ParameterizedTest(name = "{0} units from the boat, left: {1}")
    @CsvSource({"900, false", "1100, true"})
    void leaveBehind_shouldTakeOffWhoHasWalkedAway(int away, boolean left) {
        final Player player = onBoard(away);

        assertThat(WorldLoopExtension.callInPass(() -> Passengers.leaveBehind(player)))
                .isEqualTo(left);
        assertThat(isAboard(player)).isEqualTo(!left);
    }

    /** One pass takes a part of them. Whoever waits is on board, and neither the ship nor anybody by its own wish leaves. */
    @Test
    void putAllAshore_shouldTakeItsTime_andTheShipWaitsForTheLast() {
        final List<Player> crowd =
                IntStream.range(0, 500).mapToObj(_ -> onBoard(0)).toList();
        final Player loggedOut = crowd.get(450);
        final Player dead = crowd.get(451);
        final List<String> done = new ArrayList<>();
        final MassWork before = WorldLoopExtension.callInPass(() -> MassWork.swap(slowWork()));
        try {
            WorldLoopExtension.runInPass(() -> {
                boat.setOustLoc(PIER);
                Passengers.putAllAshore(boat, () -> done.add("all ashore"));
                Voyages.follow(boat, new VehiclePathPoint(9_000, 0, 0, 100, 800));
            });

            final int waiting = left();
            assertThat(waiting).isBetween(300, 499);
            assertThat(isAboard(loggedOut)).isTrue();
            assertThat(WorldLoopExtension.callInPass(() -> Boarding.admits(boat, mock(Player.class))))
                    .isFalse();

            WorldLoopExtension.runInPass(() -> {
                MassWork.finish(loggedOut);
                MassWork.finish(dead);
            });
            assertThat(isAboard(loggedOut)).isFalse();
            assertThat(isAboard(dead)).isFalse();

            for (int i = 0; (left() > 0) && (i < 1_000); i++) {
                assertThat(WorldLoopExtension.callInPass(boat::isMoving)).isFalse();
                assertThat(done).isEmpty();
                WorldLoopExtension.passAfter(Duration.ofMillis(10));
            }
            WorldLoopExtension.passAfter(Duration.ofMillis(10));

            assertThat(done).containsExactly("all ashore");
            assertThat(WorldLoopExtension.callInPass(boat::isMoving)).isTrue();
            crowd.forEach(player -> verify(player).teleToLocation(PIER.getX(), PIER.getY(), PIER.getZ()));
        } finally {
            WorldLoopExtension.runInPass(() -> MassWork.swap(before));
        }
    }

    /** A place on a ship that is gone would fail whatever asks for the ship, the logout first. */
    @Test
    void end_shouldLeaveNobodyAPlaceOnBoard_whenTheShipLeavesTheWorld() {
        final Vehicle airship = WorldLoopExtension.callInPass(() -> spy(new Vehicle(VehicleKind.AIRSHIP)));
        final List<Player> aboardAtTheEnd = new ArrayList<>();
        final List<String> done = new ArrayList<>();
        doAnswer(_ -> {
                    done.add("out of the world");
                    return aboardAtTheEnd.addAll(airship.getPassengers());
                })
                .when(airship)
                .decayMe();
        final List<Player> crowd =
                IntStream.range(0, 200).mapToObj(_ -> onBoard(airship, 0)).toList();
        final Player newcomer = mock(Player.class);
        WorldTestObjects.place(newcomer);
        final MassWork before = WorldLoopExtension.callInPass(() -> MassWork.swap(slowWork()));
        try {
            WorldLoopExtension.runInPass(() -> {
                airship.setOustLoc(PIER);
                Voyages.end(airship, () -> done.add("told"));
            });
            assertThat(done).isEmpty();

            // Comes into the game beside it, and the controller takes everybody on board who asks.
            WorldLoopExtension.runInPass(() -> Passengers.board(airship, newcomer));
            for (int i = 0; done.isEmpty() && (i < 1_000); i++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(10));
            }
        } finally {
            WorldLoopExtension.runInPass(() -> MassWork.swap(before));
        }

        assertThat(done).containsExactly("out of the world", "told");
        assertThat(aboardAtTheEnd).isEmpty();
        assertThat(crowd).noneMatch(PassengersTest::isAboard);
        assertThat(isAboard(newcomer)).isFalse();
    }

    private int left() {
        return WorldLoopExtension.callInPass(boat::getPassengers).size();
    }

    /** By its clock each piece takes a tenth of a millisecond. */
    private static MassWork slowWork() {
        final long[] now = new long[1];
        return new MassWork(() -> now[0] += 50_000);
    }
}
