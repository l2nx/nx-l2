/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class GapShareTest {
    @ParameterizedTest(name = "{0} levels below: {1}")
    @CsvSource({"9, false", "10, true", "14, true", "15, false"})
    void covers_shouldHoldBothEnds(int levels, boolean expected) {
        assertThat(GapShare.of("10-14 30%").covers(levels)).isEqualTo(expected);
    }

    @Test
    void of_shouldReadTheLevelsAndTheShare() {
        assertThat(GapShare.of(" 10-14 30% ")).isEqualTo(new GapShare(10, 14, 30));
    }

    @ParameterizedTest
    @ValueSource(strings = {"10 30%", "10-14 30", "14-10 30%", ""})
    void of_shouldRefuseWhatIsNoShare(String written) {
        assertThatThrownBy(() -> GapShare.of(written)).isInstanceOf(IllegalArgumentException.class);
    }
}
