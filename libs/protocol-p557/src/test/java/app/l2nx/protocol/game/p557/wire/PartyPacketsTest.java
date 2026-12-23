/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PartyPacketsTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource
    void serverPackets_shouldHaveTheLayoutOfTheClient(WirePacket packet, String expected) {
        assertThat(ByteBufUtil.hexDump(written(packet))).isEqualTo(expected);
    }

    static Stream<Arguments> serverPackets_shouldHaveTheLayoutOfTheClient() {
        return Stream.of(
                arguments(
                        new SPartySmallWindowUpdate(9, 1, 2, 3, 4, 5, 6, 85, 88, 7),
                        "52" + "09000000" + "ff02" + "01000000" + "02000000" + "03000000" + "04000000" + "05000000"
                                + "06000000" + "55" + "5800" + "07000000"),
                arguments(
                        new SPartySpelledInfo(2, 9, List.of(new AbnormalIcon(3, 37, 1_002, 30))),
                        "f4" + "02000000" + "09000000" + "01000000" + "03000000" + "2500" + "ea03" + "00000000"
                                + "1e00"),
                // An hour is still a short, half a day is not.
                arguments(
                        new SAbnormalStatusUpdate(
                                List.of(new AbnormalIcon(4, 1, 0, -1), new AbnormalIcon(5, 1, 0, 43_200))),
                        "85" + "0200" + "04000000" + "0100" + "0000" + "00000000" + "ffff" + "05000000" + "0100"
                                + "0000" + "00000000" + "ff7f" + "c0a80000"),
                arguments(
                        new SExOlympiadSpelledInfo(9, List.of(new AbnormalIcon(4, 1, 0, 15))),
                        "fe" + "7c00" + "09000000" + "01000000" + "04000000" + "0100" + "0000" + "00000000" + "0f00"),
                arguments(
                        new SShortBuffStatusUpdate(new AbnormalIcon(2_037, 1, 0, 15)),
                        "fa" + "f5070000" + "0100" + "0000" + "0f000000"),
                arguments(new SShortBuffStatusUpdate(null), "fa" + "00".repeat(12)),
                arguments(new SAskJoinParty("A", 3), "39" + "41000000" + "03000000"),
                arguments(new SJoinParty(-1, 0), "3a" + "ffffffff" + "00000000"),
                arguments(new SJoinParty(1, 3), "3a" + "01000000" + "03000000" + "00000000".repeat(2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void clientPackets_shouldBeReadAsTheyAreWritten(
            WirePacket packet, int opcodeBytes, String expected, Function<ByteBuf, WirePacket> decoder) {
        final ByteBuf frame = written(packet);

        assertThat(ByteBufUtil.hexDump(frame)).isEqualTo(expected);
        assertThat(decoder.apply(frame.skipBytes(opcodeBytes))).isEqualTo(packet);
    }

    static Stream<Arguments> clientPackets_shouldBeReadAsTheyAreWritten() {
        return Stream.of(
                client(new CJoinParty("A", 3), 1, "42" + "41000000" + "03000000", CJoinParty::decode),
                client(new CAnswerJoinParty(-1), 1, "43" + "ffffffff", CAnswerJoinParty::decode),
                client(new COustPartyMember("A"), 1, "45" + "41000000", COustPartyMember::decode),
                client(new CExHandOverPartyMaster("A"), 3, "d00c00" + "41000000", CExHandOverPartyMaster::decode));
    }

    private static Arguments client(
            WirePacket packet, int opcodeBytes, String expected, Function<ByteBuf, WirePacket> decoder) {
        return arguments(packet, opcodeBytes, expected, decoder);
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
