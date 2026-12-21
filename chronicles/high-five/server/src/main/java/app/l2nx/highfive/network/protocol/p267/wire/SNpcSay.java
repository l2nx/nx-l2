/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p267.ChatChannel;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/** Free text for {@link #NO_STRING}, else an NPC string with its parameters up to the end of the packet. */
@Builder(toBuilder = true)
public record SNpcSay(int speakerId, ChatChannel channel, int npcId, int stringId, String text, List<String> parameters)
        implements WirePacket {
    public static final int NO_STRING = -1;

    public SNpcSay {
        parameters = (parameters == null) ? List.of() : List.copyOf(parameters);
    }

    public static SNpcSay read(ByteBuf body) {
        return Bodies.parse("SNpcSay", body, in -> {
            final int speakerId = in.readIntLE();
            final int code = in.readIntLE();
            final ChatChannel channel = ChatChannel.of(code);
            if (channel == null) {
                throw new PacketDecodeException("Unknown SNpcSay channel " + code);
            }
            final SNpcSayBuilder packet =
                    SNpcSay.builder().speakerId(speakerId).channel(channel).npcId(in.readIntLE());
            final int stringId = in.readIntLE();
            packet.stringId(stringId);
            if (stringId == NO_STRING) {
                return packet.text(Wire.readString(in)).build();
            }
            final List<String> parameters = new ArrayList<>();
            while (in.isReadable()) {
                parameters.add(Wire.readString(in));
            }
            return packet.parameters(parameters).build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x30);
        out.writeIntLE(speakerId);
        out.writeIntLE(channel.code());
        out.writeIntLE(npcId);
        out.writeIntLE(stringId);
        if (stringId == NO_STRING) {
            Wire.writeString(out, text);
            return;
        }
        for (String parameter : parameters) {
            Wire.writeString(out, parameter);
        }
    }
}
