/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.inventory.command.DestroyItem;
import app.l2nx.highfive.inventory.command.DropItem;
import app.l2nx.highfive.inventory.command.ShowInventory;
import app.l2nx.highfive.inventory.command.SwitchAutoShots;
import app.l2nx.highfive.inventory.command.TakeOffItem;
import app.l2nx.highfive.inventory.command.UseItem;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class InventoryDecoders {
    private InventoryDecoders() {}

    public static Object list(ByteBuf frame, GameConnection connection) {
        return new ShowInventory();
    }

    public static Object unequip(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestUnEquipItem", frame, in -> new TakeOffItem(BodyPart.fromMask(in.readIntLE())));
    }

    public static Object drop(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestDropItem",
                frame,
                in -> DropItem.builder()
                        .itemHandle(in.readIntLE())
                        .count(in.readLongLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .build());
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("UseItem", frame, in -> new UseItem(in.readIntLE(), in.readIntLE() != 0));
    }

    public static Object destroy(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestDestroyItem", frame, in -> new DestroyItem(in.readIntLE(), in.readLongLE()));
    }

    public static Object autoSoulShot(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestAutoSoulShot", frame, in -> new SwitchAutoShots(in.readIntLE(), in.readIntLE() != 0));
    }
}
