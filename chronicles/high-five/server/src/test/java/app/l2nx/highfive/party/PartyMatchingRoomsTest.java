/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.entity.groups.matching.PartyMatchWaitingList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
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
class PartyMatchingRoomsTest {
    private final Player player = WorldTestObjects.player(1);

    @Nested
    class Leaving {
        @Test
        void leaving_shouldTakeThePlayerOffTheWaitingListAndOutOfTheRoom() {
            final PartyMatchWaitingList waiting = mock(PartyMatchWaitingList.class);
            final PartyMatchRoomList rooms = mock(PartyMatchRoomList.class);
            final PartyMatchRoom room = mock(PartyMatchRoom.class);
            when(rooms.getRoom(7)).thenReturn(room);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PartyMatchWaitingList> waitingLists = mockStatic(PartyMatchWaitingList.class);
                        MockedStatic<PartyMatchRoomList> roomLists = mockStatic(PartyMatchRoomList.class)) {
                    waitingLists.when(PartyMatchWaitingList::getInstance).thenReturn(waiting);
                    roomLists.when(PartyMatchRoomList::getInstance).thenReturn(rooms);
                    PartyMatchingRooms.enter(player, 7);

                    new PartyMatchingRooms().leaving(player);
                }
            });

            verify(waiting).removePlayer(player);
            verify(room).deleteMember(player);
        }
    }

    @Nested
    class Refusal {
        private static final int ROOM = 268_440;
        private static final int OTHER_ROOM = 268_441;

        private final Player owner = WorldTestObjects.player(2);
        private final Player otherOwner = WorldTestObjects.player(3);

        @AfterEach
        void closeTheRooms() {
            WorldLoopExtension.runInPass(() -> {
                PartyMatchRoomList.getInstance().deleteRoom(ROOM);
                PartyMatchRoomList.getInstance().deleteRoom(OTHER_ROOM);
            });
        }

        @ParameterizedTest(name = "level {0}, room for {1}, already in {2}: {3}")
        @CsvSource({
            "40, 2, 0, true",
            "39, 2, 0, false",
            "61, 2, 0, false",
            "40, 1, 0, false",
            "40, 9, " + OTHER_ROOM + ", false"
        })
        void refusal_shouldBeNone_onlyForAPlayerWhoFitsAndIsInNoRoom(int level, int limit, int in, boolean enters) {
            when(player.getLevel()).thenReturn(level);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final PartyMatchRoom room = new PartyMatchRoom(ROOM, "Hunters", 0, 40, 60, limit, owner);
                final PartyMatchRoom other = new PartyMatchRoom(OTHER_ROOM, "Traders", 0, 1, 85, 9, otherOwner);
                PartyMatchRoomList.getInstance().addPartyMatchRoom(ROOM, room);
                PartyMatchRoomList.getInstance().addPartyMatchRoom(OTHER_ROOM, other);
                if (in != 0) {
                    PartyMatchRoomList.getInstance().getRoom(in).addMember(player);
                    PartyMatchingRooms.enter(player, in);
                }

                return PartyMatchingRooms.refusal(player, room) == null;
            });

            assertThat(actual).isEqualTo(enters);
        }

        @Test
        void refusal_shouldBeNone_whenTheLastRoomOfThePlayerIsGone() {
            when(player.getLevel()).thenReturn(40);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final PartyMatchRoom room = new PartyMatchRoom(ROOM, "Hunters", 0, 40, 60, 2, owner);
                PartyMatchingRooms.enter(player, OTHER_ROOM);

                return PartyMatchingRooms.refusal(player, room) == null;
            });

            assertThat(actual).isTrue();
        }
    }
}
