/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partymatchingroom;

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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
}
