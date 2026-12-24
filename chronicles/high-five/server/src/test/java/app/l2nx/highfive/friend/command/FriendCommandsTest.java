/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.friend.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.friend.view.FriendAdded;
import app.l2nx.highfive.friend.view.FriendInvited;
import app.l2nx.highfive.friend.view.FriendPresenceChanged;
import app.l2nx.highfive.friend.view.FriendSaid;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.friend.view.FriendsShown;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterSummaryRow;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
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
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FriendCommandsTest {
    private static final int ABSENT = 268_300_900;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = player("Ann");
    private final Player bob = player("Bob");
    private final CharInfoTable names = mock(CharInfoTable.class);
    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final List<Runnable> queries = new ArrayList<>();
    private final Friendships friendships = new Friendships(
            mock(CharacterRelationRepository.class),
            characters,
            new BackgroundQueries(queries::add, mock(TaskScheduler.class)));
    private MockedStatic<CharInfoTable> namesInstance;
    private MockedStatic<IdManager> ids;

    private Player player(String name) {
        final Player player = players.enter(name);
        when(player.isOnline()).thenReturn(true);
        when(player.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(player.getLevel()).thenReturn(40);
        final UUID id = new UUID(0, player.getObjectId());
        when(player.getCharacterId()).thenReturn(id);
        return player;
    }

    @BeforeEach
    void nameEverybody() {
        when(names.getNameById(anyInt())).thenReturn("Gone");
        for (Player player : List.of(ann, bob)) {
            final int handle = player.getObjectId();
            final String name = player.getName();
            when(names.getNameById(handle)).thenReturn(name);
            when(names.getIdByName(name)).thenReturn(handle);
        }
        namesInstance = mockStatic(CharInfoTable.class);
        namesInstance.when(CharInfoTable::getInstance).thenReturn(names);
        final IdManager manager = mock(IdManager.class);
        when(manager.findId(anyInt())).thenReturn(Optional.of(new UUID(0, ABSENT)));
        ids = mockStatic(IdManager.class);
        ids.when(IdManager::getInstance).thenReturn(manager);
    }

    @AfterEach
    void leaveTheWorld() {
        List.of(namesInstance, ids).forEach(MockedStatic::close);
        players.close();
    }

    private static <C extends Command> void send(ContextCommandHandler<Player, C> handler, Player player, C command) {
        WorldLoopExtension.runInPass(() -> handler.handle(player, command));
    }

    private void annInvitesBob() {
        send(new InviteFriendHandler(), ann, new InviteFriend("Bob"));
    }

    private void bobAnswers(boolean accepted) {
        send(new AnswerFriendInvitationHandler(friendships), bob, new AnswerFriendInvitation(accepted));
    }

    private static void haveFriends(Player player, int count) {
        WorldLoopExtension.runInPass(() -> FriendLists.restore(
                player, IntStream.rangeClosed(1, count).boxed().toList()));
    }

    private boolean areFriends() {
        return WorldLoopExtension.callInPass(() -> {
            final boolean annHasBob = FriendLists.isFriend(ann, bob.getObjectId());
            assertThat(FriendLists.isFriend(bob, ann.getObjectId())).isEqualTo(annHasBob);
            return annHasBob;
        });
    }

    private static FriendView view(Player player) {
        return FriendView.builder()
                .handle(player.getObjectId())
                .name(player.getName())
                .online(true)
                .level(40)
                .classId(PlayerClass.FIGHTER.getId())
                .build();
    }

    @Test
    void invitation_shouldMakeFriendsOfBoth_whenItIsAccepted() {
        haveFriends(ann, 127);
        haveFriends(bob, 127);

        annInvitesBob();
        verify(bob).tell(new FriendInvited("Ann"));
        bobAnswers(true);

        assertThat(areFriends()).isTrue();
        verify(ann).tell(new FriendAdded(view(bob)));
        verify(bob).tell(new FriendAdded(view(ann)));
    }

    @Test
    void invitation_shouldMakeNoFriends_andRest_whenItIsDeclined() {
        annInvitesBob();
        bobAnswers(false);

        assertThat(areFriends()).isFalse();
        verify(ann).tell(MessageKey.YOU_HAVE_FAILED_TO_ADD_A_FRIEND_TO_YOUR_FRIENDS_LIST);

        annInvitesBob();
        verify(bob, times(1)).tell(any(FriendInvited.class));
    }

    @ParameterizedTest(name = "the inviter has {0} friends, the other one {1}")
    @CsvSource({
        "128, 127, YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST",
        "127, 128, THE_FRIEND_S_LIST_OF_THE_PERSON_YOU_ARE_TRYING_TO_ADD_IS_FULL_SO_REGISTRATION_IS_NOT_POSSIBLE"
    })
    void invitation_shouldNotBeSent_whenAListIsFull(int ofAnn, int ofBob, MessageKey expected) {
        haveFriends(ann, ofAnn);
        haveFriends(bob, ofBob);

        annInvitesBob();

        verify(ann).tell(MessageShown.of(expected));
        verify(bob, never()).tell(any(FriendInvited.class));
        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(bob)))
                .isFalse();
    }

    @Test
    void answer_shouldObeyTheRulesOfTheInvitation() {
        annInvitesBob();
        WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(ann, 1, 1, 0));

        bobAnswers(true);

        assertThat(areFriends()).isFalse();
        verify(bob)
                .tell(
                        MessageShown.of(
                                MessageKey
                                        .A_USER_CURRENTLY_PARTICIPATING_IN_THE_OLYMPIAD_CANNOT_SEND_PARTY_AND_FRIEND_INVITATIONS));
    }

    @Test
    void endFriendship_shouldRefuse_whoIsNoFriend() {
        send(new EndFriendshipHandler(friendships), ann, new EndFriendship("Bob"));

        assertThat(queries).isEmpty();
        // A hold keeps its character from entering and leaving: nobody may take one of a stranger.
        assertThat(WorldLoopExtension.callInPass(() -> List.of(
                        WorldPartition.inFlightAggregates().isInFlight(ann.getCharacterId()),
                        WorldPartition.inFlightAggregates().isInFlight(bob.getCharacterId()))))
                .containsExactly(false, false);
        verify(ann)
                .tell(MessageShown.builder(MessageKey.C1_IS_NOT_ON_YOUR_FRIEND_LIST)
                        .text("Bob")
                        .build());
    }

    @ParameterizedTest(name = "a friend: {0}, banned from the chat: {1}")
    @CsvSource({"true, false, 1", "true, true, 0", "false, false, 0"})
    void sayToFriend_shouldReachAFriendOnly_ofWhoMayTalk(boolean friend, boolean banned, int heard) {
        if (friend) {
            WorldLoopExtension.runInPass(() -> FriendLists.restore(bob, List.of(ann.getObjectId())));
        }
        when(ann.isChatBanned()).thenReturn(banned);

        send(new SayToFriendHandler(), ann, new SayToFriend("Bob", "Hello"));

        verify(bob, times(heard)).tell(new FriendSaid("Ann", "Bob", "Hello"));
    }

    @Test
    void showFriends_shouldAskTheDatabaseOnce_forAllWhoAreNotInTheWorld() {
        WorldLoopExtension.runInPass(() -> FriendLists.restore(ann, List.of(bob.getObjectId(), ABSENT)));
        doReturn(List.of(new CharacterSummaryRow(ABSENT, "Gone", 88, 80)))
                .when(characters)
                .findSummaries(any());

        send(new ShowFriendsHandler(friendships), ann, new ShowFriends());
        send(new ShowFriendsHandler(friendships), ann, new ShowFriends());
        assertThat(queries).as("the second one while the first runs").hasSize(1);
        verify(ann, never()).tell(any(FriendsShown.class));

        queries.removeFirst().run();
        WorldLoopExtension.runInPass(() -> {});
        verify(ann)
                .tell(new FriendsShown(List.of(
                        view(bob),
                        FriendView.builder()
                                .handle(ABSENT)
                                .name("Gone")
                                .level(80)
                                .classId(88)
                                .build())));

        send(new ShowFriendsHandler(friendships), ann, new ShowFriends());
        assertThat(queries).as("after the answer").hasSize(1);
    }

    @Test
    void showFriends_shouldNotAskTheDatabase_whenAllAreInTheWorld() {
        WorldLoopExtension.runInPass(() -> FriendLists.restore(ann, List.of(bob.getObjectId())));

        send(new ShowFriendsHandler(friendships), ann, new ShowFriends());

        assertThat(queries).isEmpty();
        verify(ann).tell(new FriendsShown(List.of(view(bob))));
    }

    private void hideBob(boolean hidden) {
        when(bob.isGM()).thenReturn(true);
        when(bob.isInvisible()).thenReturn(hidden);
        WorldLoopExtension.runInPass(() -> HiddenGameMasters.refresh(bob));
    }

    private void befriendAnnAndBob() {
        WorldLoopExtension.runInPass(() -> {
            FriendLists.restore(ann, List.of(bob.getObjectId()));
            FriendLists.restore(bob, List.of(ann.getObjectId()));
        });
    }

    @Test
    void hiddenGameMaster_shouldBeAway_whereverAFriendLooks() {
        befriendAnnAndBob();
        hideBob(true);

        send(new ShowFriendsHandler(friendships), ann, new ShowFriends());
        send(new ListFriendsHandler(), ann, new ListFriends());
        send(new SayToFriendHandler(), ann, new SayToFriend("Bob", "Hello"));

        verify(ann)
                .tell(new FriendsShown(
                        List.of(view(bob).toBuilder().online(false).build())));
        verify(ann)
                .tell(MessageShown.builder(MessageKey.S1_CURRENTLY_OFFLINE)
                        .text("Bob")
                        .build());
        verify(ann).tell(MessageKey.PLAYER_NOT_ONLINE);
        verify(bob, never()).tell(any(FriendSaid.class));
    }

    @Test
    void hiddenGameMaster_shouldEnterAndLeaveUnnoticed_andShowUpWhenVisible() {
        final RecordingPort annsPort = new RecordingPort();
        when(ann.getPort()).thenReturn(annsPort);
        befriendAnnAndBob();
        hideBob(true);

        WorldLoopExtension.runInPass(() -> friendships.entered(bob));
        WorldLoopExtension.runInPass(() -> friendships.leaving(bob));
        assertThat(annsPort.events()).isEmpty();

        WorldLoopExtension.runInPass(() -> friendships.hidingChanged(bob));
        hideBob(false);
        WorldLoopExtension.runInPass(() -> friendships.hidingChanged(bob));
        WorldLoopExtension.runInPass(() -> friendships.leaving(bob));

        final FriendPresenceChanged here = new FriendPresenceChanged(view(bob));
        final FriendPresenceChanged away =
                new FriendPresenceChanged(view(bob).toBuilder().online(false).build());
        assertThat(annsPort.events()).containsExactly(away, here, away);
    }
}
