/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.matching.MatchingRooms;
import app.l2nx.highfive.matching.PartySeekers;
import app.l2nx.highfive.matching.RoomPlayers;
import app.l2nx.highfive.matching.RoomSettings;
import app.l2nx.highfive.matching.view.RoomInvited;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.PlayerRequests;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class InviteToPartyRoomHandlerTest {
    private final RoomPlayers players = new RoomPlayers();
    private final MatchingRooms rooms = new MatchingRooms(new PartySeekers());
    private final Player owner = players.enter("Alice", 50);
    private final Player outsider = players.enter("Dave", 50);

    @BeforeEach
    void openTheRoom() {
        // As WorldObject answers.
        when(outsider.isVisibleFor(any()))
                .thenAnswer(call ->
                        !outsider.isInvisible() || call.<Player>getArgument(0).isGM());
        final RoomSettings settings = RoomSettings.builder()
                .title("Hunters")
                .minLevel(1)
                .maxLevel(85)
                .maxMembers(9)
                .build();
        WorldLoopExtension.runInPass(() -> rooms.open(owner, settings));
    }

    @AfterEach
    void close() {
        players.close();
    }

    @Test
    void handle_shouldAskThePlayer() {
        invite("Dave");

        assertThat(players.told(outsider)).containsExactly(new RoomInvited("Alice", "Hunters"));
    }

    @Test
    void handle_shouldAnswerAsForNobody_whenTheGameMasterHides() {
        hideAsGameMaster(outsider);

        invite("Nobody");
        invite("Dave");

        final MessageShown away = MessageShown.of(MessageKey.PLAYER_NOT_ONLINE);
        assertThat(players.told(owner)).endsWith(away, away);
        assertThat(players.told(outsider)).isEmpty();
        assertThat(isAnybodyAsked()).isFalse();
    }

    @Test
    void handle_shouldAskTheHiddenGameMaster_whenAnotherGameMasterInvites() {
        hideAsGameMaster(outsider);
        when(owner.isGM()).thenReturn(true);

        invite("Dave");

        assertThat(players.told(outsider)).containsExactly(new RoomInvited("Alice", "Hunters"));
    }

    @Test
    void handle_shouldAskNobody_whenTheOwnerNamesItself() {
        when(owner.isVisibleFor(any())).thenReturn(true);

        invite("Alice");

        assertThat(players.told(owner)).endsWith(MessageShown.of(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET));
        assertThat(isAnybodyAsked()).isFalse();
    }

    private void invite(String name) {
        WorldLoopExtension.runInPass(
                () -> new InviteToPartyRoomHandler(rooms).handle(owner, new InviteToPartyRoom(name)));
    }

    private static void hideAsGameMaster(Player player) {
        when(player.isGM()).thenReturn(true);
        when(player.isInvisible()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> HiddenGameMasters.refresh(player));
    }

    private boolean isAnybodyAsked() {
        return WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(owner) || PlayerRequests.isOpen(outsider));
    }
}
