/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.test.XorTestCipher;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class FramesTest {
    @Nested
    class Write {
        @ParameterizedTest
        @MethodSource("app.l2nx.codec.test.TestAllocators#all")
        void write_shouldLeaveHeaderRoomAndWriteThePayload(ByteBufAllocator alloc) {
            final ByteBuf actual = Frames.write(alloc, 1, frame -> {
                frame.writeByte(0x2E);
                return true;
            });

            assertThat(ByteBufUtil.getBytes(actual)).containsExactly(0, 0, 0x2E);
            actual.release();
        }

        @ParameterizedTest
        @MethodSource("app.l2nx.codec.test.TestAllocators#all")
        void write_shouldReleaseTheFrame_andReturnNull_whenThereIsNothingToSend(ByteBufAllocator alloc) {
            final ByteBuf[] written = new ByteBuf[1];

            final ByteBuf actual = Frames.write(alloc, 1, frame -> {
                written[0] = frame;
                return false;
            });

            assertThat(actual).isNull();
            assertThat(written[0].refCnt()).isZero();
        }

        @ParameterizedTest
        @MethodSource("app.l2nx.codec.test.TestAllocators#all")
        void write_shouldReleaseTheFrame_andRethrow_whenThePayloadThrows(ByteBufAllocator alloc) {
            final ByteBuf[] written = new ByteBuf[1];
            final IllegalStateException failure = new IllegalStateException("payload");

            assertThatThrownBy(() -> Frames.write(alloc, 1, frame -> {
                        written[0] = frame;
                        throw failure;
                    }))
                    .isSameAs(failure);
            assertThat(written[0].refCnt()).isZero();
        }
    }

    @Nested
    class Seal {
        @ParameterizedTest
        @MethodSource("app.l2nx.codec.test.TestAllocators#all")
        void seal_shouldEncryptThePayloadInPlaceAndWriteTheLength(ByteBufAllocator alloc) {
            final ByteBuf frame =
                    Frames.allocate(alloc, 3).writeByte(0x01).writeByte(0x02).writeByte(0x03);

            Frames.seal(frame, new XorTestCipher(8));

            assertThat(ByteBufUtil.getBytes(frame))
                    .containsExactly(10, 0, 0x01 ^ 0x5A, 0x02 ^ 0x5A, 0x03 ^ 0x5A, 0x5A, 0x5A, 0x5A, 0x5A, 0x5A);
            frame.release();
        }

        @Test
        void seal_shouldRefuseAndLeaveTheFrame_whenPaddingPushesItPastTheLengthField() {
            final int payload = Frames.MAX_LENGTH - Frames.HEADER;
            final ByteBuf frame =
                    Frames.allocate(UnpooledByteBufAllocator.DEFAULT, payload).writeZero(payload);

            assertThatThrownBy(() -> Frames.seal(frame, new XorTestCipher(8)))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThat(frame.readableBytes()).isEqualTo(Frames.MAX_LENGTH);
            assertThat(frame.getShortLE(0)).isZero();
            frame.release();
        }

        @Test
        void seal_shouldRefuse_whenFrameHasNoHeaderRoom() {
            final ByteBuf frame = UnpooledByteBufAllocator.DEFAULT.buffer(1).writeByte(1);

            assertThatThrownBy(() -> Frames.seal(frame, FrameCipher.NONE)).isInstanceOf(IllegalArgumentException.class);
            frame.release();
        }
    }

    @Nested
    class Share {
        @ParameterizedTest
        @MethodSource("app.l2nx.codec.test.TestAllocators#all")
        void share_shouldAddAHolderOfTheSameContent(ByteBufAllocator alloc) {
            final ByteBuf original = Frames.allocate(alloc, 1).writeByte(0x11);

            final ByteBuf shared = Frames.share(original);

            assertThat(Frames.isShared(shared)).isTrue();
            assertThat(Frames.isShared(original)).isTrue();
            shared.release();
            assertThat(Frames.isShared(original)).isFalse();
            original.release();
        }
    }
}
