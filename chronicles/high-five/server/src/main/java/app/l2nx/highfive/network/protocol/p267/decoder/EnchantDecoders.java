/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.enchant.command.CancelEnchant;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class EnchantDecoders {
    private EnchantDecoders() {}

    public static Object putItem(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExTryToPutEnchantTargetItem", frame, in -> new PutEnchantItem(in.readIntLE()));
    }

    public static Object putSupport(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExTryToPutEnchantSupportItem",
                frame,
                in -> new PutEnchantSupport(in.readIntLE(), in.readIntLE()));
    }

    public static Object enchant(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestEnchantItem", frame, in -> new EnchantItem(in.readIntLE(), true));
    }

    public static Object cancel(ByteBuf frame, GameConnection connection) {
        return new CancelEnchant();
    }
}
