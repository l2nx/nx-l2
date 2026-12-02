/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class GameClientOpcodeTest {
    @Nested
    class Of {
        @ParameterizedTest
        @EnumSource(GameClientOpcode.class)
        void of_shouldFindEveryOpcode(GameClientOpcode opcode) {
            assertThat(GameClientOpcode.of(opcode.opcode())).isSameAs(opcode);
        }

        @ParameterizedTest
        @EnumSource(GameClientExOpcode.class)
        void of_shouldFindEveryExOpcode(GameClientExOpcode opcode) {
            assertThat(GameClientExOpcode.of(opcode.opcode())).isSameAs(opcode);
        }

        @Test
        void of_shouldBeNull_whenTheOpcodeIsNotARecord() {
            assertThat(GameClientOpcode.of(0x01)).isNull();
            assertThat(GameClientExOpcode.of(0x178)).isNull();
        }
    }
}
