/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.block.BlockAction;
import app.l2nx.highfive.block.command.UseBlockList;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.wire.CBlockPacket;
import io.netty.buffer.ByteBuf;

public final class BlockDecoders {
    private BlockDecoders() {}

    public static Object block(ByteBuf frame, GameConnection connection) {
        final CBlockPacket packet = CBlockPacket.decode(frame);
        return switch (packet.action()) {
            case 0 -> new UseBlockList(BlockAction.BLOCK, packet.name());
            case 1 -> new UseBlockList(BlockAction.UNBLOCK, packet.name());
            case 2 -> new UseBlockList(BlockAction.SHOW, null);
            case 3 -> new UseBlockList(BlockAction.REFUSE_ALL, null);
            case 4 -> new UseBlockList(BlockAction.ACCEPT_ALL, null);
            default -> new UseBlockList(null, null);
        };
    }
}
