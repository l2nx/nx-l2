/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.Voyage;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown.Destination;
import app.l2nx.highfive.vehicle.view.BoatStarted;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import app.l2nx.highfive.vehicle.view.PassengerWalked;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import app.l2nx.highfive.vehicle.view.VoyageAnnounced;
import app.l2nx.highfive.vehicle.view.WentAshore;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

class VehicleMappersTest {
    private static final P267Mappers MAPPERS = new P267Mappers(List.of(), List.of(new VehicleMappers()));
    private static final int PLAYER = 0x10000001;
    private static final int CAPTAIN = 0x10000002;
    private static final int SHIP = 0x10000010;
    private static final int HELM = 0x10000011;
    private static final Location DECK = new Location(11, -12, 13);

    private final Player player = mock(Player.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);
    private final Vehicle boat = mock(Vehicle.class);
    private final Vehicle airship = mock(Vehicle.class);
    private final Vehicle clanAirship = mock(Vehicle.class);

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void aPlayerOnBoard() {
        underWay(boat, VehicleKind.BOAT, 150, 800);
        underWay(airship, VehicleKind.AIRSHIP, 280, 2_000);
        underWay(clanAirship, VehicleKind.AIRSHIP, 280, 2_000);
        final Player captain = mock(Player.class);
        when(captain.getObjectId()).thenReturn(CAPTAIN);
        final Helm helm = mock(Helm.class);
        when(helm.captain()).thenReturn(captain);
        when(helm.handle()).thenReturn(HELM);
        when(helm.fuel()).thenReturn(590);
        when(clanAirship.helm()).thenReturn(helm);
        when(player.getObjectId()).thenReturn(PLAYER);
        ships.when(() -> Vehicle.deckOf(player)).thenReturn(DECK);
        when(player.getHeading()).thenReturn(17);
    }

    private static void underWay(Vehicle ship, VehicleKind kind, int speed, int rotationSpeed) {
        when(ship.getObjectId()).thenReturn(SHIP);
        when(ship.getX()).thenReturn(1);
        when(ship.getY()).thenReturn(-2);
        when(ship.getZ()).thenReturn(3);
        when(ship.getHeading()).thenReturn(4);
        when(ship.kind()).thenReturn(kind);
        when(ship.speed()).thenReturn((double) speed);
        when(ship.rotationSpeed()).thenReturn(rotationSpeed);
        final Voyage voyage = mock(Voyage.class);
        when(voyage.destination()).thenReturn(new GeoPoint(7, -8, 9));
        when(ship.voyage()).thenReturn(voyage);
    }

    private static WentAshore ashore(VehicleKind kind) {
        return WentAshore.builder()
                .handle(PLAYER)
                .vehicleHandle(SHIP)
                .kind(kind)
                .x(21)
                .y(-22)
                .z(23)
                .build();
    }

    private static PassengerWalked walked(VehicleKind kind) {
        return PassengerWalked.builder()
                .handle(PLAYER)
                .vehicleHandle(SHIP)
                .kind(kind)
                .x(11)
                .y(-12)
                .z(13)
                .originX(14)
                .originY(-15)
                .originZ(16)
                .heading(17)
                .build();
    }

    private static AirshipDestinationsShown destinations() {
        return new AirshipDestinationsShown(
                100,
                List.of(
                        Destination.builder()
                                .number(-1)
                                .fuel(0)
                                .x(31)
                                .y(-32)
                                .z(33)
                                .build(),
                        Destination.builder()
                                .number(0)
                                .fuel(40)
                                .x(34)
                                .y(-35)
                                .z(36)
                                .build()));
    }

    /** The bytes are those of the packets before they were events. */
    private static Arguments row(String name, Function<VehicleMappersTest, ViewEvent> packet, String bytes) {
        return Arguments.of(name, packet, bytes);
    }

    static Stream<Arguments> packets() {
        return Stream.of(
                row("a boat", test -> VehicleShown.of(test.boat), "60 10000010 01000000 feffffff 03000000 04000000"),
                row("a boat starts", test -> new BoatStarted(SHIP), "c0 10000010 01000000"),
                row(
                        "a boat stops",
                        test -> VehicleStopped.of(test.boat),
                        "c0 10000010 00000000 | 60 10000010 01000000 feffffff 03000000 04000000"),
                row(
                        "a boat sails",
                        test -> VehicleSailed.of(test.boat),
                        "6c 10000010 96000000 20030000 07000000 f8ffffff 09000000"),
                row(
                        "on board of a boat",
                        test -> PassengerBoarded.of(test.player, test.boat),
                        "6e 01000010 10000010 0b000000 f4ffffff 0d000000"),
                row(
                        "ashore from a boat",
                        test -> ashore(VehicleKind.BOAT),
                        "6f 01000010 10000010 15000000 eaffffff 17000000"),
                row(
                        "a step on a boat",
                        test -> walked(VehicleKind.BOAT),
                        "7e 01000010 10000010 0b000000 f4ffffff 0d000000 0e000000 f1ffffff 10000000"),
                row(
                        "a stop on deck",
                        test -> PassengerStopped.of(test.player, SHIP),
                        "7f 01000010 10000010 0b000000 f4ffffff 0d000000 11000000"),
                row(
                        "a scheduled airship",
                        test -> VehicleShown.of(test.airship),
                        "fe 6000 10000010 01000000 feffffff 03000000 04000000 00000000 18010000 d0070000 00000000 00000000 00000000 00000000 00000000 00000000 00000000 00000000 00000000"),
                row(
                        "a clan airship",
                        test -> VehicleShown.of(test.clanAirship),
                        "fe 6000 10000010 01000000 feffffff 03000000 04000000 02000010 18010000 d0070000 11000010 6e010000 00000000 6b000000 5c010000 00000000 69000000 4e020000 58020000"),
                row(
                        "on board of an airship",
                        test -> PassengerBoarded.of(test.player, test.airship),
                        "fe 6300 01000010 10000010 0b000000 f4ffffff 0d000000"),
                row(
                        "ashore from an airship",
                        test -> ashore(VehicleKind.AIRSHIP),
                        "fe 6400 01000010 10000010 15000000 eaffffff 17000000"),
                row(
                        "an airship sails",
                        test -> VehicleSailed.of(test.airship),
                        "fe 6500 10000010 07000000 f8ffffff 09000000 01000000 feffffff 03000000"),
                row(
                        "an airship stops",
                        test -> VehicleStopped.of(test.airship),
                        "fe 6600 10000010 01000000 feffffff 03000000 04000000"),
                row(
                        "a step on an airship",
                        test -> walked(VehicleKind.AIRSHIP),
                        "fe 6d00 01000010 10000010 0b000000 f4ffffff 0d000000 11000000"),
                row(
                        "a harbour speaks",
                        test -> new VoyageAnnounced(MessageKey.THE_FERRY_HAS_ARRIVED_AT_GIRAN_HARBOR),
                        "4a 00000000 0b000000 21030000 e0030000"),
                row(
                        "the destinations of a dock",
                        test -> destinations(),
                        "fe 9a00 64000000 02000000 ffffffff 00000000 1f000000 e0ffffff 21000000 00000000 28000000 22000000 ddffffff 24000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packets")
    void serialize_shouldGiveTheseBytes(String name, Function<VehicleMappersTest, ViewEvent> event, String bytes) {
        final String frames =
                MAPPERS.serialize(event.apply(this), mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT).stream()
                        .map(VehicleMappersTest::hex)
                        .collect(Collectors.joining("|"));

        assertThat(frames).isEqualTo(bytes.replace(" ", ""));
    }

    private static String hex(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER);
        } finally {
            frame.release();
        }
    }
}
