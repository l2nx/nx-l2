/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.taskmanagers.ItemsAutoDestroyTaskManager;

/** The way of an item onto the ground. */
public final class GroundItems {
    private static final int SCATTER = 25;
    private static final int ABOVE_THE_GROUND = 20;

    private GroundItems() {}

    /** For what the bag has no room for: it never was in it. The others may not take it at once. */
    static void createAtTheFeet(Player owner, ItemTemplate template, long count, WorldObject from) {
        final long each = template.isStackable() ? count : 1;
        for (long put = 0; put < count; put += each) {
            final Item item = ItemManager.createItem(ItemProcessType.DROP, template.getId(), each, owner, from);
            item.setEnchantLevel(template.getDefaultEnchantLevel());
            putAtTheFeet(item, owner);
            item.getDropProtection().protect(owner);
        }
        owner.getPort()
                .emit(MessageShown.of(MessageKey.YOU_HAVE_DROPPED_S1, new MessageParam.ItemTemplate(template.getId())));
    }

    /** The item has left the bag. */
    public static void putAtTheFeet(Item item, Player owner) {
        put(item, owner, owner.getX() + scatter(), owner.getY() + scatter(), owner.getZ() + ABOVE_THE_GROUND);
    }

    public static void put(Item item, Player owner, int x, int y, int z) {
        item.dropMe(owner, x, y, z);
        final boolean mayBeDestroyed = GeneralConfig.DESTROY_DROPPED_PLAYER_ITEM
                && (!item.isEquipable() || GeneralConfig.DESTROY_EQUIPABLE_PLAYER_ITEM);
        if (mayBeDestroyed
                && (GeneralConfig.AUTODESTROY_ITEM_AFTER > 0)
                && !GeneralConfig.LIST_PROTECTED_ITEMS.contains(item.getId())) {
            ItemsAutoDestroyTaskManager.getInstance().addItem(item);
        }
        item.setProtected(!mayBeDestroyed);
    }

    private static int scatter() {
        return ClockBridge.random().nextInt(2 * SCATTER) - SCATTER;
    }
}
