/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record RequestKeyMapping() implements GameClientPacket {
    public static final RequestKeyMapping INSTANCE = new RequestKeyMapping();

    public static RequestKeyMapping decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_LOAD_UI_SETTING.write(out);
    }
}
