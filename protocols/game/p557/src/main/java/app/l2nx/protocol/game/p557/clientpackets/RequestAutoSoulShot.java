/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record RequestAutoSoulShot(int itemId, boolean enable, int type) implements GameClientPacket {
    public static RequestAutoSoulShot decode(ByteBuf body) {
        return Bodies.parse(
                "RequestAutoSoulShot",
                body,
                in -> RequestAutoSoulShot.builder()
                        .itemId(in.readIntLE())
                        .enable(in.readIntLE() != 0)
                        .type(in.readIntLE())
                        .build());
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_AUTO_SOULSHOT.write(out);
        out.writeIntLE(itemId);
        out.writeIntLE(enable ? 1 : 0);
        out.writeIntLE(type);
    }
}
