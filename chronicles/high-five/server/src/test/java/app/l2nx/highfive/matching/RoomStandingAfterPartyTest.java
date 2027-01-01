/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.view.RoomMemberChanged;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.RoomStanding;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.party.PartyJoined;
import app.l2nx.highfive.party.PartyLeft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Who is in the party of the owner, as the windows of the room show it. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RoomStandingAfterPartyTest {
    private final RoomPlayers players = new RoomPlayers();
    private final MatchingRooms rooms = new MatchingRooms(new PartySeekers());
    private final Player alice = players.enter("Alice", 50);
    private final Player bob = players.enter("Bob", 50);
    private final Player carol = players.enter("Carol", 50);
    private final Player dave = players.enter("Dave", 50);
    private final Map<Player, Integer> toldBefore = new HashMap<>();

    @AfterEach
    void close() {
        players.close();
    }

    /** Of Alice; her party comes along. */
    private void roomWith(Player... guests) {
        final RoomSettings settings =
                RoomSettings.builder().minLevel(40).maxLevel(60).maxMembers(4).build();
        WorldLoopExtension.runInPass(() -> {
            rooms.open(alice, settings);
            for (Player guest : guests) {
                rooms.enter(guest, rooms.ownedBy(alice));
            }
        });
    }

    /** What the players were told before it does not count. */
    private void happens(Runnable event) {
        for (Player player : List.of(alice, bob, carol, dave)) {
            toldBefore.put(player, players.told(player).size());
        }
        WorldLoopExtension.runInPass(event);
    }

    private <T extends ViewEvent> Stream<T> toldTo(Player viewer, Class<T> kind) {
        return players.told(viewer).stream()
                .skip(toldBefore.get(viewer))
                .filter(kind::isInstance)
                .map(kind::cast);
    }

    private List<String> rowsToldTo(Player viewer) {
        return toldTo(viewer, RoomMemberChanged.class)
                .filter(row -> row.change() == Change.CHANGED)
                .map(RoomMemberChanged::member)
                .map(member -> member.player().name() + " " + member.standing())
                .toList();
    }

    /** The own standing in front of each list. */
    private List<RoomStanding> listsToldTo(Player viewer) {
        return toldTo(viewer, RoomMembersShown.class)
                .map(RoomMembersShown::viewer)
                .toList();
    }

    private List<Player> members() {
        return WorldLoopExtension.callInPass(() -> rooms.roomOf(alice).members());
    }

    @Nested
    class OutOfTheParty {
        @Test
        void on_shouldShowAGuest_whenAMemberIsExpelled() {
            final Party party = RoomPlayers.party(alice, bob);
            roomWith(carol);
            when(bob.getParty()).thenReturn(null);

            happens(() -> rooms.on(new PartyChanged(party, bob)));

            assertThat(members()).containsExactly(alice, bob, carol);
            assertThat(List.of(alice, bob, carol))
                    .allSatisfy(viewer -> assertThat(rowsToldTo(viewer)).containsExactly("Bob GUEST"));
            assertThat(listsToldTo(bob)).containsExactly(RoomStanding.GUEST);
            assertThat(listsToldTo(alice)).isEmpty();
            assertThat(listsToldTo(carol)).isEmpty();
        }

        @Test
        void on_shouldShowGuests_whenThePartyDisperses() {
            final Party party = RoomPlayers.party(alice, bob);
            roomWith();
            when(alice.getParty()).thenReturn(null);
            when(bob.getParty()).thenReturn(null);

            happens(() -> {
                rooms.on(new PartyChanged(party, alice));
                rooms.on(new PartyChanged(party, bob));
            });

            assertThat(members()).containsExactly(alice, bob);
            assertThat(rowsToldTo(alice)).containsExactly("Bob GUEST");
        }

        @Test
        void on_shouldShowTheOthersAsGuests_whenTheOwnerIsExpelled() {
            final Party party = RoomPlayers.party(bob, alice, dave);
            roomWith(carol);
            when(alice.getParty()).thenReturn(null);

            happens(() -> rooms.on(new PartyChanged(party, alice)));

            assertThat(rowsToldTo(carol)).containsExactlyInAnyOrder("Bob GUEST", "Dave GUEST");
            assertThat(listsToldTo(bob)).containsExactly(RoomStanding.GUEST);
        }

        @Test
        void on_shouldShowThePartyOfTheNextOwner_whenTheOwnerLeavesPartyAndRoom() {
            final Party party = RoomPlayers.party(alice, bob, carol);
            roomWith(dave);
            when(alice.getParty()).thenReturn(null);

            happens(() -> {
                rooms.on(new PartyChanged(party, alice));
                rooms.on(new PartyLeft(alice));
            });

            assertThat(rowsToldTo(dave))
                    .filteredOn(row -> row.startsWith("Bob"))
                    .last()
                    .isEqualTo("Bob OWNER");
            assertThat(rowsToldTo(dave))
                    .filteredOn(row -> row.startsWith("Carol"))
                    .last()
                    .isEqualTo("Carol IN_PARTY_OF_OWNER");
            assertThat(listsToldTo(bob)).last().isEqualTo(RoomStanding.OWNER);
        }
    }

    @Nested
    class IntoTheParty {
        @ParameterizedTest(name = "its leader is in the room: {0}")
        @ValueSource(booleans = {true, false})
        void on_shouldShowTheOthersOfTheParty_whenTheOwnerJoinsIt(boolean inTheRoom) {
            roomWith(bob, carol);
            final Player leader = inTheRoom ? bob : dave;
            RoomPlayers.party(leader, bob, alice);

            happens(() -> rooms.on(new PartyJoined(alice, leader)));

            assertThat(rowsToldTo(carol)).containsExactly("Bob IN_PARTY_OF_OWNER");
            assertThat(listsToldTo(bob)).containsExactly(RoomStanding.IN_PARTY_OF_OWNER);
        }

        @Test
        void on_shouldShowTheGuest_whenALeaderOutsideTheRoomInvitesIt() {
            roomWith(bob, carol);
            RoomPlayers.party(dave, alice, bob);

            happens(() -> rooms.on(new PartyJoined(bob, dave)));

            assertThat(rowsToldTo(carol)).containsExactly("Bob IN_PARTY_OF_OWNER");
            assertThat(listsToldTo(bob)).containsExactly(RoomStanding.IN_PARTY_OF_OWNER);
        }
    }

    /** One has joined, or another leads the party: both have events of their own. */
    @Test
    void on_shouldTellNothing_whileThePlayerIsInTheParty() {
        final Party party = RoomPlayers.party(alice, bob);
        roomWith();

        happens(() -> {
            rooms.on(new PartyChanged(party, alice));
            rooms.on(new PartyChanged(party, bob));
        });

        assertThat(toldTo(alice, ViewEvent.class)).isEmpty();
        assertThat(toldTo(bob, ViewEvent.class)).isEmpty();
    }
}
