/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/**
 * Esc: the client cancels a running cast and, when {@code targetLost}, drops its target as well. The name keeps the
 * misspelling of the client's packet.
 */
public record RequestTargetCanceld(boolean targetLost) implements GameClientPacket {
    public static RequestTargetCanceld decode(ByteBuf body) {
        return Bodies.parse(
                "RequestTargetCanceld", body, in -> new RequestTargetCanceld(in.readUnsignedShortLE() != 0));
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.TARGET_UNSELECTED.opcode());
        out.writeShortLE(targetLost ? 1 : 0);
    }
}
