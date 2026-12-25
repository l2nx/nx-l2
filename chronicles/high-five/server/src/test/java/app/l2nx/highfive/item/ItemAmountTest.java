/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ItemAmountTest {
    @Test
    void of_shouldReadTheItemAndItsAmount() {
        assertThat(ItemAmount.of(" 13722x50")).isEqualTo(new ItemAmount(13_722, 50));
    }

    @ParameterizedTest
    @ValueSource(strings = {"13722", "13722,50", "x50", "-1x50"})
    void of_shouldRefuseWhatNamesNoAmount(String written) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ItemAmount.of(written))
                .withMessageContaining(written);
    }
}
