/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.s;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Frames captured from an Essence 557 server, a character name replaced by "Alice". */
class SystemMessageTest {
    @ParameterizedTest(name = "{0}")
    @MethodSource("captured")
    void read_shouldTakeTheId_whateverParametersFollow(String frame, String captured, int id) {
        final SystemMessage actual = read(captured.substring(2), SystemMessage::read);

        assertThat(actual).isEqualTo(new SystemMessage(id));
    }

    @Test
    void constructor_shouldRefuseAnIdOutsideTheWireShort() {
        assertThatIllegalArgumentException().isThrownBy(() -> new SystemMessage(-1));
        assertThatIllegalArgumentException().isThrownBy(() -> new SystemMessage(0x10000));
    }

    static Stream<Arguments> captured() {
        return Stream.of(
                Arguments.of("no parameters", "622c0900", 2348),
                Arguments.of("long", "62340001060600000000000000", 52),
                Arguments.of("skill", "626e00010450cb000001000000", 110),
                Arguments.of("item and int", "621d000203d70b000001c8000000", 29),
                Arguments.of("npc and player name", "62d8080202bd9b0f000c" + s("Alice"), 2264));
    }
}
