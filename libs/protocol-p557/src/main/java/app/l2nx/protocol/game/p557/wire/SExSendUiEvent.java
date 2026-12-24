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
 * A clock on the screen.
 *
 * @param from in seconds, as {@code to}
 * @param stringId above the clock, {@link #NO_STRING} for a text of the server
 * @param texts parameters of the string, or the text of the server
 */
@Builder(toBuilder = true)
public record SExSendUiEvent(
        int objectId, boolean gone, boolean countsUp, int from, int to, int stringId, List<String> texts)
        implements WirePacket {
    public static final int NO_STRING = -1;

    public SExSendUiEvent {
        texts = List.copyOf(texts);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x08F);
        out.writeIntLE(objectId);
        out.writeIntLE(gone ? 1 : 0);
        out.writeIntLE(0);
        out.writeIntLE(0);
        Wire.writeString(out, countsUp ? "1" : "0");
        Wire.writeString(out, String.valueOf(from / 60));
        Wire.writeString(out, String.valueOf(from % 60));
        Wire.writeString(out, String.valueOf(to / 60));
        Wire.writeString(out, String.valueOf(to % 60));
        out.writeIntLE(stringId);
        texts.forEach(text -> Wire.writeString(out, text));
    }
}
