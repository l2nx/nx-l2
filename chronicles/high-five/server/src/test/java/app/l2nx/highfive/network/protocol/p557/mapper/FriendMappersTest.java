/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.friend.view.FriendAdded;
import app.l2nx.highfive.friend.view.FriendInvited;
import app.l2nx.highfive.friend.view.FriendPresenceChanged;
import app.l2nx.highfive.friend.view.FriendRemoved;
import app.l2nx.highfive.friend.view.FriendSaid;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.friend.view.FriendsShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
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

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void event_shouldBeWrittenAsTheClientReadsIt(ViewEvent event, String expected) {
        final WirePacket packet = (WirePacket) Rows.packet(new FriendMappers().rows(), event);
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> event_shouldBeWrittenAsTheClientReadsIt() {
        return Stream.of(
                arguments(new FriendInvited("A"), "830041000000"),
                arguments(
                        new FriendsShown(List.of(HERE, AWAY)),
                        "7502000000110000004100000001000000110000005500000058000000000012000000420000000000000000000000140000000a0000000000"),
                arguments(new FriendAdded(HERE), "760100000011000000410000000100000011000000"),
                arguments(new FriendRemoved(AWAY), "570100000042000000"),
                arguments(new FriendPresenceChanged(HERE), "590100000041000000"),
                arguments(new FriendPresenceChanged(AWAY), "59000000004200000012000000"),
                arguments(new FriendSaid("A", "B", "Hi"), "78000000004200000041000000480069000000"));
    }
}
