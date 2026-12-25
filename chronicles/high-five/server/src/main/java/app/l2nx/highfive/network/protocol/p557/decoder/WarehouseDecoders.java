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
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.config.GameSettings;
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

    static List<ItemAmount> items(List<WarehouseItem> sent) {
        if (sent.isEmpty()
                || (sent.size() > GameSettings.INVENTORY.get().slots().most())) {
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
