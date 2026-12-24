/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.managers.SeedOfDestructionManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminGraciaSeedsTest {
    @ParameterizedTest(name = "stage {0}: set {1} times")
    @CsvSource({"2, 1", "0, 0", "-1, 0", "two, 0", "'', 0"})
    void onCommand_shouldSetAStageThatCanBeStored_andNoOther(String stage, int set) {
        final SeedOfDestructionManager destruction = mock(SeedOfDestructionManager.class);
        GraciaSeedsFixture.startAnew();
        final AdminGraciaSeeds commands = new AdminGraciaSeeds();
        final Player master = mock(Player.class);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<SeedOfDestructionManager> ofDestruction = mockStatic(SeedOfDestructionManager.class);
                    MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
                ofDestruction.when(SeedOfDestructionManager::getInstance).thenReturn(destruction);
                pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class, RETURNS_DEEP_STUBS));

                commands.onCommand("admin_set_sodstate " + stage, master);
                commands.onCommand("admin_set_soistage " + stage, master);

                assertThat(new SeedOfInfinity().stage()).isEqualTo(set == 0 ? 1 : 2);
            }
        });

        verify(destruction, times(set)).setSoDState(anyInt(), eq(true));
    }
}
