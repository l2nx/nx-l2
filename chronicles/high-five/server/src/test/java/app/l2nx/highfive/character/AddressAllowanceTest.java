/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AddressAllowanceTest {
    @ParameterizedTest
    @CsvSource({"203.0.113.7, 203.0.113.7, 0", "203.0.113.7+2, 203.0.113.7, 2", "::1+3, 0:0:0:0:0:0:0:1, 3"})
    void of_shouldReadAnAddress_withOrWithoutANumber(String written, String address, int more) {
        assertThat(AddressAllowance.of(written)).isEqualTo(new AddressAllowance(address, more));
    }

    /** {@code invalid} is reserved, no DNS knows it. */
    @Test
    void of_shouldNotFail_whenTheNameIsNotKnown() {
        assertThat(AddressAllowance.of("nobody.invalid+2")).isEqualTo(new AddressAllowance("nobody.invalid", 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"203.0.113.7+0", "203.0.113.7+many", "+2"})
    void of_shouldRefuseWhatIsNoAllowance(String written) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> AddressAllowance.of(written))
                .withMessageContaining(written);
    }
}
