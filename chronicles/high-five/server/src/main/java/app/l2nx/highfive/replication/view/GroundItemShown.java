/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/**
 * An item that lies on the ground.
 *
 * @param displayId the item id whose model the client draws
 * @param count of a pile, {@code null} for an item that makes none
 */
@Builder(toBuilder = true)
public record GroundItemShown(int handle, int displayId, PlaceView place, Long count, int enchant, boolean augmented)
        implements ViewEvent {
    public static GroundItemShown of(GroundItem ground) {
        final Item item = ground.item();
        return builder()
                .handle(item.getObjectId())
                .displayId(item.getDisplayId())
                .place(new ObjectPlace(ground))
                .count(item.isStackable() ? item.getCount() : null)
                .enchant(item.getEnchantLevel())
                .augmented(item.isAugmented())
                .build();
    }
}
