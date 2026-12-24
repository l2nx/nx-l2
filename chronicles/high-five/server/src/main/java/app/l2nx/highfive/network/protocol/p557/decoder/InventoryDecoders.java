/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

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
import app.l2nx.protocol.game.p557.clientpackets.CUseItem;
import app.l2nx.protocol.game.p557.wire.CDestroyItem;
import app.l2nx.protocol.game.p557.wire.CDropItem;
import app.l2nx.protocol.game.p557.wire.CExAutoSoulshot;
import app.l2nx.protocol.game.p557.wire.CExRqItemLink;
import app.l2nx.protocol.game.p557.wire.CExSaveInventoryOrder;
import app.l2nx.protocol.game.p557.wire.CUnequipItem;
import io.netty.buffer.ByteBuf;

public final class InventoryDecoders {
    private InventoryDecoders() {}

    public static Object list(ByteBuf frame, GameConnection connection) {
        return new ShowInventory();
    }

    public static Object unequip(ByteBuf frame, GameConnection connection) {
        return new TakeOffItem(BodyPart.fromMask(CUnequipItem.decode(frame).bodyPart()));
    }

    public static Object drop(ByteBuf frame, GameConnection connection) {
        final CDropItem packet = CDropItem.decode(frame);
        return DropItem.builder()
                .itemHandle(packet.objectId())
                .count(packet.count())
                .x(packet.x())
                .y(packet.y())
                .z(packet.z())
                .build();
    }

    public static Object use(ByteBuf frame, GameConnection connection) {
        final CUseItem packet = CUseItem.decode(frame);
        return new UseItem(packet.objectId(), packet.ctrlPressed());
    }

    public static Object destroy(ByteBuf frame, GameConnection connection) {
        final CDestroyItem packet = CDestroyItem.decode(frame);
        return new DestroyItem(packet.objectId(), packet.count());
    }

    public static Object arrange(ByteBuf frame, GameConnection connection) {
        return new ArrangeInventory(CExSaveInventoryOrder.decode(frame).places().stream()
                .map(place -> new Place(place.objectId(), place.slot()))
                .toList());
    }

    public static Object linkedItem(ByteBuf frame, GameConnection connection) {
        return new ShowLinkedItem(CExRqItemLink.decode(frame).objectId());
    }

    public static Object autoSoulshot(ByteBuf frame, GameConnection connection) {
        final CExAutoSoulshot packet = CExAutoSoulshot.decode(frame);
        return new SwitchAutoShots(packet.itemId(), packet.active());
    }

    public static Object crystallize(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("CCrystallizeItem", frame, in -> new CrystallizeItem(in.readIntLE(), in.readLongLE()));
    }
}
