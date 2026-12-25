/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PcCafeSettings;
import app.l2nx.highfive.config.PremiumSettings;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Ten points for five minutes with premium. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PREMIUM")
@ResourceLock("GameSettings.PC_CAFE")
class PcCafePointsManagerTest {
    private static final Duration PERIOD = Duration.ofMinutes(5);

    private final PcCafePointsManager manager = new PcCafePointsManager();
    private final Player player = WorldTestObjects.player(1);

    private final ChangedSetting<PremiumSettings> premium = ChangedSetting.of(GameSettings.PREMIUM, "enabled=true");
    private final ChangedSetting<PcCafeSettings> cafe = ChangedSetting.of(
            GameSettings.PC_CAFE, "enabled=true", "only-premium=true", "time.every=5m", "time.points=10");

    @BeforeEach
    void setUp() {
        WorldLoopExtension.runInPass(() -> manager.entered(player));
    }

    @AfterEach
    void restore() {
        premium.close();
        cafe.close();
    }

    private int points() {
        return WorldLoopExtension.callInPass(() -> PcCafePoints.of(player));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"-1, 0", "0, 0", "200, 200", "201, 200"})
    void set_shouldStayBetweenNoneAndTheMaximum(int count, int expected) {
        cafe.to("most-points=200");

        WorldLoopExtension.runInPass(() -> PcCafePoints.set(player, count));

        assertThat(points()).isEqualTo(expected);
    }

    @Test
    void points_shouldComeOnceAPeriod_fromTheTimeThePlayerHasPremium() {
        WorldLoopExtension.passAfter(PERIOD);
        assertThat(points()).isZero();

        WorldLoopExtension.runInPass(() -> Premiums.begin(player));
        WorldLoopExtension.passAfter(PERIOD);
        WorldLoopExtension.passAfter(PERIOD);

        assertThat(points()).isEqualTo(20);
    }

    @Test
    void points_shouldNotBeAnnounced_whenThePlayerHasTheMost() {
        WorldLoopExtension.runInPass(() -> Premiums.begin(player));
        WorldLoopExtension.runInPass(() -> PcCafePoints.set(player, 200_000));

        WorldLoopExtension.passAfter(PERIOD);

        verify(player)
                .tell(
                        MessageKey
                                .THE_MAXIMUM_ACCUMULATION_ALLOWED_OF_PC_CAFE_POINTS_HAS_BEEN_EXCEEDED_YOU_CAN_NO_LONGER_ACQUIRE_PC_CAFE_POINTS);
        assertThat(points()).isEqualTo(200_000);
    }

    @Test
    void points_shouldEnd_whenThePlayerLeaves() {
        WorldLoopExtension.runInPass(() -> Premiums.begin(player));
        WorldLoopExtension.passAfter(PERIOD);

        WorldLoopExtension.runInPass(() -> manager.leaving(player));
        WorldLoopExtension.passAfter(PERIOD);

        assertThat(points()).isEqualTo(10);
    }
}
