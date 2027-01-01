/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.RoomPlayers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Who may not dismiss a party from the command channel, and who is no target. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class DismissPartyFromChannelTest {
    private final RoomPlayers players = new RoomPlayers();
    private final CommandChannel channel = mock(CommandChannel.class);
    private final Map<String, Player> named = Stream.of(
                    "Leader", "Member", "SecondLeader", "ThirdLeader", "Outsider", "Loner")
            .collect(Collectors.toMap(Function.identity(), name -> players.enter(name, 80)));

    @BeforeEach
    void formTheChannel() {
        when(channel.isLeader(named.get("Leader"))).thenReturn(true);
        for (Party party : new Party[] {
            RoomPlayers.party(named.get("Leader"), named.get("Member")),
            RoomPlayers.party(named.get("SecondLeader")),
            RoomPlayers.party(named.get("ThirdLeader"))
        }) {
            when(party.isInCommandChannel()).thenReturn(true);
            when(party.getCommandChannel()).thenReturn(channel);
        }
        RoomPlayers.party(named.get("Outsider"));
    }

    @AfterEach
    void close() {
        players.close();
    }

    private void isRefused(String dismissing, String name, MessageKey why) {
        final Player player = named.get(dismissing);

        WorldLoopExtension.runInPass(
                () -> new DismissPartyFromChannelHandler().handle(player, new DismissPartyFromChannel(name)));

        assertThat(players.told(player)).containsExactly(MessageShown.of(why));
        verify(channel, never()).removeParty(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SecondLeader", "Member", "Outsider", "Loner"})
    void handle_shouldSayThatItMayNot_toWhoDoesNotLeadAChannel(String dismissing) {
        isRefused(dismissing, "ThirdLeader", MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Nobody", "Member", "Outsider", "Loner"})
    void handle_shouldFindNoTarget_whenItIsInNoOtherPartyOfTheChannel(String name) {
        isRefused("Leader", name, MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
    }
}
