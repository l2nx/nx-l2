/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/** @param target the receiver of a whisper, {@code null} on any other channel */
@Builder(toBuilder = true)
public record CSay2(String text, int channel, String target) implements WirePacket {
    public static final int OPCODE = 0x49;
    public static final int WHISPER = 2;

    // Longer than any line a player may say; the server refuses by its own limit.
    private static final int MAX_TEXT = 4_096;
    private static final int MAX_TARGET = 64;

    public CSay2 {
        Objects.requireNonNull(text, "text");
        OptionalText.requireNotEmpty(target, "target");
    }

    public static CSay2 decode(ByteBuf body) {
        return Bodies.parse("CSay2", body, in -> {
            final String text = Wire.readString(in, MAX_TEXT);
            final int channel = in.readIntLE();
            in.skipBytes(1);
            return builder()
                    .text(text)
                    .channel(channel)
                    .target(channel == WHISPER ? OptionalText.read(in, MAX_TARGET) : null)
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, text);
        out.writeIntLE(channel);
        out.writeByte(0);
        if (channel == WHISPER) {
            Wire.writeString(out, target);
        }
    }
}
