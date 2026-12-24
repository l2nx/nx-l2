/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class HiddenGameMastersTest {
    private final Player player = mock(Player.class);
    private final PlayerLifecycles slices = mock(PlayerLifecycles.class);
    private MockedStatic<PlayerLifecycles> lifecycles;

    @BeforeEach
    void bindSlices() {
        lifecycles = mockStatic(PlayerLifecycles.class);
        lifecycles.when(PlayerLifecycles::current).thenReturn(slices);
    }

    @AfterEach
    void releaseSlices() {
        lifecycles.close();
    }

    private void become(boolean gameMaster, boolean invisible) {
        when(player.isGM()).thenReturn(gameMaster);
        when(player.isInvisible()).thenReturn(invisible);
        WorldLoopExtension.runInPass(() -> HiddenGameMasters.refresh(player));
    }

    private boolean isHidden() {
        return WorldLoopExtension.callInPass(() -> HiddenGameMasters.isHidden(player));
    }

    @ParameterizedTest(name = "a game master {0}, invisible {1}: hidden {2}")
    @CsvSource({"true, true, true", "true, false, false", "false, true, false", "false, false, false"})
    void refresh_shouldHide_onlyAnInvisibleGameMaster(boolean gameMaster, boolean invisible, boolean hidden) {
        become(gameMaster, invisible);

        assertThat(isHidden()).isEqualTo(hidden);
    }

    @Test
    void refresh_shouldTellTheSlicesOnce_atEachChange() {
        when(player.hasEnteredWorld()).thenReturn(true);

        become(true, true);
        become(true, true);
        verify(slices, times(1)).hidingChanged(player);

        become(true, false);
        verify(slices, times(2)).hidingChanged(player);
    }

    /** Entering tells everybody by itself. */
    @Test
    void refresh_shouldTellNobody_whileThePlayerEnters() {
        become(true, true);

        verify(slices, never()).hidingChanged(any());
    }

    /** An invisibility by a skill stays when the rights go. */
    @Test
    void refresh_shouldShowWhoIsNoGameMasterAnyMore() {
        when(player.hasEnteredWorld()).thenReturn(true);
        become(true, true);

        become(false, true);

        assertThat(isHidden()).isFalse();
        verify(slices, times(2)).hidingChanged(player);
    }
}
