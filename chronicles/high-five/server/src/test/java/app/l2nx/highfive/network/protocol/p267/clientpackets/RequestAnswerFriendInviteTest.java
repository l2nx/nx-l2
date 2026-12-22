/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.friend.FriendInvitation;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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
class RequestAnswerFriendInviteTest {
    private static final int ACCEPT = 1;
    private static final int PLAYER = 268_400_000;
    private static final int REQUESTOR = 268_400_001;

    private final Player player = mock(Player.class);
    private final Player requestor = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final CharacterRelationRepository relations = mock(CharacterRelationRepository.class);
    private MockedStatic<World> world;
    private MockedStatic<CharInfoTable> names;

    @BeforeEach
    void setUp() {
        new CharacterRelationsManager(relations, mock(CharacterRepository.class), mock(BackgroundQueries.class));
        when(client.getPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(requestor.getObjectId()).thenReturn(REQUESTOR);
        world = mockStatic(World.class);
        world.when(() -> World.getPlayer(PLAYER)).thenReturn(player);
        world.when(() -> World.getPlayer(REQUESTOR)).thenReturn(requestor);
        when(player.getBlockList()).thenReturn(new BlockList(player));
        when(requestor.getBlockList()).thenReturn(new BlockList(requestor));
        RequestingPlayers.asksWithoutALimit(requestor);
        WorldLoopExtension.runInPass(() -> PlayerRequests.ask(requestor, player, new FriendInvitation()));
        names = mockStatic(CharInfoTable.class);
        names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));
    }

    @AfterEach
    void tearDown() {
        names.close();
        world.close();
    }

    @ParameterizedTest(name = "requestor {0}, player {1} -> requestor {2}, player {3}")
    @CsvSource({
        "128, 127, YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST,"
                + " THE_FRIEND_S_LIST_OF_THE_PERSON_YOU_ARE_TRYING_TO_ADD_IS_FULL_SO_REGISTRATION_IS_NOT_POSSIBLE",
        "127, 128, THE_FRIEND_S_LIST_OF_THE_PERSON_YOU_ARE_TRYING_TO_ADD_IS_FULL_SO_REGISTRATION_IS_NOT_POSSIBLE,"
                + " YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST",
        "128, 128, YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST,"
                + " YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST"
    })
    void run_shouldRefuseTheFriendship_whenAFriendListIsFull(
            int requestorFriends, int playerFriends, MessageKey expectedForRequestor, MessageKey expectedForPlayer) {
        when(requestor.getFriendCount()).thenReturn(requestorFriends);
        when(player.getFriendCount()).thenReturn(playerFriends);

        WorldLoopExtension.runInPass(this::accept);

        verify(requestor, never()).addFriend(anyInt());
        verify(player, never()).addFriend(anyInt());
        verify(requestor).tell(MessageShown.of(expectedForRequestor));
        verify(player).tell(MessageShown.of(expectedForPlayer));
    }

    @Test
    void run_shouldStoreNoFriend_whenTheRequesterIsGone() {
        world.when(() -> World.getPlayer(REQUESTOR)).thenReturn(null);

        WorldLoopExtension.runInPass(this::accept);

        verify(player, never()).addFriend(anyInt());
        verify(requestor, never()).addFriend(anyInt());
        verify(player, never()).tell(any(ViewEvent.class));
        verify(player, never()).tell(any(MessageKey.class));
        verify(player, never()).sendPacket(any(ServerPacket.class));
        verifyNoInteractions(relations);
    }

    @Test
    void run_shouldRefuseTheFriendship_whenOneOfThemIsInTheOlympiadByNow() {
        when(requestor.isInOlympiadMode()).thenReturn(true);

        WorldLoopExtension.runInPass(this::accept);

        verify(player, never()).addFriend(anyInt());
        verify(player)
                .tell(
                        MessageShown.of(
                                MessageKey
                                        .A_USER_CURRENTLY_PARTICIPATING_IN_THE_OLYMPIAD_CANNOT_SEND_PARTY_AND_FRIEND_INVITATIONS));
    }

    @Test
    void run_shouldAddTheFriendship_whenBothListsHaveRoomForOneMore() {
        when(requestor.getFriendCount()).thenReturn(127);
        when(player.getFriendCount()).thenReturn(127);

        WorldLoopExtension.runInPass(this::accept);

        verify(requestor).addFriend(PLAYER);
        verify(player).addFriend(REQUESTOR);
    }

    private void accept() {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(ACCEPT);
        final RequestAnswerFriendInvite packet = new RequestAnswerFriendInvite();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
