/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerTeleportTimeoutTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final Duration LIMIT = Duration.ofSeconds(120);

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private int previousLimit;

    @BeforeEach
    void setUp() {
        previousLimit = PlayerConfig.TELEPORT_WATCHDOG_TIMEOUT;
        PlayerConfig.TELEPORT_WATCHDOG_TIMEOUT = (int) LIMIT.toSeconds();
        doNothing().when(player).onTeleported();
    }

    @AfterEach
    void restoreTheLimit() {
        PlayerConfig.TELEPORT_WATCHDOG_TIMEOUT = previousLimit;
        WorldLoopExtension.runInPass(() -> World.setLoading(player, false));
    }

    @Test
    void teleport_shouldEndByItself_whenTheClientNeverAnswers() {
        WorldLoopExtension.runInPass(() -> player.setTeleporting(true));

        WorldLoopExtension.passAfter(LIMIT.minusSeconds(1));
        verify(player, never()).onTeleported();

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        verify(player).onTeleported();
    }

    @Test
    void teleport_shouldHaveItsWholeTime_whenItStartsBeforeThePreviousOneEnded() {
        WorldLoopExtension.runInPass(() -> player.setTeleporting(true));
        WorldLoopExtension.passAfter(LIMIT.minusSeconds(10));
        WorldLoopExtension.runInPass(() -> player.setTeleporting(true));

        WorldLoopExtension.passAfter(Duration.ofSeconds(10));

        verify(player, never()).onTeleported();
    }

    @Test
    void teleport_shouldNotEndAgain_whenTheClientAnswered() {
        WorldLoopExtension.runInPass(() -> player.setTeleporting(true));
        WorldLoopExtension.runInPass(() -> player.setTeleporting(false));

        WorldLoopExtension.passAfter(LIMIT);

        verify(player, never()).onTeleported();
    }

    @Test
    void teleport_shouldCountAsLoading_untilItEnds() {
        WorldLoopExtension.runInPass(() -> player.setTeleporting(true));
        assertThat(WorldLoopExtension.callInPass(World::getLoadingPlayers)).containsExactly(player);

        WorldLoopExtension.runInPass(() -> player.setTeleporting(false));

        assertThat(WorldLoopExtension.callInPass(World::getLoadingPlayers)).isEmpty();
    }

    @Test
    void teleport_shouldNotCountAsLoading_whenThePlayerHasLeft() {
        ReflectionTestUtils.setField(player, "leftWorldAt", 1L);

        WorldLoopExtension.runInPass(() -> player.setTeleporting(true));

        assertThat(WorldLoopExtension.callInPass(World::getLoadingPlayers)).isEmpty();
    }
}
