// SPDX-FileCopyrightText: 2026 L2NX contributors
// SPDX-License-Identifier: Apache-2.0
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class HomeBoardTest {
    private final HomeBoard board = new HomeBoard();
    private final Player player = mock(Player.class);

    /** Outside of a peace zone a service that the board has is refused with a word, and one that it has not says nothing. */
    @ParameterizedTest(name = "board {0}, heals {1}: {2}")
    @CsvSource({"true, true, 1", "false, true, 0", "true, false, 0"})
    void service_shouldAnswer_onlyWhenTheBoardHasIt(boolean custom, boolean heals, int answers) {
        try (ChangedSetting<?> _ = ChangedSetting.of(
                GameSettings.COMMUNITY_BOARD,
                "in-peace-zones-only=true",
                "custom.enabled=" + custom,
                "custom.heal.enabled=" + heals)) {
            WorldLoopExtension.runInPass(() -> board.onCommand("_bbsheal;buffer/main", player));
        }

        verify(player, times(answers)).tell(ServerText.BOARD_ONLY_IN_PEACE_ZONE);
    }
}
