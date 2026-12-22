/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class GrandBossesTest {
    private static final int BOSS = 29_068;

    private final GrandBossManager stored = mock(GrandBossManager.class);
    private final GrandBosses bosses = new GrandBosses(stored, mock(Spawns.class));
    private final StatSet row = new StatSet();
    private final List<String> came = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(stored.getStatSet(BOSS)).thenReturn(row);
    }

    @Test
    void status_shouldKeepTheStoredNumbers() {
        when(stored.getStatus(BOSS)).thenReturn(3);

        assertThat(bosses.status(BOSS)).isEqualTo(BossStatus.DEAD);
        bosses.setStatus(BOSS, BossStatus.WAITING);
        verify(stored).setStatus(BOSS, 1);
    }

    @Test
    void returnAt_shouldStoreTheDate_andRunThen() {
        final Instant date = now().plus(Duration.ofDays(11));

        returnAt(date, "back");

        assertThat(bosses.storedReturn(BOSS)).isEqualTo(date);
        WorldLoopExtension.passAfter(Duration.ofDays(10));
        assertThat(came).isEmpty();
        WorldLoopExtension.passAfter(Duration.ofDays(1));
        assertThat(came).containsExactly("back");
    }

    @Test
    void returnAt_shouldRunAtOnce_whenTheDateIsOver() {
        returnAt(now().minus(Duration.ofDays(1)), "late");

        WorldLoopExtension.passAfter(Duration.ofMillis(1));

        assertThat(came).containsExactly("late");
    }

    @Test
    void returnAt_shouldReplaceTheEarlierDate() {
        returnAt(now().plus(Duration.ofDays(1)), "first");
        returnAt(now().plus(Duration.ofDays(2)), "second");

        WorldLoopExtension.passAfter(Duration.ofDays(3));

        assertThat(came).containsExactly("second");
    }

    @Test
    void returnNow_shouldRunAtOnce_andNotAgainAtTheDate() {
        returnAt(now().plus(Duration.ofDays(1)), "back");

        WorldLoopExtension.runInPass(() -> {
            bosses.returnNow(BOSS);
            assertThat(came).containsExactly("back");
        });
        WorldLoopExtension.passAfter(Duration.ofDays(2));

        assertThat(came).containsExactly("back");
    }

    /** The tests of the class share the clock and move it. */
    private static Instant now() {
        return WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis()));
    }

    private void returnAt(Instant date, String name) {
        WorldLoopExtension.runInPass(() -> bosses.returnAt(BOSS, date, () -> came.add(name)));
    }
}
