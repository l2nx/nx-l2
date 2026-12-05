/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

public record RequestExTeleportUI() implements GameClientPacket {
    public static final RequestExTeleportUI INSTANCE = new RequestExTeleportUI();

    public static RequestExTeleportUI decode(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_TELEPORT_UI.write(out);
    }
}
