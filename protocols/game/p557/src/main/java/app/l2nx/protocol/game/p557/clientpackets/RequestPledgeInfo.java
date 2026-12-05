/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record RequestPledgeInfo(int clanId) implements GameClientPacket {
    public static RequestPledgeInfo decode(ByteBuf body) {
        return Bodies.parse("RequestPledgeInfo", body, in -> new RequestPledgeInfo(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.PLEDGE_INFO.opcode());
        out.writeIntLE(clanId);
    }
}
