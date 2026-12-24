/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import app.l2nx.highfive.config.PlayerConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

@ResourceLock("PlayerConfig")
@ResourceLock("ExperienceData")
class ExperienceDataTest {
    private final byte configured = PlayerConfig.PLAYER_MAXIMUM_LEVEL;
    private final Object before = ReflectionTestUtils.getField(ExperienceData.class, "instance");
    private final ExperienceData data = new ExperienceData();

    @AfterEach
    void restore() {
        PlayerConfig.PLAYER_MAXIMUM_LEVEL = configured;
        ReflectionTestUtils.setField(ExperienceData.class, "instance", before);
    }

    @Nested
    class Load {
        @ParameterizedTest(name = "MaximumPlayerLevel = {0}")
        @ValueSource(ints = {80, 85})
        void load_shouldEndAtTheSetting_whenTheTableReachesIt(int level) {
            configure(level);

            data.load();

            assertThat(data.getMaxLevel()).isEqualTo((byte) (level + 1));
            assertThat(data.getExpForLevel(127)).isEqualTo(data.getExpForLevel(level + 1));
        }

        @Test
        void load_shouldRefuse_whenTheTableEndsBelowTheSetting() {
            configure(86);

            assertThatIllegalStateException()
                    .isThrownBy(data::load)
                    .withMessage("MaximumPlayerLevel is 86, but experience.xml ends at level 85");
        }
    }

    /** As the config keeps it, one above the setting. */
    private static void configure(int level) {
        PlayerConfig.PLAYER_MAXIMUM_LEVEL = (byte) (level + 1);
    }
}
