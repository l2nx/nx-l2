/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.login.c621.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.bytes;
import static app.l2nx.codec.test.GoldenBytes.hex;
import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.GoldenBytes.written;
import static app.l2nx.protocol.login.c621.serverpackets.ServerList.CharacterCountsLayout.COUNTED;
import static app.l2nx.protocol.login.c621.serverpackets.ServerList.CharacterCountsLayout.PER_SERVER_PAIRS;
import static app.l2nx.protocol.login.c621.serverpackets.ServerList.CharacterCountsLayout.PER_SERVER_TRIPLETS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import app.l2nx.codec.crypt.XorChecksum;
import app.l2nx.protocol.login.c621.serverpackets.ServerList.CharacterCountsLayout;
import app.l2nx.protocol.login.c621.serverpackets.ServerList.Characters;
import app.l2nx.protocol.login.c621.serverpackets.ServerList.Server;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ServerListTest {
    // 2 servers, last server 1
    private static final String HEADER = "02" + "01";
    // id 1, 192.168.0.10, port 7777, age 18, pvp, 25 of 1000 players, up, type 1, no brackets
    private static final String SERVER_1 =
            "01" + "c0a8000a" + "611e0000" + "12" + "01" + "1900" + "e803" + "01" + "01000000" + "00";
    // id 2, 10.0.0.2, port 7778, age 0, no pvp, 0 of 500 players, down, types 4 and 32, brackets
    private static final String SERVER_2 =
            "02" + "0a000002" + "621e0000" + "00" + "00" + "0000" + "f401" + "00" + "24000000" + "01";
    // marker 0, 2 entries: 3 characters on server 1 (2 pending deletion: 3600 s, 60 s), 1 on server 2
    private static final String CHARACTERS =
            "0000" + "02" + "01" + "03" + "02" + "100e0000" + "3c000000" + "02" + "01" + "00";
    private static final String BODY = HEADER + SERVER_1 + SERVER_2 + CHARACTERS;

    private static final ServerList PACKET = ServerList.builder()
            .servers(List.of(
                    Server.builder()
                            .id(1)
                            .ip(new byte[] {(byte) 192, (byte) 168, 0, 10})
                            .port(7777)
                            .ageLimit(18)
                            .pvp(true)
                            .currentPlayers(25)
                            .maxPlayers(1000)
                            .up(true)
                            .serverType(1)
                            .brackets(false)
                            .build(),
                    Server.builder()
                            .id(2)
                            .ip(new byte[] {10, 0, 0, 2})
                            .port(7778)
                            .ageLimit(0)
                            .pvp(false)
                            .currentPlayers(0)
                            .maxPlayers(500)
                            .up(false)
                            .serverType(4 | 32)
                            .brackets(true)
                            .build()))
            .lastServer(1)
            .characters(List.of(
                    Characters.builder()
                            .serverId(1)
                            .count(3)
                            .pendingDeletion(new int[] {3600, 60})
                            .build(),
                    Characters.builder()
                            .serverId(2)
                            .count(1)
                            .pendingDeletion(new int[0])
                            .build()))
            .build();

    @Nested
    class Write {
        @Test
        void write_shouldWriteTheServersThenTheCharactersPerServer() {
            assertThat(written(PACKET::write)).isEqualTo("04" + BODY);
        }

        @Test
        void write_shouldWriteTheEmptyList_whenNoServerIsOpenAndNoCharacterArrived() {
            final ServerList empty = ServerList.builder()
                    .servers(List.of())
                    .lastServer(1)
                    .characters(List.of())
                    .build();

            assertThat(written(empty::write)).isEqualTo("04" + "00" + "01" + "0000" + "00");
        }
    }

    @Nested
    class Read {
        private static final String HEADER_1 = "01" + "01";
        // LoginFrameCipher.server in the session phase: 4-byte header, a block of padding and an 8-byte trailer
        private static final int SESSION_HEADER = 4;
        private static final int BLOCK = 8;
        private static final int TRAILER = 8;

        @Test
        void read_shouldReadBackWhatWriteWrote() {
            final ServerList actual = read(framed(BODY), body -> ServerList.read(body, COUNTED));

            assertThat(actual).isEqualTo(PACKET);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @MethodSource("tails")
        void read_shouldReadTheCharacterCounts_whenTheTailHasTheGivenLayout(
                CharacterCountsLayout layout, String servers, String tail, List<Characters> expected) {
            final ServerList actual = read(framed(servers + tail), body -> ServerList.read(body, layout));

            assertThat(actual.characters()).isEqualTo(expected);
        }

        static Stream<Arguments> tails() {
            final String oneServer = HEADER_1 + SERVER_1;
            final String twoServers = HEADER + SERVER_1 + SERVER_2;
            final Characters threeOnServer1 = characters(1, 3);
            final Characters oneOnServer2 = characters(2, 1);
            return Stream.of(
                    Arguments.of(
                            COUNTED,
                            oneServer,
                            "0000" + "01" + "01" + "03" + "01" + "100e0000",
                            List.of(threeOnServer1.toBuilder()
                                    .pendingDeletion(new int[] {3600})
                                    .build())),
                    Arguments.of(COUNTED, twoServers, CHARACTERS, PACKET.characters()),
                    Arguments.of(PER_SERVER_TRIPLETS, oneServer, "a400" + "010300", List.of(threeOnServer1)),
                    Arguments.of(
                            PER_SERVER_TRIPLETS,
                            twoServers,
                            "a400" + "010300" + "020100",
                            List.of(threeOnServer1, oneOnServer2)),
                    Arguments.of(PER_SERVER_PAIRS, oneServer, "a400" + "0103", List.of(threeOnServer1)),
                    Arguments.of(PER_SERVER_PAIRS, twoServers, "a400", List.of()),
                    Arguments.of(
                            PER_SERVER_PAIRS,
                            twoServers,
                            "a400" + "0103" + "0201",
                            List.of(threeOnServer1, oneOnServer2)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("mismatches")
        void read_shouldFail_whenTheTailDoesNotHaveTheGivenLayout(
                String mismatch, CharacterCountsLayout layout, String tail) {
            final String body = framed(HEADER + SERVER_1 + SERVER_2 + tail);

            assertThatThrownBy(() -> read(body, frame -> ServerList.read(frame, layout)))
                    .isInstanceOf(PacketDecodeException.class);
        }

        static Stream<Arguments> mismatches() {
            return Stream.of(
                    Arguments.of("counted list behind marker 0xA4", COUNTED, "a400" + "0103" + "0201"),
                    Arguments.of("triplets behind marker 0", PER_SERVER_TRIPLETS, CHARACTERS),
                    Arguments.of("pairs behind marker 0", PER_SERVER_PAIRS, CHARACTERS),
                    Arguments.of("triplets out of server order", PER_SERVER_TRIPLETS, "a400" + "020100" + "010300"),
                    Arguments.of("pairs out of server order", PER_SERVER_PAIRS, "a400" + "0201" + "0103"),
                    Arguments.of("triplets read as pairs", PER_SERVER_PAIRS, "a400" + "010300" + "020100"),
                    Arguments.of("pairs read as triplets", PER_SERVER_TRIPLETS, "a400" + "0103" + "0201"));
        }

        @Test
        void read_shouldFail_whenTheBodyStopsInsideTheCharacterCounts() {
            final String body = HEADER + SERVER_1 + SERVER_2 + "a400" + "0103";

            assertThatThrownBy(() -> read(body, frame -> ServerList.read(frame, PER_SERVER_PAIRS)))
                    .isInstanceOf(PacketDecodeException.class);
        }

        @Test
        void read_shouldFail_whenTheBodyStopsInsideAServer() {
            final String body = HEADER + SERVER_1.substring(0, 10);

            assertThatThrownBy(() -> read(body, frame -> ServerList.read(frame, COUNTED)))
                    .isInstanceOf(PacketDecodeException.class);
        }

        private static Characters characters(int serverId, int count) {
            return Characters.builder()
                    .serverId(serverId)
                    .count(count)
                    .pendingDeletion(new int[0])
                    .build();
        }

        /**
         * The body as the server's decrypted session frame carries it: after the packet come zeros up to the length
         * the server pads to, the checksum in the last word.
         */
        private static String framed(String body) {
            final byte[] packet = bytes("04" + body);
            final int withHeader = packet.length + SESSION_HEADER;
            final int length = withHeader + (BLOCK - (withHeader % BLOCK)) + TRAILER;
            final ByteBuf frame = Unpooled.buffer(length).writeBytes(packet).writeZero(length - packet.length);
            try {
                XorChecksum.append(frame, 0, length);
                return hex(ByteBufUtil.getBytes(frame, 1, length - 1));
            } finally {
                frame.release();
            }
        }
    }

    @Nested
    class Construct {
        @Test
        void server_shouldRefuseAnAddressThatIsNotIpv4() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> Server.builder().ip(new byte[16]).build());
        }

        @Test
        void server_shouldKeepItsOwnCopy_whenTheCallerChangesTheAddress() {
            final byte[] ip = {10, 0, 0, 2};
            final Server server = PACKET.servers().get(1).toBuilder().ip(ip).build();

            ip[0] = 1;
            server.ip()[1] = 1;

            assertThat(server)
                    .isEqualTo(PACKET.servers().get(1))
                    .hasSameHashCodeAs(PACKET.servers().get(1));
        }

        @Test
        void characters_shouldKeepItsOwnCopy_whenTheCallerChangesTheDeletionTimes() {
            final int[] pendingDeletion = {3600, 60};
            final Characters characters = PACKET.characters().get(0).toBuilder()
                    .pendingDeletion(pendingDeletion)
                    .build();

            pendingDeletion[0] = 1;
            characters.pendingDeletion()[1] = 1;

            assertThat(characters)
                    .isEqualTo(PACKET.characters().get(0))
                    .hasSameHashCodeAs(PACKET.characters().get(0));
        }

        @Test
        void server_shouldNameTheMissingAddress() {
            assertThatNullPointerException()
                    .isThrownBy(() -> Server.builder().build())
                    .withMessage("ip");
        }

        @Test
        void characters_shouldNameTheMissingDeletionTimes() {
            assertThatNullPointerException()
                    .isThrownBy(() -> Characters.builder().build())
                    .withMessage("pendingDeletion");
        }

        @Test
        void serverList_shouldNameTheMissingList() {
            assertThatNullPointerException()
                    .isThrownBy(() -> PACKET.toBuilder().characters(null).build())
                    .withMessage("characters");
        }

        @Test
        void toString_shouldPrintTheAddressAndTheDeletionTimes() {
            assertThat(PACKET.toString()).contains("ip=192.168.0.10").contains("pendingDeletion=[3600, 60]");
        }
    }
}
