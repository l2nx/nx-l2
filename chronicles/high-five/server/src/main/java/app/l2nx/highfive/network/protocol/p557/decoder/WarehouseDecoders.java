/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.highfive.warehouse.command.DepositItems;
import app.l2nx.highfive.warehouse.command.WithdrawItems;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p557.wire.CWarehouseDepositList;
import app.l2nx.protocol.game.p557.wire.CWarehouseWithdrawList;
import app.l2nx.protocol.game.p557.wire.WarehouseItem;
import io.netty.buffer.ByteBuf;
import java.util.List;

public final class WarehouseDecoders {
    private WarehouseDecoders() {}

    public static Object deposit(ByteBuf frame, GameConnection connection) {
        return new DepositItems(items(CWarehouseDepositList.decode(frame).items()));
    }

    public static Object withdraw(ByteBuf frame, GameConnection connection) {
        return new WithdrawItems(items(CWarehouseWithdrawList.decode(frame).items()));
    }

    private static List<ItemAmount> items(List<WarehouseItem> sent) {
        if (sent.isEmpty() || (sent.size() > PlayerConfig.MAX_ITEM_IN_PACKET)) {
            throw new PacketDecodeException("A warehouse packet with " + sent.size() + " items");
        }
        return sent.stream()
                .map(item -> {
                    if ((item.objectId() < 1) || (item.count() < 1)) {
                        throw new PacketDecodeException("A warehouse packet with the item " + item);
                    }
                    return new ItemAmount(item.objectId(), item.count());
                })
                .toList();
    }
}
