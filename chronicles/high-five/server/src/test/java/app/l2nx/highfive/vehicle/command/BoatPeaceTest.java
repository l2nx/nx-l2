/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.VehicleKind;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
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

/** A boat in a PvP zone. On board it is a peace zone, away from it the zone has the say, however the player left. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BoatPeaceTest {
    private static final int BOAT = 268_439_200;
    private static final String PEACE = "peace";
    private static final String PVP = "pvp";

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final Vehicle boat = mock(Vehicle.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class, CALLS_REAL_METHODS);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void playerStandsInAPvpZoneNextToAWaitingBoat() throws ReflectiveOperationException {
        // A mock runs no initializers.
        set(Creature.class, "zones", new byte[ZoneId.getZoneCount()]);
        set(WorldObject.class, "location", new Location(0, 0, 0));
        doReturn(0).when(player).getInstanceId();
        doReturn(false).when(player).isTeleporting();
        doReturn(false).when(player).isGM();
        doReturn(false).when(player).isJailed();
        doReturn(false).when(player).isAlikeDead();
        doReturn(false).when(player).isCastingNow();
        doReturn(false).when(player).isInOlympiadMode();
        doReturn(false).when(player).isAttackingNow();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isTransformed();
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn(100.0);
        doReturn(stat).when(player).getStat();
        doReturn(true).when(player).isInsideRadius3D(any(), anyInt());
        doReturn(true).when(player).isInsideRadius3D(anyInt(), anyInt(), anyInt(), anyInt());
        doNothing().when(player).setXYZ(anyInt(), anyInt(), anyInt());
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).forEachViewerPort(any());
        doReturn(ClientPort.DETACHED).when(player).getPort();
        final GameClient client = mock(GameClient.class);
        doReturn(client).when(player).getClient();
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.DECK)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(boat.getObjectId()).thenReturn(BOAT);
        when(boat.isBoat()).thenReturn(true);
        doAnswer(call -> {
                    ships.when(() -> Vehicle.of(player)).thenReturn(boat);
                    ships.when(() -> Vehicle.deckOf(player)).thenReturn(call.getArgument(1));
                    return null;
                })
                .when(boat)
                .setOnDeck(eq(player), any());
        doAnswer(_ -> {
                    ships.when(() -> Vehicle.of(player)).thenReturn(null);
                    return null;
                })
                .when(boat)
                .takeOff(player);
        doCallRealMethod().when(boat).isWith(any());
        when(boat.kind()).thenReturn(VehicleKind.BOAT);
        near(boat, true);
        final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
        statics.add(instances);
        instances.when(InstanceManager::getInstance).thenReturn(mock(InstanceManager.class));
        final BoatManager boats = mock(BoatManager.class);
        when(boats.getBoat(BOAT)).thenReturn(boat);
        final MockedStatic<BoatManager> manager = mockStatic(BoatManager.class);
        statics.add(manager);
        manager.when(BoatManager::getInstance).thenReturn(boats);
        WorldLoopExtension.runInPass(() -> {
            // It covers nothing.
            Geo.bind(mock(GeoEngine.class), null);
            player.setInsideZone(ZoneId.PVP, true);
        });
    }

    private void set(Class<?> owner, String name, Object value) throws ReflectiveOperationException {
        final Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(player, value);
    }

    @AfterEach
    void closeStatics() {
        ships.close();
        statics.forEach(MockedStatic::close);
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    private static void near(Vehicle vehicle, boolean near) {
        when(vehicle.isNear(anyInt(), anyInt(), anyInt())).thenReturn(near);
    }

    /** Exactly one of both answers holds in a PvP zone. */
    private String zone() {
        final List<Boolean> actual = WorldLoopExtension.callInPass(
                () -> List.of(player.isInsideZone(ZoneId.PEACE), player.isInsideZone(ZoneId.PVP)));
        assertThat(actual).as("peace, pvp").containsExactlyInAnyOrder(true, false);
        return actual.getFirst() ? PEACE : PVP;
    }

    @Test
    void boat_shouldKeepNoPeaceAshore_howeverOftenTheClientSaysThatItBoards() {
        board();
        board();
        board();
        final String onBoard = zone();

        leave();

        assertThat(onBoard).isEqualTo(PEACE);
        assertThat(zone()).isEqualTo(PVP);
    }

    /** On foot, by a skill or a teleport: how does not matter, the player still counts as a passenger. */
    @Test
    void boat_shouldGiveNoPeace_farAwayFromIt() {
        board();
        final String onBoard = zone();

        near(boat, false);

        assertThat(WorldLoopExtension.callInPass(() -> Vehicle.isOnBoat(player)))
                .isTrue();
        assertThat(onBoard).isEqualTo(PEACE);
        assertThat(zone()).isEqualTo(PVP);
    }

    /** The boarding packet again, in the middle of a fight, took the passenger back on board. */
    @Test
    void boat_shouldNotFetchAPassenger_whoIsFarAway() {
        board();
        near(boat, false);

        board();

        verify(player, times(1)).setXYZ(anyInt(), anyInt(), anyInt());
    }

    @Test
    void boat_shouldGiveNoPeace_inAnotherInstance() {
        WorldLoopExtension.runInPass(() -> boat.setOnDeck(player, new Location(0, 0, 0)));

        doReturn(7).when(player).getInstanceId();

        assertThat(zone()).isEqualTo(PVP);
    }

    @Test
    void airship_shouldGiveNoPeace() {
        final Vehicle airship = mock(Vehicle.class);
        doCallRealMethod().when(airship).isWith(any());
        near(airship, true);

        ships.when(() -> Vehicle.of(player)).thenReturn(airship);

        assertThat(zone()).isEqualTo(PVP);
    }

    @ParameterizedTest(name = "near {0}, at sea {1}, teleporting {2}")
    @CsvSource({"false, false, false", "true, true, false", "true, false, true"})
    void stepOnTheDeck_shouldNotBoard(boolean near, boolean atSea, boolean teleporting) {
        near(boat, near);
        when(boat.isMoving()).thenReturn(atSea);
        doReturn(teleporting).when(player).isTeleporting();

        step();

        assertThat(WorldLoopExtension.callInPass(() -> Vehicle.isOnBoat(player)))
                .isFalse();
    }

    @Test
    void boarding_shouldBeRefused_duringATeleport() {
        doReturn(true).when(player).isTeleporting();

        board();

        assertThat(WorldLoopExtension.callInPass(() -> Vehicle.isOnBoat(player)))
                .isFalse();
    }

    /** The compass of the client is told in the same step. */
    @Test
    void compass_shouldFollowTheBoarding() {
        final List<String> told = new ArrayList<>();
        doAnswer(_ -> told.add(player.isInsideZone(ZoneId.PEACE) ? PEACE : PVP))
                .when(player)
                .revalidateZone(eq(true));

        step();
        board();
        leave();

        assertThat(told).containsExactly(PEACE, PVP);
        verify(player, never()).setInsideZone(eq(ZoneId.PEACE), anyBoolean());
    }

    private void board() {
        WorldLoopExtension.runInPass(() -> new BoardBoatHandler().handle(player, new BoardBoat(BOAT, 0, 1, 2)));
    }

    private void leave() {
        WorldLoopExtension.runInPass(() -> new LeaveBoatHandler().handle(player, new LeaveBoat(BOAT, 0, 1, 2)));
    }

    private void step() {
        final WalkOnBoat step = WalkOnBoat.builder()
                .boatHandle(BOAT)
                .x(0)
                .y(1)
                .z(2)
                .originX(3)
                .originY(4)
                .originZ(5)
                .build();
        WorldLoopExtension.runInPass(() -> new WalkOnBoatHandler().handle(player, step));
    }
}
