/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.holders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.l2nx.highfive.mechanics.variables.AccountVariables;
import org.junit.jupiter.api.Test;

class ClientHardwareInfoHolderTest {
    @Test
    void constructor_shouldReadAStoredText() {
        final ClientHardwareInfoHolder actual = new ClientHardwareInfoHolder(stored("00-1A-2B-3C-4D-5E"));

        assertThat(actual.getMacAddress()).isEqualTo("00-1A-2B-3C-4D-5E");
        assertThat(actual.getVgaDriverVersion()).isEqualTo("Driver");
    }

    @Test
    void constructor_shouldRefuseAStoredText_whenItsMacAddressIsMoreThanOneWord() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ClientHardwareInfoHolder(stored("Victim CHARACTER BAN 0")));
    }

    private static String stored(String macAddress) {
        return String.join(
                AccountVariables.HWIDSLIT_VAR,
                macAddress,
                "2",
                "10",
                "0",
                "19045",
                "12",
                "0",
                "Processor",
                "3700",
                "6",
                "1",
                "16",
                "8",
                "8",
                "0",
                "4096",
                "1",
                "Card",
                "Driver");
    }
}
