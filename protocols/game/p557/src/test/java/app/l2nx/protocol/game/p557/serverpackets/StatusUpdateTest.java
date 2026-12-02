/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.c;
import static app.l2nx.codec.test.WireHex.d;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import java.util.Collections;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StatusUpdateTest {
    private static final String HEAD = d(0x10000001) + d(0x10000002) + c(1);

    @Test
    void read_shouldReadHpAsAnInt_whenEveryEntryIsFiveBytes() {
        final String body = HEAD + c(2) + c(0x09) + d(900) + c(0x0B) + d(400);

        assertThat(read(body, StatusUpdate::read).attributes())
                .containsExactly(
                        new StatusUpdate.Attribute(StatusUpdate.CUR_HP, 900),
                        new StatusUpdate.Attribute(StatusUpdate.CUR_MP, 400));
    }

    @Test
    void read_shouldFail_whenTheCountExceedsTheBody() {
        assertThatThrownBy(() -> read(HEAD + c(4) + c(0x0B) + d(400), StatusUpdate::read))
                .isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void constructor_shouldRefuse_whenTheAttributesOverflowTheCountByte() {
        final StatusUpdate.Attribute level = new StatusUpdate.Attribute(StatusUpdate.LEVEL, 1);

        assertThatThrownBy(() -> new StatusUpdate(1, 0, true, Collections.nCopies(256, level)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Nested
    class Attribute {
        @ParameterizedTest(name = "id {0}, value {1}")
        @CsvSource({"-1, 0", "256, 0", "1, 2147483648", "1, -2147483649"})
        void constructor_shouldRefuse_whenTheIdOrTheValueOverflowsItsWireField(int id, long value) {
            assertThatThrownBy(() -> new StatusUpdate.Attribute(id, value))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void constructor_shouldTakeALongValue_whenTheAttributeIsALongOne() {
            final StatusUpdate.Attribute actual = new StatusUpdate.Attribute(StatusUpdate.MAX_HP, 1L << 40);

            assertThat(actual.value()).isEqualTo(1L << 40);
        }
    }
}
