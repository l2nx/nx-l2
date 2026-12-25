/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SubclassTest {
    private static final int CLASS_ID = 2;

    @Nested
    class Accessors {
        @Test
        void constructor_shouldKeepTheStoredValues() {
            final Subclass subClass = new Subclass(CLASS_ID, 1000L, 50, (byte) 45, 3);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> List.of(
                    subClass.getId(),
                    subClass.getExp(),
                    subClass.getSp(),
                    subClass.getLevel(),
                    subClass.getClassIndex()));

            assertThat(actual).containsExactly(CLASS_ID, 1000L, 50L, (byte) 45, 3);
        }

        @Test
        void setSp_shouldReplaceTheSp() {
            final Subclass subClass = new Subclass(CLASS_ID, 1000L, 50, (byte) 45, 3);

            final long actual = WorldLoopExtension.callInPass(() -> {
                subClass.setSp(70L);
                return subClass.getSp();
            });

            assertThat(actual).isEqualTo(70L);
        }
    }

    @Nested
    @ResourceLock("GameSettings.SUBCLASS")
    class SetLevel {
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"49, 50", "50, 50", "59, 59", "60, 60", "61, 60"})
        void setLevel_shouldStayBetweenTheFirstAndTheLast(byte level, byte expected) {
            final ExperienceData table = mock(ExperienceData.class);
            when(table.getMaxLevel()).thenReturn((byte) 86);
            try (ChangedSetting<SubclassSettings> _ =
                            ChangedSetting.of(GameSettings.SUBCLASS, "first-level=50", "last-level=60");
                    MockedStatic<ExperienceData> bridge = mockStatic(ExperienceData.class)) {
                bridge.when(ExperienceData::getInstance).thenReturn(table);
                final Subclass subClass = new Subclass(CLASS_ID, 1000L, 50, (byte) 55, 3);

                final byte actual = WorldLoopExtension.callInPass(() -> {
                    subClass.setLevel(level);
                    return subClass.getLevel();
                });

                assertThat(actual).isEqualTo(expected);
            }
        }
    }
}
