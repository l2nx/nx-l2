/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** The characters a player may send items to. No frame of it was recorded. */
public record SPackageToList(List<Receiver> receivers) implements WirePacket {
    public SPackageToList {
        receivers = List.copyOf(receivers);
    }

    public record Receiver(int objectId, String name) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xC8);
        out.writeIntLE(receivers.size());
        for (Receiver receiver : receivers) {
            out.writeIntLE(receiver.objectId());
            Wire.writeString(out, receiver.name());
        }
    }
}
