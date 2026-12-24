/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.matching.MatchingRoom;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.PartySeekers;
import app.l2nx.highfive.matching.RoomAnnouncements;
import app.l2nx.highfive.matching.RoomPlayers;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class AnnouncePartyRoomHandlerTest {
    private static final RoomSettings SETTINGS = RoomSettings.builder()
            .title("Hunters")
            .minLevel(40)
            .maxLevel(60)
            .maxMembers(3)
            .build();

    private final RoomPlayers players = new RoomPlayers();
    private final MatchingRooms rooms = new MatchingRooms(new PartySeekers());
    private final RoomAnnouncements announcements = mock(RoomAnnouncements.class);
    private final Player owner = players.enter("Alice", 50);
    private final Player member = players.enter("Bob", 50);
    private final Player third = players.enter("Carol", 50);
    private final MatchingRoom room = WorldLoopExtension.callInPass(() -> {
        rooms.open(owner, SETTINGS);
        rooms.enter(member, rooms.ownedBy(owner));
        return rooms.ownedBy(owner);
    });

    @AfterEach
    void close() {
        players.close();
    }

    private void announce(Player player) {
        WorldLoopExtension.runInPass(
                () -> new AnnouncePartyRoomHandler(rooms, announcements).handle(player, AnnouncePartyRoom.INSTANCE));
    }

    @Test
    void announce_shouldTellTheOwner_whenItIsTooEarly() {
        announce(owner);

        verify(announcements).announce(room);
        assertThat(players.told(owner)).last().isEqualTo(ServerTextShown.of(ServerText.ROOM_ANNOUNCED_TOO_OFTEN));
    }

    @Test
    void announce_shouldBeForTheOwnerAlone() {
        announce(member);
        announce(third);

        verifyNoInteractions(announcements);
    }

    @Test
    void announce_shouldNotBeAWayAroundAChatBan() {
        when(owner.isChatBanned()).thenReturn(true);
        when(owner.getEffectList()).thenReturn(mock(EffectList.class));

        announce(owner);

        verifyNoInteractions(announcements);
        assertThat(players.told(owner)).last().isEqualTo(MessageShown.of(MessageKey.CHAT_PROHIBITED));
    }

    @Test
    void announce_shouldBeRefused_whenNobodyCouldEnter() {
        WorldLoopExtension.runInPass(() -> rooms.enter(third, room));

        announce(owner);

        verifyNoInteractions(announcements);
    }
}
