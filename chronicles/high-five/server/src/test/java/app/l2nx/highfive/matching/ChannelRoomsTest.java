/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import static app.l2nx.highfive.matching.ChannelPlayers.membersOf;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.matching.view.ChannelRoomClosed;
import app.l2nx.highfive.matching.view.ChannelRoomMemberChanged;
import app.l2nx.highfive.matching.view.ChannelRoomMembersShown;
import app.l2nx.highfive.matching.view.ChannelRoomShown;
import app.l2nx.highfive.matching.view.ChannelRoomStanding;
import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import java.util.List;
import java.util.function.Predicate;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ChannelRoomsTest {
    private final ChannelPlayers players = new ChannelPlayers();
    private final Player alice = players.enter("Alice", 50);
    private final Player bob = players.enter("Bob", 50);
    private final Player carol = players.enter("Carol", 50);
    private final Player dave = players.enter("Dave", 50);
    private final Player erin = players.enter("Erin", 50);
    private final Player frank = players.enter("Frank", 50);
    private final Player grace = players.enter("Grace", 50);
    private final Party first = players.party(alice, bob);
    private final Party second = players.party(carol, dave);
    private final CommandChannel channel = players.channel(first, second);

    @AfterEach
    void close() {
        players.close();
    }

    private static void run(Runnable change) {
        WorldLoopExtension.runInPass(change);
    }

    @Test
    void open_shouldBringTheLeadersOfTheParties_andShowTheWindowToEachOfThem() {
        final ChannelRoom room = players.room(alice);

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
        assertThat(players.told(alice))
                .contains(MessageShown.of(MessageKey.THE_COMMAND_CHANNEL_MATCHING_ROOM_WAS_CREATED))
                .hasAtLeastOneElementOfType(ChannelRoomShown.class)
                .last(InstanceOfAssertFactories.type(MessageShown.class))
                .isEqualTo(MessageShown.builder(MessageKey.C1_ENTERED_THE_COMMAND_CHANNEL_MATCHING_ROOM)
                        .text("Carol")
                        .build());
        assertThat(players.told(carol))
                .last(InstanceOfAssertFactories.type(ChannelRoomMembersShown.class))
                .satisfies(window -> {
                    assertThat(window.viewer()).isEqualTo(ChannelRoomStanding.PARTY_LEADER);
                    assertThat(window.members())
                            .extracting(member -> member.player().name())
                            .containsExactly("Alice", "Carol");
                });
    }

    @Test
    void mayOpen_shouldBeForTheLeaderOfAChannelWithoutARoom() {
        final Predicate<Player> mayOpen = player -> WorldLoopExtension.callInPass(() -> players.rooms.mayOpen(player));

        assertThat(mayOpen).accepts(alice).rejects(bob, carol, erin);
        players.room(alice);
        assertThat(mayOpen).rejects(alice);
    }

    @Test
    void enter_shouldTakeWhoIsAlone_andWhoLeadsAPartyWithoutAChannel() {
        players.party(frank, grace);

        final ChannelRoom room = players.room(alice, erin, frank);

        assertThat(membersOf(room))
                .isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER, Erin GUEST, Frank GUEST_WITH_PARTY");
    }

    @Test
    void enter_shouldTellWhoeverDoesNotFit() {
        final Player young = players.enter("Young", 20);
        players.party(frank, grace);
        final Party third = players.party(players.enter("Heidi", 50), players.enter("Ivan", 50));
        final Party fourth = players.party(players.enter("Judy", 50), players.enter("Ken", 50));
        players.channel(third, fourth);
        final Player ofAnotherChannel = WorldLoopExtension.callInPass(fourth::getLeader);

        final ChannelRoom room = players.room(alice, young, grace, ofAnotherChannel);

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
        assertThat(List.of(young, grace, ofAnotherChannel))
                .allSatisfy(
                        player -> assertThat(players.told(player))
                                .contains(
                                        MessageShown.of(
                                                MessageKey
                                                        .YOU_CANNOT_ENTER_THE_COMMAND_CHANNEL_MATCHING_ROOM_BECAUSE_YOU_DO_NOT_MEET_THE_REQUIREMENTS)));
    }

    @Test
    void enter_shouldRefuse_whenTheRoomIsFullOrGone() {
        final ChannelRoom room = players.room(alice);
        run(() -> {
            players.rooms.change(
                    room, ChannelPlayers.SETTINGS.toBuilder().maxMembers(2).build());
            players.rooms.enter(erin, room);
            players.rooms.enter(frank, null);
        });

        assertThat(membersOf(room)).doesNotContain("Erin");
        assertThat(players.told(frank))
                .containsExactly(MessageShown.of(MessageKey.THIS_COMMAND_CHANNEL_MATCHING_ROOM_IS_ALREADY_CANCELLED));
    }

    /** The window of a leader of a party has no other way back. */
    @Test
    void enter_shouldShowTheWindowAgain_toAMember() {
        final ChannelRoom room = players.room(alice);
        final int before = players.told(carol).size();

        run(() -> players.rooms.enter(carol, room));

        assertThat(players.told(carol)).hasSize(before + 2);
        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
    }

    @Test
    void guest_shouldBecomeALeaderOfTheChannel_whenItsPartyComesIn() {
        final Party third = players.party(frank, grace);
        final ChannelRoom room = players.room(alice, frank);

        run(() -> channel.addParty(third));

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER, Frank PARTY_LEADER");
        assertThat(players.told(alice))
                .last(InstanceOfAssertFactories.type(ChannelRoomMemberChanged.class))
                .satisfies(changed -> {
                    assertThat(changed.change()).isEqualTo(Change.CHANGED);
                    assertThat(changed.member().standing()).isEqualTo(ChannelRoomStanding.PARTY_LEADER);
                });
    }

    @Test
    void guest_shouldLeave_whenItJoinsAParty_andLeadOne_whenItInvites() {
        final ChannelRoom room = players.room(alice, erin, frank);
        final Party ofGrace = players.party(grace, players.enter("Heidi", 50));

        run(() -> ChannelPlayers.join(erin, ofGrace));
        players.party(frank, players.enter("Ivan", 50));

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER, Frank GUEST_WITH_PARTY");
        assertThat(players.told(erin))
                .contains(
                        ChannelRoomClosed.INSTANCE,
                        MessageShown.of(MessageKey.YOU_EXITED_FROM_THE_COMMAND_CHANNEL_MATCHING_ROOM));
    }

    @Test
    void guest_shouldBeAlone_whenItsPartyDisperses() {
        final Party third = players.party(frank, grace);
        final ChannelRoom room = players.room(alice, frank);

        run(third::disbandParty);

        assertThat(membersOf(room)).endsWith("Frank GUEST");
    }

    @Test
    void party_shouldTakeItsLeaderOut_whenItLeavesTheChannel() {
        final Party third = players.party(frank, grace);
        run(() -> channel.addParty(third));
        final ChannelRoom room = players.room(alice);

        run(() -> channel.removeParty(third));

        // Its party is in no channel now, so its leader is one of those the room is for.
        assertThat(membersOf(room)).endsWith("Frank GUEST_WITH_PARTY");
    }

    @Test
    void leadership_shouldPassWithThatOfTheParty() {
        final ChannelRoom room = players.room(alice);

        run(() -> first.setLeader(bob));

        assertThat(membersOf(room)).isEqualTo("Carol PARTY_LEADER, Bob CHANNEL_LEADER");
        assertThat(WorldLoopExtension.callInPass(() -> players.rooms.ledBy(bob)))
                .isSameAs(room);
    }

    @Test
    void room_shouldCloseWithItsChannel_andLeaveTheRoomsOfThePartiesAlone() {
        final ChannelRoom room = players.room(alice, erin);
        final RoomSettings ofParty = RoomSettings.builder()
                .title("Healer")
                .minLevel(40)
                .maxLevel(60)
                .maxMembers(9)
                .build();
        run(() -> players.partyRooms.open(carol, ofParty));
        final MatchingRoom roomOfParty = WorldLoopExtension.callInPass(() -> players.partyRooms.ownedBy(carol));

        run(() -> channel.removeParty(second));

        assertThat(WorldLoopExtension.callInPass(() -> players.rooms.find(room.id())))
                .isNull();
        assertThat(players.told(erin))
                .endsWith(
                        ChannelRoomClosed.INSTANCE,
                        MessageShown.of(MessageKey.THE_COMMAND_CHANNEL_MATCHING_ROOM_WAS_CANCELLED));
        assertThat(WorldLoopExtension.callInPass(() -> players.partyRooms.ownedBy(carol)))
                .isSameAs(roomOfParty);
        assertThat(players.told(carol)).doesNotContain(RoomClosed.INSTANCE);
    }

    @Test
    void leaving_shouldTakeThePlayerOut_andTheNextLeaderComesIn() {
        final Player heidi = players.enter("Heidi", 50);
        run(() -> ChannelPlayers.join(heidi, first));
        final ChannelRoom room = players.room(alice, erin);

        run(() -> {
            players.rooms.leaving(erin);
            players.rooms.leaving(alice);
            first.removePartyMember(alice, PartyMessageType.DISCONNECTED);
        });

        assertThat(membersOf(room)).isEqualTo("Carol PARTY_LEADER, Bob CHANNEL_LEADER");
    }

    @Test
    void guest_shouldLeave_whenItHandsItsPartyOver() {
        final Party third = players.party(frank, grace);
        final ChannelRoom room = players.room(alice, frank);

        run(() -> third.setLeader(grace));

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
    }

    @Test
    void room_shouldClose_whenThePartyOfTheChannelLeaderLeaves() {
        final Party third = players.party(frank, grace);
        run(() -> channel.addParty(third));
        final ChannelRoom room = players.room(alice, erin);

        run(() -> channel.removeParty(first));

        assertThat(players.told(erin)).contains(ChannelRoomClosed.INSTANCE);
        assertThat(WorldLoopExtension.callInPass(() -> players.rooms.find(room.id())))
                .isNull();
    }

    /** Otherwise nobody could change the room or dissolve it. */
    @Test
    void nextLeaderOfTheChannel_shouldComeIn_evenWhenTheRoomIsFull() {
        final ChannelRoom room = players.room(alice, erin, frank);
        run(() -> players.rooms.change(
                room, ChannelPlayers.SETTINGS.toBuilder().maxMembers(2).build()));

        run(() -> first.setLeader(bob));

        assertThat(membersOf(room)).isEqualTo("Carol PARTY_LEADER, Erin GUEST, Frank GUEST, Bob CHANNEL_LEADER");
    }

    @Test
    void leaderOfAParty_shouldComeIn_whenThereIsPlaceAgain() {
        final ChannelRoom room = fullRoomWithoutFrank();
        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");

        run(() -> players.rooms.change(room, ChannelPlayers.SETTINGS));

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER, Frank PARTY_LEADER");
    }

    @Test
    void room_shouldCloseWithItsChannel_alsoWhenNoLeaderOfItIsInside() {
        final ChannelRoom room = fullRoomWithoutFrank();
        run(() -> channel.removeParty(second));
        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol GUEST_WITH_PARTY");

        run(() -> {
            players.rooms.leaving(alice);
            first.removePartyMember(alice, PartyMessageType.DISCONNECTED);
        });

        assertThat(WorldLoopExtension.callInPass(() -> players.rooms.find(room.id())))
                .isNull();
        assertThat(players.told(carol)).contains(ChannelRoomClosed.INSTANCE);
    }

    @Test
    void leaderOfAParty_shouldComeIn_whenAnotherLeaderLeavesTheGame() {
        final ChannelRoom room = fullRoomWithoutFrank();

        run(() -> {
            players.rooms.leaving(carol);
            second.removePartyMember(carol, PartyMessageType.DISCONNECTED);
        });

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Frank PARTY_LEADER");
    }

    private ChannelRoom fullRoomWithoutFrank() {
        final ChannelRoom room = players.room(alice);
        final Party third = players.party(frank, grace);
        run(() -> {
            players.rooms.change(
                    room, ChannelPlayers.SETTINGS.toBuilder().maxMembers(2).build());
            channel.addParty(third);
        });
        return room;
    }

    @Test
    void guest_shouldLeave_whenItGoesOfflineWithAStoreOpen() {
        final ChannelRoom room = players.room(alice, erin);

        run(() -> players.rooms.on(new OfflineTradeStarted(erin)));

        assertThat(membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
    }
}
