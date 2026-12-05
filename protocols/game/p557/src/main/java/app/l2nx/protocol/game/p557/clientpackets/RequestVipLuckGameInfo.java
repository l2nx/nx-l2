/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record RequestVipLuckGameInfo() implements GameClientPacket {
    public static final RequestVipLuckGameInfo INSTANCE = new RequestVipLuckGameInfo();

    public static RequestVipLuckGameInfo decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_REQUEST_LUCKY_GAME_INFO.write(out);
    }
}
