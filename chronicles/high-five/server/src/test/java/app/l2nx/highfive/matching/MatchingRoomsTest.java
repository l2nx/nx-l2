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
package app.l2nx.highfive.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomMemberChanged;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.matching.view.RoomStanding;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyJoined;
import app.l2nx.highfive.party.PartyLeaderChanged;
import app.l2nx.highfive.party.PartyLeft;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MatchingRoomsTest {
    private static final RoomSettings SETTINGS = RoomSettings.builder()
            .title("Hunters")
            .minLevel(40)
            .maxLevel(60)
            .maxMembers(3)
            .build();

    private final RoomPlayers players = new RoomPlayers();
    private final PartySeekers seekers = new PartySeekers();
    private final MatchingRooms rooms = new MatchingRooms(seekers);
    private final Player alice = players.enter("Alice", 50);
    private final Player bob = players.enter("Bob", 50);
    private final Player carol = players.enter("Carol", 50);
    private final Player dave = players.enter("Dave", 50);

    @AfterEach
    void close() {
        players.close();
    }

    private MatchingRoom room(Player owner, Player... others) {
        return WorldLoopExtension.callInPass(() -> {
            rooms.open(owner, SETTINGS);
            final MatchingRoom room = rooms.ownedBy(owner);
            for (Player other : others) {
                rooms.enter(other, room);
            }
            return room;
        });
    }

    private List<Player> membersOf(MatchingRoom room) {
        return WorldLoopExtension.callInPass(room::members);
    }

    private static MessageShown message(MessageKey key, Player about) {
        return MessageShown.builder(key).text(about.getName()).build();
    }

    @Nested
    class Open {
        @Test
        void open_shouldShowTheRoomToItsOwner() {
            final MatchingRoom room = room(alice);

            assertThat(players.told(alice))
                    .first()
                    .isEqualTo(RoomShown.builder()
                            .id(WorldLoopExtension.callInPass(room::id))
                            .title("Hunters")
                            .minLevel(40)
                            .maxLevel(60)
                            .maxMembers(3)
                            .region(RoomPlayers.REGION)
                            .build());
            assertThat(players.told(alice).get(1)).isInstanceOfSatisfying(RoomMembersShown.class, shown -> {
                assertThat(shown.viewer()).isEqualTo(RoomStanding.OWNER);
                assertThat(shown.members())
                        .extracting(member -> member.player().name())
                        .containsExactly("Alice");
            });
        }

        @Test
        void open_shouldTakeThePartyAlong_asFarAsThereIsPlace() {
            RoomPlayers.party(alice, bob, carol, dave);

            final MatchingRoom room = room(alice);

            assertThat(membersOf(room)).containsExactly(alice, bob, carol);
            assertThat(WorldLoopExtension.callInPass(() -> rooms.roomOf(dave))).isNull();
        }
    }

    @Nested
    class Enter {
        @Test
        void enter_shouldTellTheOthers_andShowTheWholeRoomToWhoCame() {
            room(alice, bob);

            assertThat(players.told(alice))
                    .endsWith(message(MessageKey.C1_HAS_ENTERED_THE_PARTY_ROOM, bob))
                    .filteredOn(RoomMemberChanged.class::isInstance)
                    .singleElement()
                    .extracting(event -> ((RoomMemberChanged) event).change())
                    .isEqualTo(Change.JOINED);
            assertThat(players.told(bob).get(1)).isInstanceOfSatisfying(RoomMembersShown.class, shown -> {
                assertThat(shown.viewer()).isEqualTo(RoomStanding.GUEST);
                assertThat(shown.members())
                        .extracting(member -> member.player().name())
                        .containsExactly("Alice", "Bob");
            });
        }

        @ParameterizedTest(name = "level {0}, {1} in the room, in another: {2}")
        @CsvSource(
                nullValues = "none",
                value = {
                    "40, 1, false, none",
                    "60, 2, false, none",
                    "39, 1, false, LEVEL",
                    "61, 1, false, LEVEL",
                    "50, 3, false, FULL",
                    "50, 1, true, IN_A_ROOM"
                })
        void refusal_shouldNameTheReason(int level, int members, boolean inAnother, RoomRefusal expected) {
            final Player erin = players.enter("Erin", level);
            final MatchingRoom room =
                    room(alice, List.of(bob, carol).subList(0, members - 1).toArray(Player[]::new));
            if (inAnother) {
                room(erin);
            }

            assertThat(WorldLoopExtension.callInPass(() -> rooms.refusal(erin, room)))
                    .isEqualTo(expected);
        }

        @Test
        void firstFor_shouldPassOverRoomsThePlayerMayNotEnter() {
            room(alice, bob, carol);
            final MatchingRoom free = room(dave);
            final Player erin = players.enter("Erin", 50);
            final Player child = players.enter("Frank", 10);

            assertThat(WorldLoopExtension.callInPass(() -> rooms.firstFor(erin, RoomSearch.ALL.by(erin))))
                    .isSameAs(free);
            assertThat(WorldLoopExtension.callInPass(() -> rooms.firstFor(child, RoomSearch.ALL.by(child))))
                    .isNull();
        }
    }

    @Nested
    class Leave {
        @Test
        void leave_shouldHandTheRoomToTheNextMember_whenTheOwnerGoes() {
            final MatchingRoom room = room(alice, bob, carol);

            WorldLoopExtension.runInPass(() -> rooms.leave(alice));

            assertThat(membersOf(room)).containsExactly(bob, carol);
            assertThat(players.told(alice)).endsWith(RoomClosed.INSTANCE);
            assertThat(players.told(carol))
                    .contains(MessageShown.of(MessageKey.THE_LEADER_OF_THE_PARTY_ROOM_HAS_CHANGED))
                    .endsWith(message(MessageKey.C1_HAS_LEFT_THE_PARTY_ROOM, alice));
        }

        @Test
        void leave_shouldEndTheRoom_whenTheLastMemberGoes() {
            final MatchingRoom room = room(alice);

            WorldLoopExtension.runInPass(() -> rooms.leave(alice));

            assertThat(WorldLoopExtension.callInPass(() -> rooms.find(room.id())))
                    .isNull();
            assertThat(WorldLoopExtension.callInPass(() -> MatchingRooms.isInRoom(alice)))
                    .isFalse();
        }

        @Test
        void dissolve_shouldLetEverybodyGo() {
            final MatchingRoom room = room(alice, bob);

            WorldLoopExtension.runInPass(() -> rooms.dissolve(room));

            for (Player member : List.of(alice, bob)) {
                assertThat(players.told(member))
                        .endsWith(RoomClosed.INSTANCE, MessageShown.of(MessageKey.THE_PARTY_ROOM_HAS_BEEN_DISBANDED));
                assertThat(WorldLoopExtension.callInPass(() -> rooms.roomOf(member)))
                        .isNull();
            }
        }

        @Test
        void leaving_shouldTakeThePlayerOffEveryList() {
            final MatchingRoom shared = room(alice, bob);
            room(carol);
            WorldLoopExtension.runInPass(() -> {
                seekers.add(dave);
                for (Player player : List.of(alice, carol, dave)) {
                    rooms.leaving(player);
                    seekers.leaving(player);
                }
            });

            assertThat(membersOf(shared)).containsExactly(bob);
            assertThat(WorldLoopExtension.callInPass(
                            () -> rooms.page(1, _ -> true).rows()))
                    .containsExactly(shared);
            assertThat(WorldLoopExtension.callInPass(
                            () -> seekers.page(1, _ -> true).rows()))
                    .isEmpty();
        }
    }

    @Nested
    class Pages {
        private static final int ROOMS = 40;

        private final List<Player> owners = new ArrayList<>();

        private List<MatchingRoom> page(int number) {
            return WorldLoopExtension.callInPass(
                    () -> rooms.page(number, _ -> true).rows());
        }

        private void open() {
            for (int i = 0; i < ROOMS; i++) {
                final Player owner = players.enter("Owner" + i, 50);
                owners.add(owner);
                room(owner);
            }
        }

        @Test
        void page_shouldShowEveryRoomOnce_andNothingBehindTheEnd() {
            open();

            assertThat(page(1)).hasSize(16).isEqualTo(page(0)).isEqualTo(page(-1));
            assertThat(page(3)).hasSize(8);
            assertThat(page(4)).isEmpty();
            assertThat(page(Integer.MAX_VALUE)).isEmpty();
            final List<MatchingRoom> all = new ArrayList<>(page(1));
            all.addAll(page(2));
            all.addAll(page(3));
            assertThat(all).doesNotHaveDuplicates().hasSize(ROOMS);
        }

        @Test
        void page_shouldShowNoRoomTwice_whenRoomsGoAndComeMeanwhile() {
            open();
            final List<MatchingRoom> seen = new ArrayList<>(page(1));

            WorldLoopExtension.runInPass(() -> owners.subList(0, 20).forEach(rooms::leave));
            room(alice);
            seen.addAll(page(2));

            assertThat(new HashSet<>(seen)).hasSameSizeAs(seen);
            assertThat(page(3)).isEmpty();
            assertThat(WorldLoopExtension.callInPass(
                            () -> rooms.page(3, _ -> true).total()))
                    .isEqualTo(21);
        }
    }

    @Nested
    class PartyOfAMember {
        @Test
        void on_shouldBringWhoJoinsThePartyIntoTheRoom() {
            final MatchingRoom room = room(alice);
            RoomPlayers.party(alice, bob);
            WorldLoopExtension.runInPass(() -> seekers.add(bob));

            WorldLoopExtension.runInPass(() -> {
                rooms.on(new PartyJoined(bob, alice));
                seekers.on(new PartyJoined(bob, alice));
            });

            assertThat(membersOf(room)).containsExactly(alice, bob);
            assertThat(WorldLoopExtension.callInPass(
                            () -> seekers.page(1, _ -> true).rows()))
                    .isEmpty();
            assertThat(players.told(alice)).last().isInstanceOfSatisfying(RoomMemberChanged.class, changed -> {
                assertThat(changed.change()).isEqualTo(Change.CHANGED);
                assertThat(changed.member().standing()).isEqualTo(RoomStanding.IN_PARTY_OF_OWNER);
            });
        }

        @Test
        void on_shouldTakeBothOffTheListOfSeekers() {
            WorldLoopExtension.runInPass(() -> {
                seekers.add(alice);
                seekers.add(bob);
                seekers.add(carol);
                seekers.on(new PartyJoined(bob, alice));
            });

            assertThat(WorldLoopExtension.callInPass(
                            () -> seekers.page(1, _ -> true).rows()))
                    .containsExactly(carol);
        }

        @Test
        void on_shouldLeaveWhoJoinsWhereItIs_whenTheRoomIsFullOrItHasAnother() {
            final MatchingRoom full = room(alice, bob, carol);
            final MatchingRoom other = room(dave);
            final Player erin = players.enter("Erin", 50);

            WorldLoopExtension.runInPass(() -> {
                rooms.on(new PartyJoined(erin, alice));
                rooms.on(new PartyJoined(dave, alice));
            });

            assertThat(membersOf(full)).containsExactly(alice, bob, carol);
            assertThat(membersOf(other)).containsExactly(dave);
        }

        @Test
        void on_shouldTakeWhoLeavesThePartyOutOfTheRoom() {
            final MatchingRoom room = room(alice, bob);

            WorldLoopExtension.runInPass(() -> rooms.on(new PartyLeft(bob)));

            assertThat(membersOf(room)).containsExactly(alice);
        }

        @ParameterizedTest(name = "the former leader owns the room: {0}")
        @ValueSource(booleans = {true, false})
        void on_shouldPassOnTheRoom_onlyOfTheFormerLeader(boolean owns) {
            final MatchingRoom room = owns ? room(alice, bob, carol) : room(carol, alice, bob);

            WorldLoopExtension.runInPass(() -> rooms.on(new PartyLeaderChanged(alice, bob)));

            assertThat(membersOf(room))
                    .containsExactly(owns ? new Player[] {bob, carol, alice} : new Player[] {carol, alice, bob});
        }

        @Test
        void on_shouldChangeNothing_whenTheNewLeaderIsNotInTheRoom() {
            final MatchingRoom room = room(alice, bob);
            final List<ViewEvent> before = players.told(alice);

            WorldLoopExtension.runInPass(() -> rooms.on(new PartyLeaderChanged(alice, carol)));

            assertThat(membersOf(room)).containsExactly(alice, bob);
            assertThat(players.told(alice)).isEqualTo(before);
        }
    }

    @Test
    void offlineTrade_shouldTakeThePlayerOutOfItsRoom_andOffTheListOfSeekers() {
        final MatchingRoom room = room(alice, bob);
        WorldLoopExtension.runInPass(() -> seekers.add(carol));
        clearInvocations(bob);

        WorldLoopExtension.runInPass(() -> {
            rooms.on(new OfflineTradeStarted(bob));
            seekers.on(new OfflineTradeStarted(carol));
        });

        assertThat(membersOf(room)).containsExactly(alice);
        // Those around it see that it looks for a party no more.
        verify(bob).broadcastUserInfo();
        assertThat(WorldLoopExtension.callInPass(
                        () -> seekers.page(1, _ -> true).rows()))
                .isEmpty();
    }
}
