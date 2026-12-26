/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.HandysBlockCheckerEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.minigame.BlockCheckerSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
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
class HandysBlockCheckerEventTest {
    private static final int FIRST_MANAGER = 32521;

    private final BlockChecker blockChecker = mock(BlockChecker.class);

    @ParameterizedTest(name = "manager {0}, arena {1}")
    @CsvSource({"32521, 0", "32522, 1", "32523, 2", "32524, 3"})
    void manager_shouldPutThePlayerOnTheListOfItsArena(int manager, int arena) {
        try (ScriptPlay play = new ScriptPlay(new HandysBlockCheckerEvent(blockChecker))) {
            final Player player = play.player();

            play.firstTalk(player, play.npc(manager));

            verify(blockChecker).register(player, arena);
            verifyNoMoreInteractions(blockChecker);
            assertThat(play.pagesOf(player)).isEmpty();
        }
    }

    @Test
    void arenas_shouldOpenOnce_whenTheServerStarts() {
        try (ScriptPlay play = new ScriptPlay(new HandysBlockCheckerEvent(blockChecker))) {
            verifyNoInteractions(blockChecker);

            play.start();

            verify(blockChecker).openArenas();
        }
    }

    @Test
    void script_shouldDoNothing_whenTheGameIsSwitchedOff() {
        try (ChangedSetting<BlockCheckerSettings> _ = ChangedSetting.of(GameSettings.BLOCK_CHECKER, "enabled=false");
                ScriptPlay play = new ScriptPlay(new HandysBlockCheckerEvent(blockChecker))) {
            play.start();
            play.firstTalk(play.player(), play.npc(FIRST_MANAGER));

            verifyNoInteractions(blockChecker);
        }
    }
}
