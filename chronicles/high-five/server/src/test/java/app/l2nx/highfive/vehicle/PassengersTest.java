/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PassengersTest {
    private static final Location PIER = new Location(1, 2, 3);

    private Vehicle boat;

    @BeforeEach
    void aBoat() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        boat = WorldLoopExtension.callInPass(() -> new Vehicle(VehicleKind.BOAT));
    }

    private Player onBoard() {
        final Player player = mock(Player.class);
        doCallRealMethod().when(player).setVehicle(any());
        when(player.getVehicle()).thenCallRealMethod();
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getZ()).thenReturn(WorldLoopExtension.callInPass(boat::getZ));
        WorldLoopExtension.runInPass(() -> player.setVehicle(boat));
        return player;
    }

    @Test
    void takeFares_shouldLeaveBehind_whoBoardedAndWalkedOff_andWhoRodeTheLastTime() {
        final Player aboard = onBoard();
        final Player walkedOff = onBoard();
        final Player rodeTheLastTime = onBoard();

        WorldLoopExtension.runInPass(() -> {
            boat.addPassenger(rodeTheLastTime);
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(() -> World.forEachVisibleObjectInRange(eq(boat), eq(Player.class), anyInt(), any()))
                        .thenAnswer(call -> {
                            call.<Consumer<Player>>getArgument(3).accept(aboard);
                            return null;
                        });
                world.when(World::getPlayers).thenReturn(List.of(aboard, walkedOff, rodeTheLastTime));
                Passengers.takeFares(boat, 0, 0, PIER);
            }
        });

        assertThat(WorldLoopExtension.callInPass(boat::getPassengers)).containsExactly(aboard);
        assertThat(WorldLoopExtension.callInPass(walkedOff::getVehicle)).isNull();
        assertThat(WorldLoopExtension.callInPass(rodeTheLastTime::getVehicle)).isNull();
    }

    @ParameterizedTest(name = "{0} units from the boat, left: {1}")
    @CsvSource({"900, false", "1100, true"})
    void leaveBehind_shouldTakeOffWhoHasWalkedAway(int away, boolean left) {
        final Player player = onBoard();
        when(player.getX()).thenReturn(away);

        assertThat(WorldLoopExtension.callInPass(() -> Passengers.leaveBehind(player)))
                .isEqualTo(left);
        assertThat(WorldLoopExtension.callInPass(player::getVehicle) == null).isEqualTo(left);
    }

    @Test
    void putAllAshore_shouldPutEveryPassengerAshore() {
        final Player first = onBoard();
        final Player second = onBoard();

        final boolean empty = WorldLoopExtension.callInPass(() -> {
            boat.setOustLoc(PIER);
            boat.addPassenger(first);
            boat.addPassenger(second);
            Passengers.putAllAshore(boat);
            return boat.isEmpty();
        });

        assertThat(empty).isTrue();
        assertThat(WorldLoopExtension.callInPass(first::getVehicle)).isNull();
        assertThat(WorldLoopExtension.callInPass(second::getVehicle)).isNull();
    }
}
