/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.enchant.command.CancelEnchant;
import app.l2nx.highfive.enchant.command.EnchantAttribute;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantScroll;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.enchant.command.RemoveAttribute;
import app.l2nx.highfive.enchant.command.TakeEnchantSupportOut;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.clientpackets.CExChooseInventoryAttributeItem;
import app.l2nx.protocol.game.p557.clientpackets.CExTryToPutEnchantSupportItem;
import app.l2nx.protocol.game.p557.clientpackets.CExTryToPutEnchantTargetItem;
import app.l2nx.protocol.game.p557.clientpackets.CRequestEnchantItem;
import app.l2nx.protocol.game.p557.wire.CExAddEnchantScrollItem;
import app.l2nx.protocol.game.p557.wire.CExRequestBaseAttributeCancel;
import io.netty.buffer.ByteBuf;

public final class EnchantDecoders {
    private EnchantDecoders() {}

    public static Object putItem(ByteBuf frame, GameConnection connection) {
        return new PutEnchantItem(CExTryToPutEnchantTargetItem.decode(frame).objectId());
    }

    public static Object putSupport(ByteBuf frame, GameConnection connection) {
        final CExTryToPutEnchantSupportItem packet = CExTryToPutEnchantSupportItem.decode(frame);
        return new PutEnchantSupport(packet.supportObjectId(), packet.objectId());
    }

    public static Object putScroll(ByteBuf frame, GameConnection connection) {
        return new PutEnchantScroll(CExAddEnchantScrollItem.decode(frame).scrollObjectId());
    }

    public static Object takeSupportOut(ByteBuf frame, GameConnection connection) {
        return new TakeEnchantSupportOut();
    }

    public static Object enchant(ByteBuf frame, GameConnection connection) {
        return EnchantItem.builder()
                .itemHandle(CRequestEnchantItem.decode(frame).objectId())
                .windowStays(true)
                .build();
    }

    public static Object cancel(ByteBuf frame, GameConnection connection) {
        return new CancelEnchant();
    }

    public static Object attribute(ByteBuf frame, GameConnection connection) {
        final CExChooseInventoryAttributeItem packet = CExChooseInventoryAttributeItem.decode(frame);
        return new EnchantAttribute(packet.objectId(), packet.count());
    }

    public static Object removeAttribute(ByteBuf frame, GameConnection connection) {
        final CExRequestBaseAttributeCancel packet = CExRequestBaseAttributeCancel.decode(frame);
        return new RemoveAttribute(packet.objectId(), (byte) packet.attribute());
    }
}
