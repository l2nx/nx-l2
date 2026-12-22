/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.test.GoldenBytes;
import app.l2nx.protocol.game.p267.ChatChannel;
import app.l2nx.protocol.game.p267.serverpackets.SSay2;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ChatMappersTest {
    private static final int HANDLE = 0x10000001;
    private static final ChatMessage SHOUT = ChatMessage.builder()
            .senderHandle(HANDLE)
            .type(ChatType.SHOUT)
            .senderName("A")
            .text("b")
            .build();
    private static final SSay2 SHOUT_PACKET = SSay2.builder()
            .senderId(HANDLE)
            .channel(ChatChannel.SHOUT)
            .senderName("A")
            .messageId(SSay2.NO_MESSAGE)
            .text("b")
            .parameters(List.of())
            .build();

    @Nested
    class ChatMessageMapping {
        @Test
        void map_shouldBeTheCreatureSayOfAPlayerLine() {
            assertThat(new ChatMessageMapper().map(SHOUT)).isEqualTo(SHOUT_PACKET);
        }

        @Test
        void map_shouldNameTheRecipientAfterAnArrow_whenTheLineIsAWhisperEcho() {
            final ChatMessage echo = SHOUT.toBuilder()
                    .type(ChatType.WHISPER)
                    .recipientName("Bob")
                    .build();

            assertThat(new ChatMessageMapper().map(echo))
                    .isEqualTo(SHOUT_PACKET.toBuilder()
                            .channel(ChatChannel.WHISPER)
                            .senderName("->Bob")
                            .build());
        }

        /** The bytes were captured from the legacy announcement. */
        @Test
        void map_shouldKeepTheLegacyBytes_whenTheServerSpeaksWithoutAName() {
            final SSay2 actual =
                    (SSay2) new ChatMessageMapper().map(ChatMessage.ofServer(ChatType.ANNOUNCEMENT, null, "Hi"));

            assertThat(GoldenBytes.written(actual::write)).isEqualTo("4a000000000a0000000000ffffffff480069000000");
        }

        @Test
        void serialize_shouldWriteTheRecordThroughTheAdapterTable() {
            final ByteBuf frame = new P267Mappers(List.of(new ChatMessageMapper()))
                    .serialize(SHOUT, null, UnpooledByteBufAllocator.DEFAULT)
                    .getFirst();
            try {
                final String actual = HexFormat.of()
                        .formatHex(ByteBufUtil.getBytes(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER));

                assertThat(actual).isEqualTo(GoldenBytes.written(SHOUT_PACKET::write));
            } finally {
                frame.release();
            }
        }
    }
}
