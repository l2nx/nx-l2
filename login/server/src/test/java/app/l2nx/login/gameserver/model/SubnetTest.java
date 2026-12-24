/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.gameserver.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.net.InetAddress;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SubnetTest {
    @ParameterizedTest(name = "{0} holds {1}: {2}")
    @CsvSource({
        "10.0.0.0/8, 10.255.255.255, true",
        "10.0.0.0/8, 11.0.0.0, false",
        "10.0.0.0/8, 9.255.255.255, false",
        "10.1.2.3/8, 10.9.9.9, true",
        "203.0.113.128/25, 203.0.113.127, false",
        "203.0.113.128/25, 203.0.113.128, true",
        "203.0.113.7, 203.0.113.7, true",
        "203.0.113.7, 203.0.113.6, false",
        "0.0.0.0/0, 255.255.255.255, true",
        "0.0.0.0/0, 2001:db8::1, false",
        "10.0.0.0/8, ::ffff:10.1.2.3, true",
        "2001:db8:aa::/47, 2001:db8:ab:ffff:ffff:ffff:ffff:ffff, true",
        "2001:db8:aa::/47, 2001:db8:ac::, false",
        "2001:db8::1, 2001:db8::1, true",
        "2001:db8::1, 2001:db8::2, false",
        "2000::/3, fe80::1, false",
        "2001:db8::/32, ffff:ffff::1, false",
        "::/0, fe80::1, true",
        "::/0, 203.0.113.7, false",
    })
    void contains_shouldHoldTheAddressesOfThePrefixOnly(String subnet, String address, boolean expected) {
        final boolean actual = new Subnet(subnet).contains(InetAddress.ofLiteral(address));

        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost/8", "10.0.0.0/33", "10.0.0.0/-1", "2001:db8::/129", "10.0.0.0/a", "/8"})
    void subnet_shouldRefuseWhatIsNoPrefix(String input) {
        assertThatIllegalArgumentException().isThrownBy(() -> new Subnet(input));
    }
}
