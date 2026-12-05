/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record RequestAdenLabBossInfo(int bossId) implements GameClientPacket {
    public static RequestAdenLabBossInfo decode(ByteBuf body) {
        return Bodies.parse("RequestAdenLabBossInfo", body, in -> new RequestAdenLabBossInfo(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_ADENLAB_BOSS_INFO.write(out);
        out.writeIntLE(bossId);
    }
}
