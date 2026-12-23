/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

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

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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
    private final Boat boat = mock(Boat.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void playerStandsInAPvpZoneNextToAWaitingBoat() throws ReflectiveOperationException {
        // A mock runs no initializers.
        set(Creature.class, "zones", new byte[ZoneId.getZoneCount()]);
        set(WorldObject.class, "location", new Location(0, 0, 0));
        doReturn(0).when(player).getInstanceId();
        doReturn(false).when(player).isTeleporting();
        doReturn(false).when(player).isGM();
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn(100.0);
        doReturn(stat).when(player).getStat();
        doReturn(false).when(player).isJailed();
        doReturn(false).when(player).isAlikeDead();
        doReturn(false).when(player).isCastingNow();
        doReturn(false).when(player).isInOlympiadMode();
        doReturn(false).when(player).isAttackingNow();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isTransformed();
        doReturn(true).when(player).isInsideRadius3D(any(), anyInt());
        doReturn(true).when(player).isInsideRadius3D(anyInt(), anyInt(), anyInt(), anyInt());
        doNothing().when(player).setXYZ(anyInt(), anyInt(), anyInt());
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).broadcastPacket(any());
        doNothing().when(player).sendPacket(any(ServerPacket.class));
        when(boat.getObjectId()).thenReturn(BOAT);
        when(boat.isBoat()).thenReturn(true);
        doCallRealMethod().when(boat).isWith(any());
        doCallRealMethod().when(boat).admits(any());
        doCallRealMethod().when(boat).takeOnBoard(any(), any());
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
        run(new RequestGetOnVehicle(), 3);
        run(new RequestGetOnVehicle(), 3);
        run(new RequestGetOnVehicle(), 3);
        final String onBoard = zone();

        run(new RequestGetOffVehicle(), 3);

        assertThat(onBoard).isEqualTo(PEACE);
        assertThat(zone()).isEqualTo(PVP);
    }

    /** On foot, by a skill or a teleport: how does not matter, the player still counts as a passenger. */
    @Test
    void boat_shouldGiveNoPeace_farAwayFromIt() {
        run(new RequestGetOnVehicle(), 3);
        final String onBoard = zone();

        near(boat, false);

        assertThat(WorldLoopExtension.callInPass(player::isInBoat)).isTrue();
        assertThat(onBoard).isEqualTo(PEACE);
        assertThat(zone()).isEqualTo(PVP);
    }

    /** The boarding packet again, in the middle of a fight, took the passenger back on board. */
    @Test
    void boat_shouldNotFetchAPassenger_whoIsFarAway() {
        run(new RequestGetOnVehicle(), 3);
        near(boat, false);

        run(new RequestGetOnVehicle(), 3);

        verify(player, times(1)).setXYZ(anyInt(), anyInt(), anyInt());
    }

    @Test
    void boat_shouldGiveNoPeace_inAnotherInstance() {
        WorldLoopExtension.runInPass(() -> player.setVehicle(boat));

        doReturn(7).when(player).getInstanceId();

        assertThat(zone()).isEqualTo(PVP);
    }

    @Test
    void airship_shouldGiveNoPeace() {
        final AirShip airship = mock(AirShip.class);
        doCallRealMethod().when(airship).isWith(any());
        near(airship, true);

        WorldLoopExtension.runInPass(() -> player.setVehicle(airship));

        assertThat(zone()).isEqualTo(PVP);
    }

    @ParameterizedTest(name = "near {0}, at sea {1}, teleporting {2}")
    @CsvSource({"false, false, false", "true, true, false", "true, false, true"})
    void stepOnTheDeck_shouldNotBoard(boolean near, boolean atSea, boolean teleporting) {
        near(boat, near);
        when(boat.isMoving()).thenReturn(atSea);
        doReturn(teleporting).when(player).isTeleporting();

        run(new RequestMoveToLocationInVehicle(), 6);

        assertThat(WorldLoopExtension.callInPass(player::isInBoat)).isFalse();
    }

    @Test
    void boarding_shouldBeRefused_duringATeleport() {
        doReturn(true).when(player).isTeleporting();

        run(new RequestGetOnVehicle(), 3);

        assertThat(WorldLoopExtension.callInPass(player::isInBoat)).isFalse();
    }

    /** The compass of the client is told in the same step. */
    @Test
    void compass_shouldFollowTheBoarding() {
        final List<String> told = new ArrayList<>();
        doAnswer(_ -> told.add(player.isInsideZone(ZoneId.PEACE) ? PEACE : PVP))
                .when(player)
                .revalidateZone(eq(true));

        run(new RequestMoveToLocationInVehicle(), 6);
        run(new RequestGetOnVehicle(), 3);
        run(new RequestGetOffVehicle(), 3);

        assertThat(told).containsExactly(PEACE, PVP);
        verify(player, never()).setInsideZone(eq(ZoneId.PEACE), anyBoolean());
    }

    /** The boat, then coordinates that differ from each other. */
    private void run(ClientPacket packet, int coordinates) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.DECK)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        final ByteBuf frame = Unpooled.buffer().writeIntLE(BOAT);
        for (int i = 0; i < coordinates; i++) {
            frame.writeIntLE(i);
        }
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        WorldLoopExtension.runInPass(packet::run);
    }
}
