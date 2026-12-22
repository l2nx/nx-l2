/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Switches an effect that is part of the client's map. */
@Builder(toBuilder = true)
public record SEventTrigger(int emitter, boolean on) implements WirePacket {
    public static SEventTrigger read(ByteBuf body) {
        return Bodies.parse(
                "SEventTrigger",
                body,
                in -> builder().emitter(in.readIntLE()).on(in.readByte() != 0).build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xCF);
        out.writeIntLE(emitter);
        out.writeByte(on ? 1 : 0);
    }
}
