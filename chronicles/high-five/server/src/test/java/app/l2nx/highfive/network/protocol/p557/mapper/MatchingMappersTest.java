/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.matching.view.PartyRoomAnnounced;
import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomEvents;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MatchingMappersTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheClientReadsIt(ViewEvent event, String expected) {
        final ByteBuf out = Unpooled.buffer();
        ((WirePacket) Rows.packet(new MatchingMappers().rows(), event)).write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheClientReadsIt() {
        return Stream.of(
                arguments(RoomEvents.SHOWN, "9d07000000090000000200000003000000010000000500000041000000"),
                arguments(
                        RoomEvents.MEMBERS,
                        "fe080001000000010000001100000042000000580000005500000005000000020000000100000050000000"),
                arguments(
                        RoomEvents.LEFT,
                        "fe0a00020000001100000042000000580000005500000005000000020000000100000050000000"),
                arguments(RoomClosed.INSTANCE, "fe0900"),
                arguments(
                        new PartyRoomAnnounced(17, "B", RoomEvents.SHOWN, 4),
                        "febe03" + "01004200" + "01004100" + "0000000000000000" + "07000000020000000300000004000000"
                                + "00000000000000"),
                arguments(
                        RoomEvents.LISTED,
                        "9c1100000001000000070000004100000005000000020000000300000009000000420000000100000058000000420000000000000000000000"),
                arguments(new RoomInvited("A", "B"), "fe35004100000042000000"),
                arguments(
                        RoomEvents.SEEKERS, "fe36004100000001000000420000005800000055000000050000000100000050000000"));
    }
}
