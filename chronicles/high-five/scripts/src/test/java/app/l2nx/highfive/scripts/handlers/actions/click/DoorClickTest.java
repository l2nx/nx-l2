/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.actions.click;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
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
import org.junit.jupiter.params.provider.CsvSource;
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
        when(player.getClan()).thenReturn(clan);
        when(clan.getId()).thenReturn(5);
        when(hall.getOwnerId()).thenReturn(5);
        when(gate.getClanHall()).thenReturn(hall);
        when(player.hasAccess(ClanAccess.HALL_OPEN_DOOR)).thenReturn(true);
        when(player.isInsideRadius2D(any(Door.class), anyInt())).thenReturn(true);

        try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class);
                MockedStatic<Doors> doors = mockStatic(Doors.class)) {
            hostility.when(() -> Hostility.attacksOnClick(player, gate)).thenReturn(false);
            WorldLoopExtension.runInPass(() -> new DoorClick().onAction(player, gate, true));
            change.accept(player, gate);
            WorldLoopExtension.runInPass(() -> Questions.answer(player, 1, true));

            doors.verify(() -> Doors.open(gate), times(opened));
            doors.verify(() -> Doors.close(any()), never());
        }
    }

    @ParameterizedTest(name = "opened by a click {0}, under siege {1}, right to the doors {2}: asked {3}")
    @CsvSource({"true, false, true, 1", "false, false, true, 0", "true, true, true, 0", "true, false, false, 0"})
    void onAction_shouldAskTheOwnersOfAFortress_onlyAboutADoorOpenedByAClick(
            boolean byClick, boolean siege, boolean right, int asked) {
        final Player player = mock(Player.class);
        final Door door = mock(Door.class);
        final Clan clan = mock(Clan.class);
        final Fort fort = mock(Fort.class);
        final FortSiege fortSiege = mock(FortSiege.class);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getTarget()).thenReturn(door);
        when(door.asDoor()).thenReturn(door);
        when(player.getClan()).thenReturn(clan);
        when(door.getFort()).thenReturn(fort);
        when(door.isOpenableByClick()).thenReturn(byClick);
        when(fort.getOwnerClan()).thenReturn(clan);
        when(player.hasAccess(ClanAccess.CASTLE_OPEN_DOOR)).thenReturn(right);
        when(fort.getSiege()).thenReturn(fortSiege);
        when(fortSiege.isInProgress()).thenReturn(siege);
        when(player.isInsideRadius2D(any(Door.class), anyInt())).thenReturn(true);

        try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class);
                MockedStatic<Questions> questions = mockStatic(Questions.class)) {
            hostility.when(() -> Hostility.attacksOnClick(player, door)).thenReturn(false);

            WorldLoopExtension.runInPass(() -> new DoorClick().onAction(player, door, true));

            questions.verify(() -> Questions.ask(eq(player), any()), times(asked));
        }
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
                        "the player loses the right to the doors",
                        (player, _) -> when(player.hasAccess(ClanAccess.HALL_OPEN_DOOR))
                                .thenReturn(false),
                        0),
                then(
                        "the player selects something else",
                        (player, _) -> when(player.getTarget()).thenReturn(null),
                        0),
                then(
                        "the player walks away",
                        (player, _) -> when(player.isInsideRadius2D(any(Door.class), anyInt()))
                                .thenReturn(false),
                        0));
    }

    private static Arguments then(String name, BiConsumer<Player, Door> change, int opened) {
        return Arguments.of(name, change, opened);
    }
}
