/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.enchant;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.ElementalItemHolder;
import app.l2nx.highfive.enchant.view.AttributeEnchanted;
import app.l2nx.highfive.enchant.view.AttributeRemoved;
import app.l2nx.highfive.enchant.view.AttributeWindowShown;
import app.l2nx.highfive.enchant.view.RemovableAttributesShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.trade.PrivateStores;

/** The attributes of weapons and armour: stones put them on, an NPC takes them off for money. */
public final class Attributes {
    private static final int MOST_ON_AN_ARMOR = 3;

    private Attributes() {}

    /** The player uses the stone. */
    public static void open(Player player, Item stone) {
        EnchantWindows.openWithStone(player, stone);
        final ElementalItemHolder data = Elementals.getItemElemental(stone.getDisplayId());
        player.tell(AttributeWindowShown.builder()
                .stoneTemplateId(stone.getDisplayId())
                .stones(stone.getCount())
                .attribute(data.getElementId())
                .level(data.getType().getMaxLevel())
                .itemHandles(player.getInventory().getItems().stream()
                        .filter(Item::isElementable)
                        .map(Item::getObjectId)
                        .toList())
                .build());
    }

    public static void cancel(Player player) {
        refuse(player, MessageKey.ATTRIBUTE_ITEM_USAGE_HAS_BEEN_CANCELLED);
    }

    /**
     * Uses one stone after another until one fails, the item has the most the stone can give or the stones are out.
     * Decides all of it before it takes the stones.
     */
    public static void enchant(Player player, int itemHandle, long attempts) {
        if (PrivateStores.isOpen(player)) {
            refuse(
                    player,
                    MessageKey.YOU_CANNOT_ADD_ELEMENTAL_POWER_WHILE_OPERATING_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            return;
        }
        if (Exchanges.isOpen(player)) {
            Exchanges.cancel(player);
            EnchantWindows.closeStone(player);
            player.tell(ServerText.CANNOT_ADD_ATTRIBUTE_WHILE_TRADING);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Item stone = EnchantWindows.stoneOf(player);
        if ((item == null) || (stone == null)) {
            cancel(player);
            return;
        }
        if (!item.isElementable()) {
            refuse(player, MessageKey.ELEMENTAL_POWER_ENHANCER_USAGE_REQUIREMENT_IS_NOT_SUFFICIENT);
            return;
        }
        final ElementalItemHolder data = Elementals.getItemElemental(stone.getId());
        final byte attribute =
                item.isArmor() ? Elementals.getOppositeElement(data.getElementId()) : data.getElementId();
        final Elementals present = item.getElemental(attribute);
        if ((present == null) && !hasRoomFor(item, attribute)) {
            refuse(
                    player,
                    MessageKey.ANOTHER_ELEMENTAL_POWER_HAS_ALREADY_BEEN_ADDED_THIS_ELEMENTAL_POWER_CANNOT_BE_ADDED);
            return;
        }

        final int before = present == null ? 0 : present.getValue();
        final int level = data.getType().getMaxLevel();
        final int limit = item.isWeapon() ? Elementals.weaponValue(level) : Elementals.armorValue(level);
        final long most = Math.min(attempts, stone.getCount());
        int power = before;
        int step = 0;
        int succeeded = 0;
        boolean failed = false;
        while (!failed && (succeeded < most) && (power < limit)) {
            step = Math.min(stepOf(item, power), limit - power);
            failed = ClockBridge.random().nextInt(100) >= chanceOf(data);
            if (!failed) {
                power += step;
                succeeded++;
            }
        }
        final int used = succeeded + (failed ? 1 : 0);
        if (used == 0) {
            cancel(player);
            return;
        }
        if (!Items.charge(ItemProcessType.FEE, player, stone, used, player)) {
            EnchantWindows.closeStone(player);
            return;
        }

        if (failed) {
            player.tell(MessageKey.YOU_HAVE_FAILED_TO_ADD_ELEMENTAL_POWER);
        } else {
            player.tell(named(item, attribute, added(item)));
        }
        if (succeeded > 0) {
            item.setElementAttr(attribute, power);
        }
        player.tell(AttributeEnchanted.builder()
                .weapon(item.isWeapon())
                .attribute(attribute)
                .powerBefore(before)
                .power(power)
                .step(step)
                .succeeded(succeeded)
                .failed(used - succeeded)
                .build());
        player.updateUserInfo();
        EnchantWindows.closeStone(player);
    }

    /** A weapon has one attribute, an armor up to three and no two opposite ones. */
    private static boolean hasRoomFor(Item item, byte attribute) {
        if (item.isWeapon()) {
            return item.elementalCount() == 0;
        }
        return (item.elementalCount() < MOST_ON_AN_ARMOR)
                && (item.getElemental(Elementals.getOppositeElement(attribute)) == null);
    }

    private static int stepOf(Item item, int power) {
        if (item.isArmor()) {
            return Elementals.ARMOR_BONUS;
        }
        return power == 0 ? Elementals.FIRST_WEAPON_BONUS : Elementals.NEXT_WEAPON_BONUS;
    }

    private static double chanceOf(ElementalItemHolder stone) {
        return switch (stone.getType()) {
            case STONE, ROUGH_ORE -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_STONE;
            case CRYSTAL -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_CRYSTAL;
            case JEWEL -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_JEWEL;
            case ENERGY -> PlayerConfig.ENCHANT_CHANCE_ELEMENT_ENERGY;
        };
    }

    /** What the NPC can take an attribute off. */
    public static void showRemovable(Player player) {
        player.tell(new RemovableAttributesShown(player.getInventory().getElementItems().stream()
                .filter(item -> removalPrice(item) > 0)
                .map(item -> new RemovableAttributesShown.Row(item.getObjectId(), removalPrice(item)))
                .toList()));
    }

    /** The NPC of the service has been asked already. */
    public static void remove(Player player, int itemHandle, byte attribute) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Elementals present = item == null ? null : item.getElemental(attribute);
        final long price = present == null ? 0 : removalPrice(item);
        if (price == 0) {
            return;
        }
        if (!Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, price, player)) {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_FUNDS_TO_CANCEL_THIS_ATTRIBUTE);
            return;
        }
        item.clearElementAttr(attribute);
        player.updateUserInfo();
        player.tell(named(item, attribute, removed(item)));
        player.tell(new AttributeRemoved(itemHandle, attribute));
    }

    /**
     * TODO: the prices of the top, middle and low grades of S80 and S84.
     *
     * @return 0 for a grade the NPC does not work with
     */
    private static long removalPrice(Item item) {
        final boolean weapon = item.isWeapon();
        return switch (item.getTemplate().getCrystalType()) {
            case S -> weapon ? 50_000 : 40_000;
            case S80 -> weapon ? 100_000 : 80_000;
            case S84 -> weapon ? 200_000 : 160_000;
            default -> 0;
        };
    }

    private static void refuse(Player player, MessageKey reason) {
        EnchantWindows.closeStone(player);
        player.tell(reason);
    }

    private static MessageKey added(Item item) {
        if (item.isArmor()) {
            return item.isEnchanted()
                    ? MessageKey
                            .THE_S3_S_ATTRIBUTE_WAS_SUCCESSFULLY_BESTOWED_ON_S1_S2_AND_RESISTANCE_TO_S4_WAS_INCREASED
                    : MessageKey.THE_S2_S_ATTRIBUTE_WAS_SUCCESSFULLY_BESTOWED_ON_S1_AND_RESISTANCE_TO_S3_WAS_INCREASED;
        }
        return item.isEnchanted()
                ? MessageKey.S3_ELEMENTAL_POWER_HAS_BEEN_ADDED_SUCCESSFULLY_TO_S1_S2
                : MessageKey.S2_ELEMENTAL_POWER_HAS_BEEN_ADDED_SUCCESSFULLY_TO_S1;
    }

    private static MessageKey removed(Item item) {
        if (item.isArmor()) {
            return item.isEnchanted()
                    ? MessageKey.S1_S2_S_S3_ATTRIBUTE_WAS_REMOVED_SO_RESISTANCE_TO_S4_WAS_DECREASED
                    : MessageKey.S1_S_S2_ATTRIBUTE_WAS_REMOVED_AND_RESISTANCE_TO_S3_WAS_DECREASED;
        }
        return item.isEnchanted()
                ? MessageKey.S1_S2_S_S3_ATTRIBUTE_HAS_BEEN_REMOVED
                : MessageKey.S1_S_S2_ATTRIBUTE_HAS_BEEN_REMOVED;
    }

    /** The line of an armor names the attribute of the stone first, then the one the armor resists. */
    private static MessageShown named(Item item, byte attribute, MessageKey key) {
        final MessageShownBuilder line = MessageShown.builder(key);
        if (item.isEnchanted()) {
            line.number(item.getEnchantLevel());
        }
        line.item(item.getId());
        if (item.isArmor()) {
            line.element(Elementals.getOppositeElement(attribute));
        }
        return line.element(attribute).build();
    }
}
