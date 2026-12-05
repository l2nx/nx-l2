/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record ExBrVipProductListReq() implements GameClientPacket {
    public static final ExBrVipProductListReq INSTANCE = new ExBrVipProductListReq();

    public static ExBrVipProductListReq decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_BR_VIP_PRODUCT_LIST_REQ.write(out);
    }
}
