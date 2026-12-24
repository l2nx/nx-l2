/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomEvents;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MatchingMappersTest {
    private final P267Mappers mappers =
            new P267Mappers(List.of(), List.of(new MatchingMappers(), new ChannelRoomMappers()));

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheClientReadsIt(ViewEvent event, String expected) {
        assertThat(bytes(event)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheClientReadsIt() {
        return Stream.of(
                arguments(RoomEvents.SHOWN, "9d07000000090000000200000003000000010000000500000041000000b8e6"),
                arguments(
                        RoomEvents.MEMBERS,
                        "fe0800010000000100000011000000420000005800000055000000050000000200000000000000"),
                arguments(RoomEvents.LEFT, "fe0a0002000000110000004200000058000000550000000500000002000000"),
                arguments(RoomClosed.INSTANCE, "fe0900"),
                arguments(
                        RoomEvents.LISTED,
                        "9c110000000100000007000000410000000500000002000000030000000900000042000000010000005800000042000000"),
                arguments(
                        new ChannelRoomsListed(2, List.of(new ChannelRoomsListed.Row(RoomEvents.SHOWN, "B", 4))),
                        "fe9c0002000000010000000700000041000000050000000200000003000000040000000900000042000000"),
                arguments(new RoomInvited("A", "B"), "fe350041000000"),
                arguments(RoomEvents.SEEKERS, "fe36004100000001000000420000005800000055000000"));
    }

    private String bytes(ViewEvent event) {
        final ByteBuf frame = mappers.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
