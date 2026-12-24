/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.ChannelPlayers;
import app.l2nx.highfive.matching.ChannelRoom;
import app.l2nx.highfive.matching.RoomSearch;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.view.ChannelLeadersListed;
import app.l2nx.highfive.matching.view.ChannelRoomClosed;
import app.l2nx.highfive.matching.view.ChannelRoomsListed;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.assertj.core.api.InstanceOfAssertFactories;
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
class ChannelRoomHandlersTest {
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

    private void run(Runnable handler) {
        WorldLoopExtension.runInPass(handler);
    }

    private String state(ChannelRoom room) {
        return WorldLoopExtension.callInPass(
                () -> (players.rooms.find(room.id()) == null) + " " + room.settings() + " " + room.members());
    }

    static Stream<Named<BiConsumer<ChannelRoomHandlersTest, Player>>> commandsOfTheLeader() {
        return Stream.of(
                Named.of("change", ChannelRoomHandlersTest::change),
                Named.of("oust", (it, player) -> it.oust(player, it.erin)),
                Named.of(
                        "dismiss",
                        (it, player) -> new DismissChannelRoomHandler(it.players.rooms)
                                .handle(player, DismissChannelRoom.INSTANCE)));
    }

    private void change(Player player) {
        new ChangeChannelRoomHandler(players.rooms)
                .handle(
                        player,
                        new ChangeChannelRoom(
                                1,
                                ChannelPlayers.SETTINGS.toBuilder()
                                        .title("Valakas")
                                        .build()));
    }

    private void oust(Player player, Player member) {
        new OustFromChannelRoomHandler(players.rooms).handle(player, new OustFromChannelRoom(member.getObjectId()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commandsOfTheLeader")
    void handle_shouldChangeTheRoom_onlyForTheLeaderOfTheChannel(BiConsumer<ChannelRoomHandlersTest, Player> command) {
        final ChannelRoom room = players.room(alice, erin, frank);
        final String before = state(room);

        for (Player other : List.of(carol, frank, grace)) {
            run(() -> command.accept(this, other));
        }
        assertThat(state(room)).as("by the others").isEqualTo(before);

        run(() -> command.accept(this, alice));
        assertThat(state(room)).as("by the leader").isNotEqualTo(before);
    }

    @Test
    void ousted_shouldBeOnlyAGuest() {
        final ChannelRoom room = players.room(alice, erin);

        run(() -> oust(alice, carol));
        run(() -> oust(alice, alice));
        run(() -> oust(alice, erin));

        assertThat(ChannelPlayers.membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
        assertThat(players.told(erin))
                .endsWith(
                        ChannelRoomClosed.INSTANCE,
                        MessageShown.of(MessageKey.YOU_WERE_EXPELLED_FROM_THE_COMMAND_CHANNEL_MATCHING_ROOM));
    }

    @Test
    void leave_shouldBeForAGuest_aLeaderOfAPartyOnlyClosesTheWindow() {
        final ChannelRoom room = players.room(alice, erin);
        final LeaveChannelRoomHandler handler = new LeaveChannelRoomHandler(players.rooms);

        for (Player player : List.of(alice, carol, erin, frank)) {
            run(() -> handler.handle(player, LeaveChannelRoom.INSTANCE));
        }

        assertThat(ChannelPlayers.membersOf(room)).isEqualTo("Alice CHANNEL_LEADER, Carol PARTY_LEADER");
    }

    /** The client of High Five has one button for both kinds of rooms. */
    @Test
    void openPartyRoom_shouldOpenTheRoomOfTheChannelFirst_thenOneOfTheParty() {
        final OpenPartyRoomHandler handler = new OpenPartyRoomHandler(players.partyRooms, players.rooms);
        final OpenPartyRoom command = new OpenPartyRoom(
                ChannelPlayers.SETTINGS.toBuilder().maxMembers(12).build());

        run(() -> handler.handle(alice, command));
        final ChannelRoom room = WorldLoopExtension.callInPass(() -> players.rooms.ledBy(alice));
        assertThat(WorldLoopExtension.callInPass(room::settings)).isEqualTo(ChannelPlayers.SETTINGS);
        assertThat(WorldLoopExtension.callInPass(() -> players.partyRooms.roomOf(alice)))
                .isNull();

        run(() -> handler.handle(alice, command));
        assertThat(WorldLoopExtension.callInPass(() -> players.partyRooms.ownedBy(alice)))
                .isNotNull();
    }

    @Test
    void open_shouldChangeNothing_forWhoLeadsNoChannel_orWithLevelsNobodyHas() {
        final OpenChannelRoomHandler handler = new OpenChannelRoomHandler(players.rooms);
        final RoomSettings impossible =
                ChannelPlayers.SETTINGS.toBuilder().minLevel(61).maxLevel(60).build();

        run(() -> handler.handle(carol, new OpenChannelRoom(ChannelPlayers.SETTINGS)));
        run(() -> handler.handle(alice, new OpenChannelRoom(impossible)));

        assertThat(WorldLoopExtension.callInPass(() -> players.rooms.find(1))).isNull();
    }

    @Test
    void lists_shouldShowTheRooms_andTheLeadersOfTheChannel() {
        players.room(alice, erin);

        run(() -> new ListChannelRoomsHandler(players.rooms).handle(frank, new ListChannelRooms(0, RoomSearch.ALL)));
        run(() -> new ListChannelLeadersHandler(players.rooms).handle(erin, ListChannelLeaders.INSTANCE));

        assertThat(players.told(frank))
                .singleElement(InstanceOfAssertFactories.type(ChannelRoomsListed.class))
                .satisfies(list -> {
                    assertThat(list.page()).isEqualTo(1);
                    assertThat(list.rooms()).singleElement().satisfies(row -> {
                        assertThat(row.leaderName()).isEqualTo("Alice");
                        assertThat(row.memberCount()).isEqualTo(3);
                    });
                });
        assertThat(players.told(erin)).last().isEqualTo(new ChannelLeadersListed(List.of("Alice", "Carol")));
    }

    @Test
    void enter_shouldWait_whenAPlayerChangesRoomsTooFast() {
        final ChannelRoom room = players.room(alice);
        RequestingPlayers.isOverTheLimit(erin, PacketLimit.GROUP_CHANGE);

        run(() -> new EnterChannelRoomHandler(players.rooms).handle(erin, new EnterChannelRoom(1)));

        assertThat(ChannelPlayers.membersOf(room)).doesNotContain("Erin");
    }
}
