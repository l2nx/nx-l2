/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class RequestDuelAnswerStartTest {
    private final Player challenger = WorldTestObjects.player(1);
    private final Player challenged = WorldTestObjects.player(2);
    private final DuelManager duels = mock(DuelManager.class);

    @ParameterizedTest(name = "party duel {0}, the answer says {1}")
    @CsvSource({"false, 1, 0", "false, 0, 0", "true, 0, 1", "true, 1, 1"})
    void run_shouldStartTheDuelOfTheChallenge_whateverTheAnswerSays(boolean partyDuel, int answered, int started) {
        lead(challenger, true);
        lead(challenged, true);

        accept(partyDuel, answered);

        verify(duels).addDuel(challenger, challenged, started);
    }

    @ParameterizedTest(name = "in a party {0}, its leader {1}")
    @CsvSource({"false, false", "true, false"})
    void run_shouldStartNothing_whenTheChallengedLeadsNoPartyAnyMore(boolean inParty, boolean leads) {
        lead(challenger, true);
        if (inParty) {
            lead(challenged, leads);
        }

        accept(true, 1);

        verify(duels, never()).addDuel(any(), any(), anyInt());
    }

    @ParameterizedTest(name = "party duel {0}, the challenger fights already {1}, the challenged {2}: started {3}")
    @CsvSource({"false, true, false, 0", "false, false, true, 0", "true, false, true, 0", "true, false, false, 1"})
    void run_shouldStartNothing_whenAFightHasBegunSinceTheChallenge(
            boolean partyDuel, boolean challengerFights, boolean challengedFights, int started) {
        lead(challenger, true);
        lead(challenged, true);
        when(challenger.isInCombat()).thenReturn(challengerFights);
        when(challenged.isInCombat()).thenReturn(challengedFights);

        accept(partyDuel, 0);

        verify(duels, times(started)).addDuel(any(), any(), anyInt());
    }

    @Test
    void run_shouldStartNothing_whenTheTwoAreFarFromEachOtherByNow() {
        when(challenger.isInsideRadius2D(challenged, 250)).thenReturn(false);

        accept(false, 0);

        verify(duels, never()).addDuel(any(), any(), anyInt());
    }

    @BeforeEach
    void bothMayFight() {
        when(challenger.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        when(challenged.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        when(challenger.isInsideRadius2D(challenged, 250)).thenReturn(true);
    }

    @AfterEach
    void leaveTheWorld() {
        WorldLoopExtension.runInPass(() -> List.of(challenger, challenged).forEach(World::removeObject));
    }

    private static void lead(Player player, boolean leads) {
        final Party party = mock(Party.class);
        when(party.isLeader(player)).thenReturn(leads);
        when(player.getParty()).thenReturn(party);
        when(party.getMembers()).thenReturn(List.of(player));
    }

    private void accept(boolean partyDuel, int answered) {
        RequestingPlayers.asksWithoutALimit(challenger);
        when(challenged.getBlockList()).thenReturn(new BlockList(challenged));
        WorldLoopExtension.runInPass(() -> {
            World.addObject(challenger);
            World.addObject(challenged);
            PlayerRequests.ask(challenger, challenged, new DuelChallenge(partyDuel));
        });
        try (MockedStatic<DuelManager> manager = mockStatic(DuelManager.class)) {
            manager.when(DuelManager::getInstance).thenReturn(duels);
            Packets.send(challenged, new RequestDuelAnswerStart(), answered, 0, 1);
        }
    }
}
