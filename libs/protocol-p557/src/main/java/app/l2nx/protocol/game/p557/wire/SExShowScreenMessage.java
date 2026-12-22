/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/**
 * A line in the upper middle of the screen.
 *
 * @param stringId of the client's NPC strings, {@link #NO_STRING} for a text of the server
 * @param texts the parameters of the string, or the one text
 */
public record SExShowScreenMessage(int millis, int stringId, List<String> texts) implements WirePacket {
    public static final int NO_STRING = -1;

    private static final int NPC_LINE = 2;
    private static final int NO_SYSTEM_MESSAGE = -1;
    private static final int TOP_CENTER = 2;

    public SExShowScreenMessage {
        texts = List.copyOf(texts);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x039);
        out.writeIntLE(NPC_LINE);
        out.writeIntLE(NO_SYSTEM_MESSAGE);
        out.writeIntLE(TOP_CENTER);
        // The size and effects of an ordinary line.
        out.writeZero(5 * 4);
        out.writeIntLE(millis);
        // It does not fade.
        out.writeZero(4);
        out.writeIntLE(stringId);
        texts.forEach(text -> Wire.writeString(out, text));
    }
}
