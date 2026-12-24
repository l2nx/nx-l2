/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.matching.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.ChannelRooms;
import app.l2nx.highfive.matching.MatchingRoom;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.PartySeekers;
import app.l2nx.highfive.matching.RoomInvitation;
import app.l2nx.highfive.matching.RoomPlayers;
import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.RoomsListed;
import app.l2nx.highfive.matching.view.SeekersListed;
import app.l2nx.highfive.matching.view.SeekingPlayer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PartyRoomHandlersTest {
    private static final RoomSettings SETTINGS = RoomSettings.builder()
            .title("Hunters")
            .minLevel(1)
            .maxLevel(85)
            .maxMembers(9)
            .build();

    private final RoomPlayers players = new RoomPlayers();
    private final PartySeekers seekers = new PartySeekers();
    private final MatchingRooms rooms = new MatchingRooms(seekers);
    private final Player owner = players.enter("Alice", 50);
    private final Player member = players.enter("Bob", 50);
    private final Player third = players.enter("Carol", 50);
    private final Player outsider = players.enter("Dave", 40);
    private final MatchingRoom room = WorldLoopExtension.callInPass(() -> {
        rooms.open(owner, SETTINGS);
        rooms.enter(member, rooms.ownedBy(owner));
        rooms.enter(third, rooms.ownedBy(owner));
        return rooms.ownedBy(owner);
    });
    private final int id = WorldLoopExtension.callInPass(room::id);

    @AfterEach
    void close() {
        players.close();
    }

    private static void run(Runnable handler) {
        WorldLoopExtension.runInPass(handler);
    }

    private List<Player> members() {
        return WorldLoopExtension.callInPass(room::members);
    }

    private String state() {
        return WorldLoopExtension.callInPass(() -> rooms.find(id) == null
                ? "gone"
                : room.settings() + " " + room.members().size() + " "
                        + players.told(outsider).size());
    }

    static Stream<Named<BiConsumer<PartyRoomHandlersTest, Player>>> commandsOfTheOwner() {
        return Stream.of(
                Named.of(
                        "ChangePartyRoom",
                        (it, player) -> new ChangePartyRoomHandler(it.rooms)
                                .handle(
                                        player,
                                        new ChangePartyRoom(
                                                it.id,
                                                SETTINGS.toBuilder()
                                                        .title("Newcomers")
                                                        .build()))),
                Named.of(
                        "DismissPartyRoom",
                        (it, player) ->
                                new DismissPartyRoomHandler(it.rooms).handle(player, new DismissPartyRoom(it.id))),
                Named.of(
                        "OustFromPartyRoom",
                        (it, player) -> new OustFromPartyRoomHandler(it.rooms, it.seekers)
                                .handle(player, new OustFromPartyRoom(it.third.getObjectId()))),
                Named.of(
                        "InviteToPartyRoom",
                        (it, player) ->
                                new InviteToPartyRoomHandler(it.rooms).handle(player, new InviteToPartyRoom("Dave"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commandsOfTheOwner")
    void handle_shouldChangeTheRoom_onlyForItsOwner(BiConsumer<PartyRoomHandlersTest, Player> command) {
        final String before = state();

        run(() -> command.accept(this, member));
        assertThat(state()).as("by a member").isEqualTo(before);

        run(() -> command.accept(this, owner));
        assertThat(state()).as("by the owner").isNotEqualTo(before);
    }

    @Test
    void handle_shouldTellAndChangeNothing_whenAPlayerChangesRoomsTooFast_butLetEverybodyLeave() {
        List.of(owner, member, outsider)
                .forEach(player -> RequestingPlayers.isOverTheLimit(player, PacketLimit.GROUP_CHANGE));
        final String before = state();

        run(() -> new ChangePartyRoomHandler(rooms)
                .handle(
                        owner,
                        new ChangePartyRoom(
                                id, SETTINGS.toBuilder().title("Newcomers").build())));
        run(() ->
                new OustFromPartyRoomHandler(rooms, seekers).handle(owner, new OustFromPartyRoom(third.getObjectId())));
        run(() -> new EnterPartyRoomHandler(rooms).handle(outsider, new EnterPartyRoom(id)));
        run(() -> new OpenPartyRoomHandler(rooms, new ChannelRooms()).handle(outsider, new OpenPartyRoom(SETTINGS)));

        assertThat(members()).containsExactly(owner, member, third);
        assertThat(WorldLoopExtension.callInPass(() -> rooms.ownedBy(outsider))).isNull();
        assertThat(state()).startsWith(before.substring(0, before.lastIndexOf(' ')));
        verify(owner, times(2)).tell(ServerText.DOING_THAT_TOO_FAST);
        verify(outsider, times(2)).tell(ServerText.DOING_THAT_TOO_FAST);

        run(() -> new LeavePartyRoomHandler(rooms).handle(member, new LeavePartyRoom(id)));
        assertThat(members()).containsExactly(owner, third);
    }

    @Test
    void open_shouldRefuse_whatNobodyCouldEnter_aSecondRoom_andAMemberOfAParty() {
        final OpenPartyRoomHandler handler = new OpenPartyRoomHandler(rooms, new ChannelRooms());
        run(() -> handler.handle(owner, new OpenPartyRoom(SETTINGS)));
        run(() -> handler.handle(
                outsider,
                new OpenPartyRoom(SETTINGS.toBuilder().minLevel(60).maxLevel(40).build())));
        final Player leader = players.enter("Erin", 50);
        RoomPlayers.party(leader, outsider);
        run(() -> handler.handle(outsider, new OpenPartyRoom(SETTINGS)));

        assertThat(players.told(owner)).endsWith(ActionCancelled.INSTANCE);
        assertThat(players.told(outsider)).containsExactly(ActionCancelled.INSTANCE, ActionCancelled.INSTANCE);

        run(() -> handler.handle(leader, new OpenPartyRoom(SETTINGS)));
        assertThat(WorldLoopExtension.callInPass(() -> rooms.ownedBy(leader).members()))
                .containsExactly(leader, outsider);
    }

    @Test
    void enter_shouldTakeThePlayerInOnce() {
        final EnterPartyRoomHandler handler = new EnterPartyRoomHandler(rooms);
        run(() -> handler.handle(outsider, new EnterPartyRoom(id)));
        run(() -> handler.handle(outsider, new EnterPartyRoom(id)));

        assertThat(members()).containsExactly(owner, member, third, outsider);
        assertThat(players.told(outsider))
                .endsWith(MessageShown.of(MessageKey.YOU_ARE_NOT_ALLOWED_TO_ENTER_THE_PARTY_ROOM));
    }

    @Test
    void enterAny_shouldFindARoom_orSayThatThereIsNone() {
        final EnterAnyPartyRoomHandler handler = new EnterAnyPartyRoomHandler(rooms);
        run(() -> handler.handle(outsider, new EnterAnyPartyRoom(new RoomSearch(RoomPlayers.REGION + 1, true))));
        assertThat(players.told(outsider))
                .containsExactly(MessageShown.of(MessageKey.YOU_ARE_NOT_ALLOWED_TO_ENTER_THE_PARTY_ROOM));

        run(() -> handler.handle(outsider, new EnterAnyPartyRoom(new RoomSearch(RoomSearch.HERE, false))));
        assertThat(members()).contains(outsider);
    }

    @Test
    void leave_shouldOnlyCloseTheWindow_forThePartyOfTheOwner() {
        RoomPlayers.party(owner, member);
        final LeavePartyRoomHandler handler = new LeavePartyRoomHandler(rooms);

        run(() -> List.of(member, third, outsider).forEach(player -> handler.handle(player, new LeavePartyRoom(id))));

        assertThat(members()).containsExactly(owner, member);
        assertThat(players.told(third)).endsWith(MessageShown.of(MessageKey.YOU_HAVE_EXITED_THE_PARTY_ROOM));
        assertThat(players.told(outsider)).isEmpty();
    }

    @Test
    void oust_shouldShowTheListToWhoGoes_andKeepThePartyOfTheOwner() {
        RoomPlayers.party(owner, member);
        final OustFromPartyRoomHandler handler = new OustFromPartyRoomHandler(rooms, seekers);

        run(() -> List.of(owner, member, third)
                .forEach(player -> handler.handle(owner, new OustFromPartyRoom(player.getObjectId()))));

        assertThat(members()).containsExactly(owner, member);
        assertThat(players.told(owner))
                .contains(MessageShown.of(MessageKey.YOU_CANNOT_DISMISS_A_PARTY_MEMBER_BY_FORCE));
        final List<ViewEvent> told = players.told(third);
        assertThat(told.get(told.size() - 2)).isInstanceOf(RoomsListed.class);
        assertThat(seekersFor(owner)).extracting(SeekingPlayer::name).containsExactly("Carol");
    }

    @Test
    void list_shouldNameThePageThatWasAsked_sinceTheClientCountsOnFromIt() {
        final ListPartyRoomsHandler handler = new ListPartyRoomsHandler(rooms, seekers);

        run(() -> handler.handle(outsider, new ListPartyRooms(2, RoomSearch.ALL)));

        assertThat(players.told(outsider)).containsExactly(new RoomsListed(2, List.of()));
    }

    @Test
    void list_shouldShowTheOwnRoom_orThePage_andAddOnlyWhoHasNoParty() {
        final ListPartyRoomsHandler handler = new ListPartyRoomsHandler(rooms, seekers);
        final Player leader = players.enter("Erin", 50);
        final Player follower = players.enter("Frank", 50);
        RoomPlayers.party(leader, follower);
        final ListPartyRooms command = new ListPartyRooms(1, RoomSearch.ALL);

        run(() -> List.of(member, outsider, leader, follower).forEach(player -> handler.handle(player, command)));

        assertThat(players.told(member)).last().isInstanceOf(RoomMembersShown.class);
        assertThat(players.told(outsider)).singleElement().isInstanceOfSatisfying(RoomsListed.class, listed -> {
            assertThat(listed.page()).isOne();
            assertThat(listed.rooms().getFirst().members()).hasSize(3);
        });
        assertThat(players.told(leader)).singleElement().isInstanceOf(RoomsListed.class);
        assertThat(players.told(follower)).endsWith(ActionCancelled.INSTANCE);
        assertThat(seekersFor(owner)).extracting(SeekingPlayer::name).containsExactly("Dave");
    }

    private List<SeekingPlayer> seekersFor(Player viewer) {
        return seekersFor(viewer, ListPartySeekers.builder().classIds(Set.of()).build());
    }

    private List<SeekingPlayer> seekersFor(Player viewer, ListPartySeekers command) {
        run(() -> new ListPartySeekersHandler(seekers)
                .handle(
                        viewer,
                        command.toBuilder().page(1).minLevel(1).maxLevel(85).build()));
        return ((SeekersListed) players.told(viewer).getLast()).players();
    }

    @Test
    void listSeekers_shouldLeaveOutTheViewer_andWhoDoesNotFit() {
        run(() -> {
            seekers.add(outsider);
            seekers.add(owner);
            PlayerClasses.setActive(outsider, 88);
        });

        assertThat(seekersFor(owner)).extracting(SeekingPlayer::name).containsExactly("Dave");
        final ListPartySeekers wanted =
                ListPartySeekers.builder().classIds(Set.of(88)).name("dAV").build();
        assertThat(seekersFor(owner, wanted)).hasSize(1);
        assertThat(seekersFor(owner, wanted.toBuilder().classIds(Set.of(89)).build()))
                .isEmpty();
        assertThat(seekersFor(owner, wanted.toBuilder().name("Eve").build())).isEmpty();

        run(() -> new StopSeekingPartyHandler(seekers).handle(outsider, StopSeekingParty.INSTANCE));
        assertThat(seekersFor(owner)).isEmpty();
    }

    @Test
    void listSeekers_shouldLeaveOutAHiddenGameMaster() {
        run(() -> {
            seekers.add(outsider);
            when(outsider.isGM()).thenReturn(true);
            when(outsider.isInvisible()).thenReturn(true);
            HiddenGameMasters.refresh(outsider);
        });

        assertThat(seekersFor(owner)).isEmpty();
    }

    @Test
    void answer_shouldLeadIntoTheRoom_onlyWhileItsOwnerIsTheOneWhoAsked() {
        final AnswerPartyRoomInvitationHandler handler = new AnswerPartyRoomInvitationHandler(rooms);
        run(() -> new InviteToPartyRoomHandler(rooms).handle(owner, new InviteToPartyRoom("Dave")));
        assertThat(players.told(outsider)).containsExactly(new RoomInvited("Alice", "Hunters"));

        run(() -> handler.handle(outsider, new AnswerPartyRoomInvitation(true)));
        assertThat(members()).contains(outsider);

        final Player erin = players.enter("Erin", 50);
        run(() -> PlayerRequests.ask(owner, erin, new RoomInvitation(id)));
        run(() -> rooms.leave(owner));
        run(() -> handler.handle(erin, new AnswerPartyRoomInvitation(true)));
        assertThat(members()).doesNotContain(erin);
        assertThat(players.told(erin)).endsWith(ServerTextShown.of(ServerText.INVITATION_NO_LONGER_VALID));
    }

    @Test
    void answer_shouldTellTheOwner_whenItIsNo() {
        run(() -> PlayerRequests.ask(owner, outsider, new RoomInvitation(id)));

        run(() -> new AnswerPartyRoomInvitationHandler(rooms).handle(outsider, new AnswerPartyRoomInvitation(false)));

        assertThat(members()).doesNotContain(outsider);
        assertThat(players.told(owner))
                .endsWith(MessageShown.of(
                        MessageKey.THE_RECIPIENT_OF_YOUR_INVITATION_DID_NOT_ACCEPT_THE_PARTY_MATCHING_INVITATION));
        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.ask(owner, outsider, new RoomInvitation(id))))
                .isFalse();
    }
}
