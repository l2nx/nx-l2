/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.item.enums.AttributeStoneType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ATTRIBUTE")
class AttributeChancesTest {
    private final ChangedSetting<AttributeSettings> settings = ChangedSetting.of(
            GameSettings.ATTRIBUTE, "chance.stone=41", "chance.crystal=31", "chance.jewel=21", "chance.energy=11");

    @AfterEach
    void restore() {
        settings.close();
        ((Map<?, ?>) ReflectionTestUtils.getField(AttributeChances.class, "SET_IN_PLAY")).clear();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"STONE, 41", "ROUGH_ORE, 41", "CRYSTAL, 31", "JEWEL, 21", "ENERGY, 11"})
    void of_shouldBeThatOfTheSettings(AttributeStoneType stone, double expected) {
        assertThat(chanceOf(stone)).isEqualTo(expected);
    }

    @Test
    void of_shouldStayWhatAGameMasterHasSet_whenTheSettingsChange() {
        WorldLoopExtension.runInPass(() -> AttributeChances.set(AttributeStoneType.STONE, 75));

        settings.to("chance.stone=5", "chance.crystal=6");

        assertThat(chanceOf(AttributeStoneType.STONE)).isEqualTo(75);
        assertThat(chanceOf(AttributeStoneType.ROUGH_ORE)).isEqualTo(75);
        assertThat(chanceOf(AttributeStoneType.CRYSTAL)).isEqualTo(6);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1, 100.5, Double.NaN})
    void set_shouldRefuseWhatIsNoPercentage(double chance) {
        WorldLoopExtension.runInPass(() -> assertThatIllegalArgumentException()
                .isThrownBy(() -> AttributeChances.set(AttributeStoneType.STONE, chance)));

        assertThat(chanceOf(AttributeStoneType.STONE)).isEqualTo(41);
    }

    private static double chanceOf(AttributeStoneType stone) {
        return WorldLoopExtension.callInPass(() -> AttributeChances.of(stone));
    }
}
