/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.LevelSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

@ResourceLock("GameSettings.LEVEL")
@ResourceLock("ExperienceData")
class ExperienceDataTest {
    private final ChangedSetting<LevelSettings> levels = ChangedSetting.of(GameSettings.LEVEL);
    private final Object before = ReflectionTestUtils.getField(ExperienceData.class, "instance");
    private final ExperienceData data = new ExperienceData();

    @AfterEach
    void restore() {
        levels.close();
        ReflectionTestUtils.setField(ExperienceData.class, "instance", before);
    }

    @Nested
    class Load {
        @ParameterizedTest(name = "last = {0}")
        @ValueSource(ints = {80, 85})
        void load_shouldEndAtTheSetting_whenTheTableReachesIt(int level) {
            levels.to("last=" + level);

            data.load();

            assertThat(data.getMaxLevel()).isEqualTo((byte) (level + 1));
            assertThat(data.getExpForLevel(127))
                    .isEqualTo(data.getExpForLevel(level + 1))
                    .isGreaterThan(data.getExpForLevel(level));
        }

        @Test
        void load_shouldRefuse_whenTheTableEndsBelowTheSetting() {
            levels.to("last=86");

            assertThatIllegalStateException()
                    .isThrownBy(data::load)
                    .withMessage("l2nx.level.last is 86, but experience.xml ends at level 85");
        }
    }
}
