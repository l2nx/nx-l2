/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class GameServerOpcodeTest {
    @Nested
    class Of {
        @ParameterizedTest
        @EnumSource(GameServerOpcode.class)
        void of_shouldFindEveryOpcode(GameServerOpcode opcode) {
            assertThat(GameServerOpcode.of(opcode.opcode())).isSameAs(opcode);
        }

        @ParameterizedTest
        @EnumSource(GameServerExOpcode.class)
        void of_shouldFindEveryExOpcode(GameServerExOpcode opcode) {
            assertThat(GameServerExOpcode.of(opcode.opcode())).isSameAs(opcode);
        }

        @Test
        void of_shouldBeNull_whenTheOpcodeIsNotARecord() {
            assertThat(GameServerOpcode.of(0x02)).isNull();
            assertThat(GameServerExOpcode.of(0x391)).isNull();
        }
    }
}
