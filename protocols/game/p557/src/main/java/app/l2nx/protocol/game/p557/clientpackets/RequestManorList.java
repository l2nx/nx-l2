/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record RequestManorList() implements GameClientPacket {
    public static final RequestManorList INSTANCE = new RequestManorList();

    public static RequestManorList decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_REQ_MANOR_LIST.write(out);
    }
}
