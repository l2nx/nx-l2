/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.augmentation.command.PlaceGemstones;
import app.l2nx.highfive.augmentation.command.PlaceItemForRemoval;
import app.l2nx.highfive.augmentation.command.PlaceItemToAugment;
import app.l2nx.highfive.augmentation.command.PlaceLifeStone;
import app.l2nx.highfive.augmentation.command.RemoveAugmentation;
import app.l2nx.highfive.augmentation.command.RollAugmentation;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class AugmentationDecoders {
    private AugmentationDecoders() {}

    public static Object placeItem(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestConfirmTargetItem", frame, in -> new PlaceItemToAugment(in.readIntLE()));
    }

    public static Object placeStone(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestConfirmRefinerItem", frame, in -> new PlaceLifeStone(in.readIntLE(), in.readIntLE()));
    }

    public static Object placeGemstones(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestConfirmGemStone",
                frame,
                in -> new PlaceGemstones(
                        in.readIntLE(), in.readIntLE(), new ItemAmount(in.readIntLE(), in.readLongLE())));
    }

    public static Object roll(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestRefine",
                frame,
                in -> new RollAugmentation(
                        in.readIntLE(), in.readIntLE(), new ItemAmount(in.readIntLE(), in.readLongLE())));
    }

    public static Object placeForRemoval(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestConfirmCancelItem", frame, in -> new PlaceItemForRemoval(in.readIntLE()));
    }

    public static Object remove(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestRefineCancel", frame, in -> new RemoveAugmentation(in.readIntLE()));
    }
}
