/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.config.GameSettings;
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
                || (size > GameSettings.INVENTORY.get().slots().most())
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
