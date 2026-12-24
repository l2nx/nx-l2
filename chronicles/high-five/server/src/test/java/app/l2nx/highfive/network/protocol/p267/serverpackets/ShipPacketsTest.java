/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.holders.creature.VehiclePathPoint;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.stat.VehicleStat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ShipPacketsTest {
    private static final int PLAYER = 0x10000001;
    private static final int CAPTAIN = 0x10000002;
    private static final int SHIP = 0x10000010;
    private static final int HELM = 0x10000011;
    private static final Location DECK = new Location(11, -12, 13);
    private static final Location ORIGIN = new Location(14, -15, 16);

    private final Player player = mock(Player.class);
    private final Boat boat = mock(Boat.class);
    private final AirShip airship = mock(AirShip.class);
    private final AirShip clanAirship = mock(AirShip.class);

    @BeforeEach
    void aPlayerOnBoard() {
        underWay(boat, 150, 800);
        underWay(airship, 280, 2_000);
        underWay(clanAirship, 280, 2_000);
        when(clanAirship.getCaptainId()).thenReturn(CAPTAIN);
        when(clanAirship.getHelmObjectId()).thenReturn(HELM);
        when(clanAirship.getFuel()).thenReturn(590);
        when(clanAirship.getMaxFuel()).thenReturn(600);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getInVehiclePosition()).thenReturn(DECK);
        when(player.getHeading()).thenReturn(17);
        when(player.getAirShip()).thenReturn(airship);
    }

    private static void underWay(Vehicle ship, int speed, int rotationSpeed) {
        when(ship.getObjectId()).thenReturn(SHIP);
        when(ship.getX()).thenReturn(1);
        when(ship.getY()).thenReturn(-2);
        when(ship.getZ()).thenReturn(3);
        when(ship.getHeading()).thenReturn(4);
        when(ship.getXdestination()).thenReturn(7);
        when(ship.getYdestination()).thenReturn(-8);
        when(ship.getZdestination()).thenReturn(9);
        when(ship.getMoveSpeed()).thenReturn((double) speed);
        final VehicleStat stat = mock(VehicleStat.class);
        when(stat.getMoveSpeed()).thenReturn((double) speed);
        when(stat.getRotationSpeed()).thenReturn((double) rotationSpeed);
        when(ship.getStat()).thenReturn(stat);
    }

    private static ServerPacket destinations() {
        final VehiclePathPoint[][] ways = {
            {new VehiclePathPoint(0, 0, 0), new VehiclePathPoint(31, -32, 33)}, {new VehiclePathPoint(34, -35, 36)}
        };
        return new ExAirShipTeleportList(100, ways, new int[] {0, 40});
    }

    private static Arguments row(String name, Function<ShipPacketsTest, ServerPacket> packet, String bytes) {
        return Arguments.of(name, packet, bytes);
    }

    static Stream<Arguments> packets() {
        return Stream.of(
                row(
                        "VehicleInfo",
                        test -> new VehicleInfo(test.boat),
                        "60 10000010 01000000 feffffff 03000000 04000000"),
                row("VehicleStarted, on", test -> new VehicleStarted(test.boat, 1), "c0 10000010 01000000"),
                row("VehicleStarted, off", test -> new VehicleStarted(test.boat, 0), "c0 10000010 00000000"),
                row(
                        "VehicleDeparture",
                        test -> new VehicleDeparture(test.boat),
                        "6c 10000010 96000000 20030000 07000000 f8ffffff 09000000"),
                row(
                        "GetOnVehicle",
                        test -> new GetOnVehicle(PLAYER, SHIP, DECK),
                        "6e 01000010 10000010 0b000000 f4ffffff 0d000000"),
                row(
                        "GetOffVehicle",
                        test -> new GetOffVehicle(PLAYER, SHIP, 21, -22, 23),
                        "6f 01000010 10000010 15000000 eaffffff 17000000"),
                row(
                        "MoveToLocationInVehicle",
                        test -> new MoveToLocationInVehicle(test.player, SHIP, DECK, ORIGIN),
                        "7e 01000010 10000010 0b000000 f4ffffff 0d000000 0e000000 f1ffffff 10000000"),
                row(
                        "StopMoveInVehicle",
                        test -> new StopMoveInVehicle(test.player, SHIP),
                        "7f 01000010 10000010 0b000000 f4ffffff 0d000000 11000000"),
                row(
                        "ExAirShipInfo, a scheduled one",
                        test -> new ExAirShipInfo(test.airship),
                        "fe 6000 10000010 01000000 feffffff 03000000 04000000 00000000 18010000 d0070000 00000000 00000000 00000000 00000000 00000000 00000000 00000000 00000000 00000000"),
                row(
                        "ExAirShipInfo, a clan airship",
                        test -> new ExAirShipInfo(test.clanAirship),
                        "fe 6000 10000010 01000000 feffffff 03000000 04000000 02000010 18010000 d0070000 11000010 6e010000 00000000 6b000000 5c010000 00000000 69000000 4e020000 58020000"),
                row(
                        "ExGetOnAirShip",
                        test -> new ExGetOnAirShip(test.player, test.airship),
                        "fe 6300 01000010 10000010 0b000000 f4ffffff 0d000000"),
                row(
                        "ExGetOffAirShip",
                        test -> new ExGetOffAirShip(test.player, test.airship, 21, -22, 23),
                        "fe 6400 01000010 10000010 15000000 eaffffff 17000000"),
                row(
                        "ExMoveToLocationAirShip",
                        test -> new ExMoveToLocationAirShip(test.airship),
                        "fe 6500 10000010 07000000 f8ffffff 09000000 01000000 feffffff 03000000"),
                row(
                        "ExStopMoveAirShip",
                        test -> new ExStopMoveAirShip(test.airship),
                        "fe 6600 10000010 01000000 feffffff 03000000 04000000"),
                row(
                        "ExMoveToLocationInAirShip",
                        test -> new ExMoveToLocationInAirShip(test.player),
                        "fe 6d00 01000010 10000010 0b000000 f4ffffff 0d000000 11000000"),
                row(
                        "CreatureSay of a harbour",
                        test -> new CreatureSay(ChatType.BOAT, 801, MessageKey.THE_FERRY_HAS_ARRIVED_AT_GIRAN_HARBOR),
                        "4a 00000000 0b000000 21030000 e0030000"),
                row(
                        "ExAirShipTeleportList",
                        test -> destinations(),
                        "fe 9a00 64000000 02000000 ffffffff 00000000 1f000000 e0ffffff 21000000 00000000 28000000 22000000 ddffffff 24000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packets")
    void write_shouldGiveTheseBytes(String name, Function<ShipPacketsTest, ServerPacket> packet, String bytes) {
        final ByteBuf frame = packet.apply(this).serialize(mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT);
        try {
            assertThat(ByteBufUtil.hexDump(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER))
                    .isEqualTo(bytes.replace(" ", ""));
        } finally {
            frame.release();
        }
    }
}
