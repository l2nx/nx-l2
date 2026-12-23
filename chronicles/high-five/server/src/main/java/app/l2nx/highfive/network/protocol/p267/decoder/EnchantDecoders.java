/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.enchant.SkillEnchantKind;
import app.l2nx.highfive.enchant.command.CancelEnchant;
import app.l2nx.highfive.enchant.command.EnchantAttribute;
import app.l2nx.highfive.enchant.command.EnchantItem;
import app.l2nx.highfive.enchant.command.EnchantSkill;
import app.l2nx.highfive.enchant.command.PutEnchantItem;
import app.l2nx.highfive.enchant.command.PutEnchantSupport;
import app.l2nx.highfive.enchant.command.RemoveAttribute;
import app.l2nx.highfive.enchant.command.ShowSkillEnchantPrice;
import app.l2nx.highfive.enchant.command.ShowSkillEnchants;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.InboundDecoder;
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
        return Bodies.parse(
                "RequestEnchantItem",
                frame,
                in -> EnchantItem.builder()
                        .itemHandle(in.readIntLE())
                        .afterABar(true)
                        .build());
    }

    public static Object cancel(ByteBuf frame, GameConnection connection) {
        return new CancelEnchant();
    }

    public static Object attribute(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExEnchantItemAttribute", frame, in -> new EnchantAttribute(in.readIntLE(), 1));
    }

    public static Object removeAttribute(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExRemoveItemAttribute",
                frame,
                in -> new RemoveAttribute(in.readIntLE(), (byte) in.readIntLE()));
    }

    public static Object skillEnchants(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExEnchantSkillInfo", frame, in -> new ShowSkillEnchants(in.readIntLE(), in.readIntLE()));
    }

    public static Object skillEnchantPrice(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExEnchantSkillInfoDetail",
                frame,
                in -> new ShowSkillEnchantPrice(SkillEnchantKind.of(in.readIntLE()), in.readIntLE(), in.readIntLE()));
    }

    /** High Five has an opcode for each kind. */
    public static InboundDecoder enchantSkill(SkillEnchantKind kind) {
        return (frame, _) -> Bodies.parse(
                "RequestExEnchantSkill " + kind, frame, in -> new EnchantSkill(kind, in.readIntLE(), in.readIntLE()));
    }
}
