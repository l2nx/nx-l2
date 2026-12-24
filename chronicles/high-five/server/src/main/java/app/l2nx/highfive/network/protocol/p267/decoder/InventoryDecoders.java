/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.inventory.command.ArrangeInventory;
import app.l2nx.highfive.inventory.command.ArrangeInventory.Place;
import app.l2nx.highfive.inventory.command.CrystallizeItem;
import app.l2nx.highfive.inventory.command.DestroyItem;
import app.l2nx.highfive.inventory.command.DropItem;
import app.l2nx.highfive.inventory.command.ShowInventory;
import app.l2nx.highfive.inventory.command.ShowLinkedItem;
import app.l2nx.highfive.inventory.command.SwitchAutoShots;
import app.l2nx.highfive.inventory.command.TakeOffItem;
import app.l2nx.highfive.inventory.command.UseItem;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;

public final class InventoryDecoders {
    private static final int PLACE_BYTES = 2 * Integer.BYTES;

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

    public static Object arrange(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestSaveInventoryOrder", frame, in -> {
            final int count = Bodies.count(in.readIntLE(), in, PLACE_BYTES);
            final List<Place> places = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                places.add(new Place(in.readIntLE(), in.readIntLE()));
            }
            return new ArrangeInventory(places);
        });
    }

    public static Object linkedItem(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExRqItemLink", frame, in -> new ShowLinkedItem(in.readIntLE()));
    }

    public static Object autoSoulShot(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestAutoSoulShot", frame, in -> new SwitchAutoShots(in.readIntLE(), in.readIntLE() != 0));
    }

    public static Object crystallize(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestCrystallizeItem", frame, in -> new CrystallizeItem(in.readIntLE(), in.readLongLE()));
    }
}
