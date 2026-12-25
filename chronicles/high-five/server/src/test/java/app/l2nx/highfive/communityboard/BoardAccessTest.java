/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.COMMUNITY_BOARD")
class BoardAccessTest {
    private final ChangedSetting<CommunityBoardSettings> board = ChangedSetting.of(GameSettings.COMMUNITY_BOARD);

    @AfterEach
    void restore() {
        board.close();
    }

    @ParameterizedTest(name = "board {0}, its shops {1}, fighting {2}, game master {3}: {4}")
    @CsvSource({
        "true, true, false, false, true",
        "false, true, false, false, false",
        "true, false, false, false, false",
        "true, true, true, false, false",
        "false, false, true, true, true"
    })
    void admitsDeal_shouldFollowTheRulesOfTheBoard(
            boolean boardOn, boolean shopsOn, boolean fighting, boolean gameMaster, boolean expected) {
        board.to("custom.enabled=" + boardOn, "custom.shops=" + shopsOn, "never-in-combat=true");
        final Player player = mock(Player.class);
        when(player.isInCombat()).thenReturn(fighting);
        when(player.isGM()).thenReturn(gameMaster);

        final boolean actual = WorldLoopExtension.callInPass(() -> BoardAccess.admitsDeal(player));

        assertThat(actual).isEqualTo(expected);
    }
}
