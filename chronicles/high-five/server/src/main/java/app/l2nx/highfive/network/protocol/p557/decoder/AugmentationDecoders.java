/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.augmentation.command.ApplyAugmentation;
import app.l2nx.highfive.augmentation.command.PlaceGemstones;
import app.l2nx.highfive.augmentation.command.PlaceItemForRemoval;
import app.l2nx.highfive.augmentation.command.PlaceItemToAugment;
import app.l2nx.highfive.augmentation.command.PlaceLifeStone;
import app.l2nx.highfive.augmentation.command.RemoveAugmentation;
import app.l2nx.highfive.augmentation.command.RollAugmentation;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.protocol.game.p557.clientpackets.CExApplyVariationOption;
import app.l2nx.protocol.game.p557.clientpackets.CRequestRefine;
import app.l2nx.protocol.game.p557.wire.CExPutVariationFee;
import app.l2nx.protocol.game.p557.wire.CExPutVariationItem;
import app.l2nx.protocol.game.p557.wire.CExPutVariationStone;
import io.netty.buffer.ByteBuf;

public final class AugmentationDecoders {
    private AugmentationDecoders() {}

    public static Object placeItem(ByteBuf frame, GameConnection connection) {
        return new PlaceItemToAugment(CExPutVariationItem.decode(CExPutVariationItem.TO_AUGMENT, frame)
                .objectId());
    }

    public static Object placeStone(ByteBuf frame, GameConnection connection) {
        final CExPutVariationStone packet = CExPutVariationStone.decode(frame);
        return new PlaceLifeStone(packet.objectId(), packet.stoneObjectId());
    }

    public static Object placeGemstones(ByteBuf frame, GameConnection connection) {
        final CExPutVariationFee packet = CExPutVariationFee.decode(frame);
        return new PlaceGemstones(
                packet.objectId(), packet.stoneObjectId(), new ItemAmount(packet.feeObjectId(), packet.feeCount()));
    }

    /** This client names no gemstones. */
    public static Object roll(ByteBuf frame, GameConnection connection) {
        final CRequestRefine packet = CRequestRefine.decode(frame);
        return new RollAugmentation(packet.objectId(), packet.lifeStoneObjectId(), null);
    }

    public static Object apply(ByteBuf frame, GameConnection connection) {
        final CExApplyVariationOption packet = CExApplyVariationOption.decode(frame);
        return new ApplyAugmentation(packet.objectId(), packet.option1(), packet.option2());
    }

    public static Object placeForRemoval(ByteBuf frame, GameConnection connection) {
        return new PlaceItemForRemoval(CExPutVariationItem.decode(CExPutVariationItem.FOR_REMOVAL, frame)
                .objectId());
    }

    public static Object remove(ByteBuf frame, GameConnection connection) {
        return new RemoveAugmentation(
                CExPutVariationItem.decode(CExPutVariationItem.REMOVE, frame).objectId());
    }
}
