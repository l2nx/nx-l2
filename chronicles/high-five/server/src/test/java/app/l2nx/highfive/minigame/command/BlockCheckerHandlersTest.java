/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlockCheckerHandlersTest {
    private static final int ARENA = 0;
    private static final int RED = 0;
    private static final int BLUE = 1;

    private final Player red = WorldTestObjects.player(1);
    private final Player blue = WorldTestObjects.player(2);
    private final Player outsider = WorldTestObjects.player(3);

    @BeforeEach
    void openTheQueue() {
        WorldLoopExtension.runInPass(() -> {
            final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
            arenas.startUpParticipantsQueue();
            arenas.getHolder(ARENA).addPlayer(red, RED);
            arenas.getHolder(ARENA).addPlayer(blue, BLUE);
        });
    }

    @AfterEach
    void closeTheQueue() {
        WorldLoopExtension.runInPass(() -> {
            HandysBlockCheckerManager.getInstance().setArenaFree(ARENA);
            HandysBlockCheckerManager.getInstance().clearPaticipantQueueByArenaId(ARENA);
            // The manager outlives the class, and the loop that would end the penalty does not.
            HandysBlockCheckerManager.getInstance().removePenalty(red.getObjectId());
        });
    }

    @Test
    void handle_shouldCountNoVote_whileTheMatchRuns() {
        WorldLoopExtension.runInPass(
                () -> HandysBlockCheckerManager.getInstance().setArenaBeingUsed(ARENA));

        vote(red, ARENA);

        assertThat(votes()).isZero();
    }

    @Test
    void handle_shouldChangeTheTeam_onlyOfAParticipant() {
        change(outsider, ARENA, true);
        assertThat(teamOf(outsider)).isEqualTo(-1);

        change(red, ARENA, true);
        assertThat(teamOf(red)).isEqualTo(BLUE);
    }

    @Test
    void handle_shouldChangeNoTeam_whenTheClientAsksTooFast() {
        change(red, ARENA, false);

        assertThat(teamOf(red)).isEqualTo(RED);
    }

    @Test
    void handle_shouldLetAParticipantGo_butNotOnceTheMatchRuns() {
        WorldLoopExtension.runInPass(
                () -> HandysBlockCheckerManager.getInstance().setArenaBeingUsed(ARENA));
        entry(red, ARENA, true, true);
        assertThat(teamOf(red)).isEqualTo(RED);

        WorldLoopExtension.runInPass(() -> {
            HandysBlockCheckerManager.getInstance().setArenaFree(ARENA);
            // The last of a team would end the event, which this test does not have.
            HandysBlockCheckerManager.getInstance().getHolder(ARENA).addPlayer(outsider, RED);
        });
        entry(red, ARENA, true, true);
        assertThat(teamOf(red)).isEqualTo(-1);
    }

    @Test
    void handle_shouldCountNoVote_ofOneWhoIsNotReady() {
        WorldLoopExtension.runInPass(
                () -> new VoteForBlockCheckerHandler().handle(red, new VoteForBlockChecker(ARENA, false)));

        assertThat(votes()).isZero();
    }

    /** Two of two have to agree: more than a half starts the match. */
    @Test
    void handle_shouldCountEachParticipantOnce() {
        vote(outsider, ARENA);
        vote(outsider, ARENA);
        vote(red, ARENA);
        vote(red, ARENA);
        assertThat(votes()).isEqualTo(1);
    }

    @ParameterizedTest(name = "arena {0}")
    @CsvSource({"-1", "4"})
    void handle_shouldIgnoreAnArenaThatDoesNotExist(int arena) {
        vote(red, arena);
        change(red, arena, true);

        assertThat(votes()).isZero();
        assertThat(teamOf(red)).isEqualTo(RED);
    }

    private static int votes() {
        return WorldLoopExtension.callInPass(
                () -> HandysBlockCheckerManager.getInstance().votes(ARENA));
    }

    private static int teamOf(Player player) {
        return WorldLoopExtension.callInPass(
                () -> HandysBlockCheckerManager.getInstance().getHolder(ARENA).getPlayerTeam(player));
    }

    private static void vote(Player player, int arena) {
        WorldLoopExtension.runInPass(
                () -> new VoteForBlockCheckerHandler().handle(player, new VoteForBlockChecker(arena, true)));
    }

    private static void change(Player player, int arena, boolean inTime) {
        entry(player, arena, false, inTime);
    }

    private static void entry(Player player, int arena, boolean leaves, boolean inTime) {
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.GROUP_CHANGE)).thenReturn(inTime);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        WorldLoopExtension.runInPass(
                () -> new ChangeBlockCheckerEntryHandler().handle(player, new ChangeBlockCheckerEntry(arena, leaves)));
    }
}
