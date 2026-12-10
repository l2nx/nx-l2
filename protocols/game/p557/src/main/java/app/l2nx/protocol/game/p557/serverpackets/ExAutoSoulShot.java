/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * Turns the automatic use of a shot item on or off. Servers switch it on by themselves when a weapon is equipped, with
 * no {@code RequestAutoSoulShot} from the client.
 *
 * @param state 0 off, 1 on; servers also send 3 right before the 1 of an equipped weapon
 * @param type the shot slot as {@code RequestAutoSoulShot} names it
 */
@Builder(toBuilder = true)
public record ExAutoSoulShot(int itemId, int state, int type) implements GameServerPacket {
    public static ExAutoSoulShot read(ByteBuf body) {
        return Bodies.parse(
                "ExAutoSoulShot",
                body,
                in -> ExAutoSoulShot.builder()
                        .itemId(in.readIntLE())
                        .state(in.readIntLE())
                        .type(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        GameServerExOpcode.EX_AUTO_SOUL_SHOT.write(out);
        out.writeIntLE(itemId);
        out.writeIntLE(state);
        out.writeIntLE(type);
    }
}
