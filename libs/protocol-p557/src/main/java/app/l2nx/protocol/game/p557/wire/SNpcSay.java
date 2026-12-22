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
 * @param npcId the template id; the wire carries it plus 1000000
 * @param text sent instead of the string when not {@code null}
 * @param parameters of the string
 */
@Builder(toBuilder = true)
public record SNpcSay(int speakerId, int channel, int npcId, int stringId, String text, List<String> parameters)
        implements WirePacket {
    private static final int NO_STRING = -1;
    private static final int NPC_ID_OFFSET = 1_000_000;

    public SNpcSay {
        parameters = (parameters == null) ? List.of() : List.copyOf(parameters);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x30);
        out.writeIntLE(speakerId);
        out.writeIntLE(channel);
        out.writeIntLE(NPC_ID_OFFSET + npcId);
        if (text != null) {
            out.writeIntLE(NO_STRING);
            Wire.writeString(out, text);
            return;
        }
        out.writeIntLE(stringId);
        for (String parameter : parameters) {
            Wire.writeString(out, parameter);
        }
    }
}
