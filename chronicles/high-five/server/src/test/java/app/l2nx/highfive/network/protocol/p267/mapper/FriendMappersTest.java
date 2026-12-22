/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.friend.view.FriendAdded;
import app.l2nx.highfive.friend.view.FriendInvited;
import app.l2nx.highfive.friend.view.FriendPresenceChanged;
import app.l2nx.highfive.friend.view.FriendRemoved;
import app.l2nx.highfive.friend.view.FriendSaid;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.friend.view.FriendsShown;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class FriendMappersTest {
    private static final FriendView HERE = FriendView.builder()
            .handle(0x11)
            .name("A")
            .online(true)
            .level(85)
            .classId(88)
            .build();
    private static final FriendView AWAY =
            FriendView.builder().handle(0x12).name("B").level(20).classId(10).build();

    private final P267Mappers mappers = new P267Mappers(List.of(), List.of(new FriendMappers()));

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheOldPacketWas(ViewEvent event, String expected) {
        assertThat(mappers.frameVariant(event, null)).isNotNull();
        assertThat(bytes(event)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheOldPacketWas() {
        return Stream.of(
                arguments(new FriendInvited("A"), "834100000000000000"),
                arguments(
                        new FriendsShown(List.of(HERE, AWAY)),
                        "75020000001100000041000000010000001100000012000000420000000000000000000000"),
                arguments(new FriendAdded(HERE), "760100000011000000410000000100000011000000"),
                arguments(new FriendRemoved(AWAY), "760300000012000000420000000000000000000000"),
                arguments(new FriendPresenceChanged(HERE), "77010000004100000011000000"),
                arguments(new FriendSaid("A", "B", "Hi"), "78000000004200000041000000480069000000"));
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
