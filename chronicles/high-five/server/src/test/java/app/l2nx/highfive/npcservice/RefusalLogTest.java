/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.logging.RecordedLogs;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RefusalLogTest {
    private final Player player = WorldTestObjects.player(268_439_030);
    private final RecordedLogs logs = RecordedLogs.of(RefusalLog.class);

    @AfterEach
    void stopListening() {
        logs.close();
    }

    @Test
    void write_shouldWriteOneLineAMinuteForEachReason_andCountTheOthers(ManualGameClock clock) {
        refuse(NpcService.SHOP, 100);
        refuse(NpcService.HENNA_DRAW, 1);
        assertThat(logs.events()).hasSize(2);

        clock.advance(Duration.ofSeconds(61));
        refuse(NpcService.SHOP, 1);

        assertThat(logs.events()).hasSize(3);
        assertThat(logs.events().getLast().getFormattedMessage())
                .contains("SHOP")
                .contains("99 more");
    }

    private void refuse(NpcService reason, int times) {
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < times; i++) {
                RefusalLog.write(player, reason, "a test");
            }
        });
    }
}
