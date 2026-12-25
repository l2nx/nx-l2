/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class RatesTest {
    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, "xp=2");

    @AfterEach
    void forget() {
        ReflectionTestUtils.setField(Rates.class, "xp", null);
        rateSettings.close();
    }

    @Test
    void xp_shouldBeWhatAGameMasterHasSet_alsoAfterAReload() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(Rates.xp()).isEqualTo(2);
            Rates.setXp(5);
        });
        rateSettings.to("xp=3");

        assertThat(WorldLoopExtension.<Float>callInPass(Rates::xp)).isEqualTo(5);
    }

    @Test
    void karmaLost_shouldFollowTheRateOfExperienceInTheFile_unlessItHasItsOwn() {
        assertThat(GameSettings.RATES.get().karmaLost()).isEqualTo(2);

        rateSettings.to("xp=2", "karma-lost=0.5");
        assertThat(GameSettings.RATES.get().karmaLost()).isEqualTo(0.5f);
    }

    @Test
    void setXp_shouldRefuseWhatIsNoRate() {
        WorldLoopExtension.runInPass(() -> {
            assertThatIllegalArgumentException().isThrownBy(() -> Rates.setXp(-1));
            assertThatIllegalArgumentException().isThrownBy(() -> Rates.setXp(Float.NaN));
        });
    }
}
