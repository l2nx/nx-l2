/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown;
import app.l2nx.highfive.vehicle.view.BoatStarted;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import app.l2nx.highfive.vehicle.view.PassengerWalked;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import app.l2nx.highfive.vehicle.view.VoyageAnnounced;
import app.l2nx.highfive.vehicle.view.WentAshore;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** No real client confirms these frames: the layouts come from servers of protocols near 557. */
class VehicleMappersTest {
    private static final int PLAYER = 0x10000001;
    private static final int CAPTAIN = 0x10000002;
    private static final int SHIP = 0x10000010;
    private static final int HELM = 0x10000011;
    private static final Place PLACE = new Place(1, -2, 3, 4);

    private record Place(int x, int y, int z, int heading) implements PlaceView {
        @Override
        public Integer vehicle() {
            return null;
        }
    }

    private static VehicleShown shown(VehicleKind kind, VehicleShown.HelmView helm) {
        return VehicleShown.builder()
                .handle(SHIP)
                .kind(kind)
                .place(PLACE)
                .speed(280)
                .rotationSpeed(2_000)
                .helm(helm)
                .build();
    }

    private static VehicleShown.HelmView helm(Integer captain) {
        return VehicleShown.HelmView.builder()
                .handle(HELM)
                .captain(captain)
                .fuel(590)
                .maxFuel(600)
                .build();
    }

    private static VehicleSailed sailed(VehicleKind kind) {
        return VehicleSailed.builder()
                .handle(SHIP)
                .kind(kind)
                .place(PLACE)
                .x(7)
                .y(-8)
                .z(9)
                .speed(150)
                .rotationSpeed(800)
                .build();
    }

    private static PassengerBoarded boarded(VehicleKind kind) {
        return PassengerBoarded.builder()
                .handle(PLAYER)
                .vehicleHandle(SHIP)
                .kind(kind)
                .x(11)
                .y(-12)
                .z(13)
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

    static Stream<Arguments> frames() {
        return Stream.of(
                argumentSet("a boat", shown(VehicleKind.BOAT, null), "60 10000010 01000000 feffffff 03000000 04000000"),
                argumentSet("a boat starts", new BoatStarted(SHIP), "c0 10000010 01000000"),
                argumentSet(
                        "a boat stops",
                        new VehicleStopped(SHIP, VehicleKind.BOAT, PLACE),
                        "c0 10000010 00000000 | 60 10000010 01000000 feffffff 03000000 04000000"),
                argumentSet(
                        "a boat sails",
                        sailed(VehicleKind.BOAT),
                        "6c 10000010 96000000 20030000 07000000 f8ffffff 09000000"),
                argumentSet(
                        "on board of a boat",
                        boarded(VehicleKind.BOAT),
                        "6e 01000010 10000010 0b000000 f4ffffff 0d000000"),
                argumentSet(
                        "ashore from a boat",
                        ashore(VehicleKind.BOAT),
                        "6f 01000010 10000010 15000000 eaffffff 17000000"),
                argumentSet(
                        "a step on a boat",
                        walked(VehicleKind.BOAT),
                        "7e 01000010 10000010 0b000000 f4ffffff 0d000000 0e000000 f1ffffff 10000000"),
                argumentSet(
                        "a stop on deck",
                        PassengerStopped.builder()
                                .handle(PLAYER)
                                .vehicleHandle(SHIP)
                                .x(11)
                                .y(-12)
                                .z(13)
                                .heading(17)
                                .build(),
                        "7f 01000010 10000010 0b000000 f4ffffff 0d000000 11000000"),
                argumentSet(
                        "a scheduled airship",
                        shown(VehicleKind.AIRSHIP, null),
                        "fe 6100 10000010 01000000 feffffff 03000000 04000000 00000000 18010000 d0070000"
                                + " 00000000".repeat(9)),
                argumentSet(
                        "a clan airship",
                        shown(VehicleKind.AIRSHIP, helm(CAPTAIN)),
                        "fe 6100 10000010 01000000 feffffff 03000000 04000000 02000010 18010000 d0070000 11000010 6e010000 00000000 6b000000 5c010000 00000000 69000000 4e020000 58020000"),
                argumentSet(
                        "a clan airship without a captain",
                        shown(VehicleKind.AIRSHIP, helm(null)),
                        "fe 6100 10000010 01000000 feffffff 03000000 04000000 00000000 18010000 d0070000 11000010 6e010000 00000000 6b000000 5c010000 00000000 69000000 4e020000 58020000"),
                argumentSet(
                        "on board of an airship",
                        boarded(VehicleKind.AIRSHIP),
                        "fe 6400 01000010 10000010 0b000000 f4ffffff 0d000000"),
                argumentSet(
                        "ashore from an airship",
                        ashore(VehicleKind.AIRSHIP),
                        "fe 6500 01000010 10000010 15000000 eaffffff 17000000"),
                argumentSet(
                        "an airship sails",
                        sailed(VehicleKind.AIRSHIP),
                        "fe 6600 10000010 07000000 f8ffffff 09000000 01000000 feffffff 03000000"),
                argumentSet(
                        "an airship stops",
                        new VehicleStopped(SHIP, VehicleKind.AIRSHIP, PLACE),
                        "fe 6700 10000010 01000000 feffffff 03000000 04000000"),
                argumentSet(
                        "a step on an airship",
                        walked(VehicleKind.AIRSHIP),
                        "fe 6e00 01000010 10000010 0b000000 f4ffffff 0d000000 11000000"),
                argumentSet(
                        "the destinations of a dock",
                        new AirshipDestinationsShown(
                                100,
                                List.of(AirshipDestinationsShown.Destination.builder()
                                        .number(-1)
                                        .fuel(40)
                                        .x(31)
                                        .y(-32)
                                        .z(33)
                                        .build())),
                        "fe 9b00 64000000 01000000 ffffffff 28000000 1f000000 e0ffffff 21000000"));
    }

    @ParameterizedTest(name = "{argumentSetName}")
    @MethodSource("frames")
    void map_shouldGiveTheseFrames(ViewEvent event, String expected) {
        final Object packets = Rows.packet(new VehicleMappers().rows(), event);

        final String actual = (packets instanceof List<?> several ? several : List.of(packets))
                .stream().map(VehicleMappersTest::hex).collect(Collectors.joining("|"));

        assertThat(actual).isEqualTo(expected.replace(" ", ""));
    }

    @Test
    void map_shouldTellTheLineOfAHarbourAsASystemMessage() {
        assertThat(Rows.packet(
                        new VehicleMappers().rows(),
                        new VoyageAnnounced(MessageKey.THE_FERRY_HAS_ARRIVED_AT_GIRAN_HARBOR)))
                .isEqualTo(new SSystemMsg(992, List.of()));
    }

    private static String hex(Object packet) {
        final ByteBuf out = Unpooled.buffer();
        ((WirePacket) packet).write(out);
        return ByteBufUtil.hexDump(out);
    }
}
