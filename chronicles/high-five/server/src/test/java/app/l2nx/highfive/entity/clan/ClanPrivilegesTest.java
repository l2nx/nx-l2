/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.clan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ClanPrivilegesTest {
    @ParameterizedTest
    @EnumSource(ClanAccess.class)
    void has_shouldAnswerByTheBitOfTheRight(ClanAccess access) {
        assertThat(ClanPrivileges.ALL.has(access)).isTrue();
        assertThat(ClanPrivileges.NONE.has(access)).isFalse();
        assertThat(new ClanPrivileges(access.getMask()).has(access)).isTrue();
        assertThat(new ClanPrivileges(~access.getMask()).has(access)).isFalse();
    }

    @ParameterizedTest(name = "{0} includes {1}: {2}")
    @CsvSource({
        "0b110, 0b010, true",
        "0b110, 0b110, true",
        "0b110, 0b1010, false",
        "0, 0b1, true",
        "0, 1073741824, true"
    })
    void includes_shouldCompareRightsOnly(String own, String other, boolean expected) {
        assertThat(new ClanPrivileges(mask(own)).includes(new ClanPrivileges(mask(other))))
                .isEqualTo(expected);
    }

    private static int mask(String text) {
        return text.startsWith("0b") ? Integer.parseInt(text.substring(2), 2) : Integer.parseInt(text);
    }
}
