/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendAddRequest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestFriendInviteTest {
    private static final String FRIEND_NAME = "Bob";

    private final Player player = mock(Player.class);
    private final Player friend = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private MockedStatic<World> world;

    @BeforeEach
    void setUp() {
        new CharacterRelationsManager(
                mock(CharacterRelationRepository.class),
                mock(CharacterRepository.class),
                mock(BackgroundQueries.class));
        when(client.getPlayer()).thenReturn(player);
        when(player.getBlockList()).thenReturn(new BlockList(player));
        when(friend.getBlockList()).thenReturn(new BlockList(friend));
        RequestingPlayers.asksWithoutALimit(player);
        when(friend.isOnline()).thenReturn(true);
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(FRIEND_NAME)).thenReturn(friend);
    }

    @AfterEach
    void tearDown() {
        world.close();
    }

    @ParameterizedTest(name = "inviter {0}, friend {1} -> {2}")
    @CsvSource({
        "128, 127, YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST",
        "127, 128, THE_FRIEND_S_LIST_OF_THE_PERSON_YOU_ARE_TRYING_TO_ADD_IS_FULL_SO_REGISTRATION_IS_NOT_POSSIBLE"
    })
    void run_shouldRefuseTheInvitation_whenAFriendListIsFull(
            int playerFriends, int friendFriends, MessageKey expected) {
        when(player.getFriendCount()).thenReturn(playerFriends);
        when(friend.getFriendCount()).thenReturn(friendFriends);

        WorldLoopExtension.runInPass(this::send);

        verify(player).tell(MessageShown.of(expected));
        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(friend)))
                .isFalse();
        verify(friend, never()).sendPacket(any(ServerPacket.class));
    }

    @Test
    void run_shouldSendTheInvitation_whenBothListsHaveRoomForOneMore() {
        when(player.getFriendCount()).thenReturn(127);
        when(friend.getFriendCount()).thenReturn(127);

        WorldLoopExtension.runInPass(this::send);

        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(friend)))
                .isTrue();
        verify(friend).sendPacket(isA(FriendAddRequest.class));
    }

    private void send() {
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence(FRIEND_NAME, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        final RequestFriendInvite packet = new RequestFriendInvite();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
