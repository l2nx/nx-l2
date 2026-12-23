/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.actions.click;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DoorClickTest {
    @ParameterizedTest(name = "{0}: opened {2}")
    @MethodSource
    void answer_shouldOpenTheGate_onlyWhenThePlayerStillMay(String then, BiConsumer<Player, Door> change, int opened) {
        final Player player = mock(Player.class);
        final Door gate = mock(Door.class);
        final Clan clan = mock(Clan.class);
        final ClanHall hall = mock(ClanHall.class);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getTarget()).thenReturn(gate);
        when(gate.asDoor()).thenReturn(gate);
        when(gate.getTemplate()).thenReturn(mock(DoorTemplate.class));
        when(player.getClan()).thenReturn(clan);
        when(clan.getId()).thenReturn(5);
        when(hall.getOwnerId()).thenReturn(5);
        when(gate.getClanHall()).thenReturn(hall);
        when(gate.isInsideRadius2D(any(Player.class), anyInt())).thenReturn(true);

        try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class)) {
            hostility.when(() -> Hostility.attacksOnClick(player, gate)).thenReturn(false);
            WorldLoopExtension.runInPass(() -> new DoorClick().onAction(player, gate, true));
            change.accept(player, gate);
            WorldLoopExtension.runInPass(() -> Questions.answer(player, 1, true));
        }

        verify(gate, times(opened)).setOpen(true);
        verify(gate, never()).setOpen(false);
    }

    static Stream<Arguments> answer_shouldOpenTheGate_onlyWhenThePlayerStillMay() {
        return Stream.of(
                then("nothing changes", (_, _) -> {}, 1),
                then(
                        "the clan loses the hall",
                        (_, gate) -> when(gate.getClanHall()).thenReturn(null),
                        0),
                then(
                        "the player leaves the clan",
                        (player, _) -> when(player.getClan()).thenReturn(null),
                        0),
                then(
                        "the player selects something else",
                        (player, _) -> when(player.getTarget()).thenReturn(null),
                        0),
                then(
                        "the player walks away",
                        (_, gate) -> when(gate.isInsideRadius2D(any(Player.class), anyInt()))
                                .thenReturn(false),
                        0));
    }

    private static Arguments then(String name, BiConsumer<Player, Door> change, int opened) {
        return Arguments.of(name, change, opened);
    }
}
