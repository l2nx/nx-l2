/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.message.MessageKey;
import java.util.List;

/** Whether a character can take what the other one gives. */
final class ExchangeRoom {
    private ExchangeRoom() {}

    /** @return {@code null} when there is room for all of it */
    static MessageKey refusalOf(Player receiver, List<ItemView> items) {
        final PlayerInventory inventory = receiver.getInventory();
        long weight = 0;
        long slots = 0;
        for (ItemView item : items) {
            final ItemTemplate template = ItemData.getInstance().getTemplate(item.itemTemplateId());
            weight += item.count() * template.getWeight();
            if (!template.isStackable() || (inventory.getItemByItemId(item.itemTemplateId()) == null)) {
                slots++;
            }
            if ((item.itemTemplateId() == Inventory.ADENA_ID) && !inventory.hasRoomForAdena(item.count())) {
                return MessageKey.ADENA_LIMIT_EXCEEDED;
            }
        }
        if (!inventory.validateWeight(weight)) {
            return MessageKey.WEIGHT_LIMIT_EXCEEDED;
        }
        return inventory.validateCapacity(slots) ? null : MessageKey.INVENTORY_FULL;
    }
}
