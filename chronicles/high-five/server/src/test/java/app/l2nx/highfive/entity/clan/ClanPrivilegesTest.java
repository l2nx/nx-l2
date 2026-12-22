/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.clan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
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
}
