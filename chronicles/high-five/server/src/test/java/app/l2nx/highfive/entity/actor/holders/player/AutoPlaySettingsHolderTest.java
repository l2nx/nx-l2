/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AutoPlaySettingsHolderTest {

    @Nested
    class Settings {
        @Test
        void setters_shouldReplaceTheDefaults() {
            final AutoPlaySettingsHolder settings = new AutoPlaySettingsHolder();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                settings.setOptions(7);
                settings.setPickup(false);
                settings.setNextTargetMode(3);
                settings.setShortRange(true);
                settings.setRespectfulHunting(false);
                settings.setAutoPotionPercent(30);
                return List.of(
                        settings.getOptions(),
                        settings.doPickup(),
                        settings.getNextTargetMode(),
                        settings.isShortRange(),
                        settings.isRespectfulHunting(),
                        settings.getAutoPotionPercent());
            });

            assertThat(actual).containsExactly(7, false, 3, true, false, 30);
        }
    }
}
