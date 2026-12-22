/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * A line on the screen.
 *
 * @param position counted from one: upper left, upper middle, upper right, then the middle and the bottom
 * @param stringId of the client's NPC strings, {@link #NO_STRING} for a text of the server
 * @param texts the parameters of the string, or the one text
 */
@Builder(toBuilder = true)
public record SExShowScreenMessage(
        int position, boolean effect, int millis, boolean fade, int stringId, List<String> texts)
        implements WirePacket {
    public static final int NO_STRING = -1;

    private static final int NPC_LINE = 2;
    private static final int NO_SYSTEM_MESSAGE = -1;

    public SExShowScreenMessage {
        texts = List.copyOf(texts);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x039);
        out.writeIntLE(NPC_LINE);
        out.writeIntLE(NO_SYSTEM_MESSAGE);
        out.writeIntLE(position);
        // An ordinary size, and three numbers of unknown meaning.
        out.writeZero(4 * 4);
        out.writeIntLE(effect ? 1 : 0);
        out.writeIntLE(millis);
        out.writeIntLE(fade ? 1 : 0);
        out.writeIntLE(stringId);
        texts.forEach(text -> Wire.writeString(out, text));
    }
}
