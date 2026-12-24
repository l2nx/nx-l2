/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** Ten points for five minutes with premium. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PremiumSystemConfig")
class PcCafePointsManagerTest {
    private static final Duration PERIOD = Duration.ofMinutes(5);

    private final PcCafePointsManager manager = new PcCafePointsManager();
    private final Player player = WorldTestObjects.player(1);

    private final boolean enabled = PremiumSystemConfig.PC_CAFE_ENABLED;
    private final boolean retailLike = PremiumSystemConfig.PC_CAFE_RETAIL_LIKE;
    private final boolean onlyPremium = PremiumSystemConfig.PC_CAFE_ONLY_PREMIUM;
    private final int rewardTime = PremiumSystemConfig.PC_CAFE_REWARD_TIME;
    private final int maxPoints = PremiumSystemConfig.PC_CAFE_MAX_POINTS;
    private final int points = PremiumSystemConfig.ACQUISITION_PC_CAFE_RETAIL_LIKE_POINTS;

    @BeforeEach
    void setUp() {
        PremiumSystemConfig.PC_CAFE_ENABLED = true;
        PremiumSystemConfig.PC_CAFE_RETAIL_LIKE = true;
        PremiumSystemConfig.PC_CAFE_ONLY_PREMIUM = true;
        PremiumSystemConfig.PC_CAFE_REWARD_TIME = (int) PERIOD.toMillis();
        PremiumSystemConfig.PC_CAFE_MAX_POINTS = 200_000;
        PremiumSystemConfig.ACQUISITION_PC_CAFE_RETAIL_LIKE_POINTS = 10;
        doAnswer(call -> when(player.getPcCafePoints()).thenReturn(call.getArgument(0)))
                .when(player)
                .setPcCafePoints(anyInt());
        WorldLoopExtension.runInPass(() -> manager.entered(player));
    }

    @AfterEach
    void restore() {
        PremiumSystemConfig.PC_CAFE_ENABLED = enabled;
        PremiumSystemConfig.PC_CAFE_RETAIL_LIKE = retailLike;
        PremiumSystemConfig.PC_CAFE_ONLY_PREMIUM = onlyPremium;
        PremiumSystemConfig.PC_CAFE_REWARD_TIME = rewardTime;
        PremiumSystemConfig.PC_CAFE_MAX_POINTS = maxPoints;
        PremiumSystemConfig.ACQUISITION_PC_CAFE_RETAIL_LIKE_POINTS = points;
    }

    @Test
    void points_shouldComeOnceAPeriod_fromTheTimeThePlayerHasPremium() {
        WorldLoopExtension.passAfter(PERIOD);
        assertThat(player.getPcCafePoints()).isZero();

        when(player.hasPremiumStatus()).thenReturn(true);
        WorldLoopExtension.passAfter(PERIOD);
        WorldLoopExtension.passAfter(PERIOD);

        assertThat(player.getPcCafePoints()).isEqualTo(20);
    }

    @Test
    void points_shouldNotBeAnnounced_whenThePlayerHasTheMost() {
        when(player.hasPremiumStatus()).thenReturn(true);
        when(player.getPcCafePoints()).thenReturn(200_000);

        WorldLoopExtension.passAfter(PERIOD);

        verify(player)
                .tell(
                        MessageKey
                                .THE_MAXIMUM_ACCUMULATION_ALLOWED_OF_PC_CAFE_POINTS_HAS_BEEN_EXCEEDED_YOU_CAN_NO_LONGER_ACQUIRE_PC_CAFE_POINTS);
        verify(player, never()).setPcCafePoints(anyInt());
    }

    @Test
    void points_shouldEnd_whenThePlayerLeaves() {
        when(player.hasPremiumStatus()).thenReturn(true);
        WorldLoopExtension.passAfter(PERIOD);

        WorldLoopExtension.runInPass(() -> manager.leaving(player));
        WorldLoopExtension.passAfter(PERIOD);

        assertThat(player.getPcCafePoints()).isEqualTo(10);
    }
}
