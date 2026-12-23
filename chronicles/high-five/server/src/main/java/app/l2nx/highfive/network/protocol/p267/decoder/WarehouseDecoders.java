/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.highfive.warehouse.command.DepositItems;
import app.l2nx.highfive.warehouse.command.WithdrawItems;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class WarehouseDecoders {
    private static final int BYTES_PER_ITEM = 12;

    private WarehouseDecoders() {}

    public static Object deposit(ByteBuf frame, GameConnection connection) {
        return items("SendWareHouseDepositList", frame, DepositItems::new);
    }

    public static Object withdraw(ByteBuf frame, GameConnection connection) {
        return items("SendWareHouseWithDrawList", frame, WithdrawItems::new);
    }

    private static Object items(String packet, ByteBuf frame, Function<List<ItemAmount>, Object> command) {
        return Bodies.parse(packet, frame, in -> command.apply(items(packet, in)));
    }

    static List<ItemAmount> items(String packet, ByteBuf in) {
        final int size = in.readIntLE();
        if ((size <= 0)
                || (size > PlayerConfig.MAX_ITEM_IN_PACKET)
                || (((long) size * BYTES_PER_ITEM) != in.readableBytes())) {
            throw new PacketDecodeException(packet + " with " + size + " items");
        }
        final List<ItemAmount> items = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            final ItemAmount amount = new ItemAmount(in.readIntLE(), in.readLongLE());
            if ((amount.itemHandle() < 1) || (amount.count() < 1)) {
                throw new PacketDecodeException(packet + " with the item " + amount);
            }
            items.add(amount);
        }
        return items;
    }
}
