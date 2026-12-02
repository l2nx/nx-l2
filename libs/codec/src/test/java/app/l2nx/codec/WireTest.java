/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WireTest {
    @Nested
    class WriteString {
        @Test
        void writeString_shouldWriteUtf16LeWithTerminator() {
            final ByteBuf buf = Unpooled.buffer();
            Wire.writeString(buf, "Ab");

            assertThat(ByteBufUtil.getBytes(buf)).containsExactly('A', 0, 'b', 0, 0, 0);
            assertThat(Wire.readString(buf)).isEqualTo("Ab");
            buf.release();
        }

        @Test
        void writeString_shouldWriteOnlyTerminator_whenNull() {
            final ByteBuf buf = Unpooled.buffer();
            Wire.writeString(buf, null);

            assertThat(ByteBufUtil.getBytes(buf)).containsExactly(0, 0);
            buf.release();
        }
    }

    @Nested
    class ReadString {
        @Test
        void readString_shouldFail_whenTerminatorIsMissing() {
            final ByteBuf buf = Unpooled.buffer().writeShortLE('x');

            assertThatThrownBy(() -> Wire.readString(buf)).isInstanceOf(PacketDecodeException.class);
            buf.release();
        }

        @Test
        void readString_shouldFail_whenLongerThanBound() {
            final ByteBuf buf = Unpooled.buffer();
            Wire.writeString(buf, "abcd");

            assertThatThrownBy(() -> Wire.readString(buf, 3)).isInstanceOf(PacketDecodeException.class);
            buf.release();
        }
    }

    @Nested
    class SizedString {
        @Test
        void writeSizedString_shouldWriteTheUnitCountAndNoTerminator() {
            final ByteBuf buf = Unpooled.buffer();
            Wire.writeSizedString(buf, "Ab");

            assertThat(ByteBufUtil.getBytes(buf)).containsExactly(2, 0, 'A', 0, 'b', 0);
            assertThat(Wire.readSizedString(buf, 2)).isEqualTo("Ab");
            assertThat(buf.isReadable()).isFalse();
            buf.release();
        }

        @Test
        void readSizedString_shouldFail_whenTheCountExceedsTheBody() {
            final ByteBuf buf = Unpooled.buffer().writeShortLE(2).writeShortLE('A');

            assertThatThrownBy(() -> Wire.readSizedString(buf, 2))
                    .isInstanceOf(PacketDecodeException.class)
                    .hasMessage("String of 2 characters runs past the frame");
            buf.release();
        }

        @Test
        void readSizedString_shouldFail_whenLongerThanBound() {
            final ByteBuf buf = Unpooled.buffer();
            Wire.writeSizedString(buf, "abcd");

            assertThatThrownBy(() -> Wire.readSizedString(buf, 3)).isInstanceOf(PacketDecodeException.class);
            buf.release();
        }

        @Test
        void writeSizedString_shouldRefuse_whenTheTextOverflowsTheUnitCount() {
            final ByteBuf buf = Unpooled.buffer();

            assertThatThrownBy(() -> Wire.writeSizedString(buf, "a".repeat(0x10000)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(buf.isReadable()).isFalse();
            buf.release();
        }
    }
}
