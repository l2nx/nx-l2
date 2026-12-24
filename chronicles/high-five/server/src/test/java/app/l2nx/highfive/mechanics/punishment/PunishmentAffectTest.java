/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.punishment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PunishmentAffectTest {
    @Nested
    class KeyOf {

        @Test
        void keyOf_shouldKeepAccountId_whenAffectIsAccount() {
            final UUID expected = UUID.randomUUID();

            final Object actual = PunishmentAffect.ACCOUNT.keyOf(expected);

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void keyOf_shouldParseAccountId_whenAccountIdIsText() {
            final UUID expected = UUID.randomUUID();

            final Object actual = PunishmentAffect.ACCOUNT.keyOf(expected.toString());

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void keyOf_shouldReject_whenAccountKeyIsAccountName() {
            assertThatThrownBy(() -> PunishmentAffect.ACCOUNT.keyOf("someLogin"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void keyOf_shouldParseObjectId_whenCharacterKeyIsText() {
            final Object actual = PunishmentAffect.CHARACTER.keyOf("268435457");

            assertThat(actual).isEqualTo(268435457);
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(names = {"IP", "HWID"})
        void keyOf_shouldKeepText_whenAffectIsAddress(PunishmentAffect affect) {
            final Object actual = affect.keyOf("10.0.0.1");

            assertThat(actual).isEqualTo("10.0.0.1");
        }

        @Test
        void keyOf_shouldKeyAnIpv6AddressByItsSlash64_whenAffectIsIp() {
            final Object banned = PunishmentAffect.IP.keyOf("2001:db8::1");

            assertThat(PunishmentAffect.IP.keyOf("2001:DB8:0:0::2")).isEqualTo(banned);
            assertThat(PunishmentAffect.IP.keyOf("2001:db8:0:1::1")).isNotEqualTo(banned);
        }
    }
}
