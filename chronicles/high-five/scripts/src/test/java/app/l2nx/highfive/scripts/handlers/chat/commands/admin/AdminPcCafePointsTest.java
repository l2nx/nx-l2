/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PcCafeSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PC_CAFE")
class AdminPcCafePointsTest {
    private final Player admin = mock(Player.class);

    private final ChangedSetting<PcCafeSettings> cafe = ChangedSetting.of(GameSettings.PC_CAFE, "most-points=100");

    @BeforeEach
    void theAdminHasPoints() {
        WorldLoopExtension.runInPass(() -> PcCafePoints.set(admin, 10));
    }

    @AfterEach
    void restoreConfig() {
        cafe.close();
    }

    @Nested
    class OnCommand {
        @ParameterizedTest
        @ValueSource(strings = {"set", "increase", "decrease", "rewardOnline"})
        void onCommand_shouldRefuseANegativeNumber(String action) {
            final HtmCache pages = mock(HtmCache.class);
            when(pages.getHtm(any(), anyString())).thenReturn("%points% %targetName%");
            when(admin.getName()).thenReturn("Admin");

            final boolean done = WorldLoopExtension.callInPass(() -> {
                try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class)) {
                    cache.when(HtmCache::getInstance).thenReturn(pages);
                    return new AdminPcCafePoints().onCommand("admin_pccafepoints " + action + " -5", admin);
                }
            });

            assertThat(done).isFalse();
            verify(admin).sendSysMessage("The number of points must not be negative.");
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> PcCafePoints.of(admin)))
                    .isEqualTo(10);
        }
    }
}
