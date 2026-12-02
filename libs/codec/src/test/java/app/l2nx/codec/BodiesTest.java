/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BodiesTest {
    @Nested
    class Parse {
        @Test
        void parse_shouldFailAsMalformed_whenTheReaderRunsPastTheBody() {
            final ByteBuf body = Unpooled.buffer().writeShortLE(1);

            assertThatThrownBy(() -> Bodies.parse("Say2", body, ByteBuf::readIntLE))
                    .isInstanceOf(PacketDecodeException.class)
                    .hasMessage("Say2 read past the end of its frame")
                    .hasCauseInstanceOf(IndexOutOfBoundsException.class);
            body.release();
        }
    }

    @Nested
    class Count {
        @Test
        void count_shouldReturnTheCount_whenTheBodyHoldsIt() {
            final ByteBuf body = Unpooled.buffer().writeZero(4);

            assertThat(Bodies.count(2, body, 2)).isEqualTo(2);
            body.release();
        }

        @ParameterizedTest
        @ValueSource(ints = {-1, 3})
        void count_shouldFail_whenTheBodyCannotHoldIt(int count) {
            final ByteBuf body = Unpooled.buffer().writeZero(5);

            assertThatThrownBy(() -> Bodies.count(count, body, 2)).isInstanceOf(PacketDecodeException.class);
            body.release();
        }
    }
}
