/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.augmentation;

import app.l2nx.highfive.augmentation.view.AugmentationApplied;
import app.l2nx.highfive.augmentation.view.AugmentationRemoved;
import app.l2nx.highfive.augmentation.view.AugmentationRolled;
import app.l2nx.highfive.augmentation.view.AugmentationWindowShown;
import app.l2nx.highfive.augmentation.view.AugmentedItemPlaced;
import app.l2nx.highfive.augmentation.view.GemstonesPlaced;
import app.l2nx.highfive.augmentation.view.LifeStonePlaced;
import app.l2nx.highfive.augmentation.view.RemovalPriceShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.AugmentationData;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.AugmentationSettings;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.warehouse.ItemAmount;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Item options from a life stone: what can have them, what a roll costs, and taking them off again. */
public final class Augmentations {
    /** Those whose page offers it. */
    static final Set<Integer> BLACKSMITHS = Set.of(
            30_298, 30_300, 30_317, 30_458, 30_471, 30_678, 30_688, 30_846, 30_898, 31_271, 31_316, 31_583, 31_960,
            31_990);

    private static final int GEMSTONE_D = 2_130;
    private static final int GEMSTONE_C = 2_131;
    private static final int GEMSTONE_B = 2_132;

    private Augmentations() {}

    /** @param removal whether options are to be taken off, not put on */
    public static void showWindow(Player player, boolean removal) {
        player.tell(new AugmentationWindowShown(removal));
    }

    public static void placeItem(Player player, int itemHandle) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final MessageKey refusal = refusalOf(player, item);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        player.tell(new AugmentedItemPlaced(itemHandle, item.getId()));
    }

    public static void placeStone(Player player, int itemHandle, int stoneHandle) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Item stone = player.getInventory().getItemByObjectId(stoneHandle);
        final MessageKey refusal = refusalOf(player, item, stone);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        final ItemHolder gemstones = gemstonesFor(item);
        player.tell(LifeStonePlaced.builder()
                .stoneHandle(stoneHandle)
                .stoneTemplateId(stone.getId())
                .gemstoneTemplateId(gemstones.getId())
                .gemstones((int) gemstones.getCount())
                .build());
    }

    public static void placeGemstones(Player player, int itemHandle, int stoneHandle, ItemAmount named) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Item stone = player.getInventory().getItemByObjectId(stoneHandle);
        final MessageKey refusal = refusalOf(player, item, stone);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        final ItemHolder needed = gemstonesFor(item);
        final Item gemstones = player.getInventory().getItemByObjectId(named.itemHandle());
        if ((gemstones == null)
                || (gemstones.getId() != needed.getId())
                || (gemstones.getCount() < needed.getCount())) {
            player.tell(MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM);
            return;
        }
        if (named.count() != needed.getCount()) {
            player.tell(MessageKey.GEMSTONE_QUANTITY_IS_INCORRECT);
            return;
        }
        player.tell(GemstonesPlaced.builder()
                .gemstoneHandle(named.itemHandle())
                .gemstoneTemplateId(gemstones.getId())
                .count(named.count())
                .build());
    }

    /**
     * Puts the options on at once. Knows them before it takes anything.
     *
     * @param named the gemstones the client wants to pay with; {@code null} leaves them to the server
     */
    public static void roll(Player player, int itemHandle, int stoneHandle, @Nullable ItemAmount named) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Item stone = player.getInventory().getItemByObjectId(stoneHandle);
        final MessageKey refusal = refusalOf(player, item, stone);
        if (refusal != null) {
            player.tell(AugmentationRolled.REFUSED);
            player.tell(
                    refusal == MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM
                            ? MessageKey.AUGMENTATION_FAILED_DUE_TO_INAPPROPRIATE_CONDITIONS
                            : refusal);
            return;
        }
        if (!isServed(player)) {
            player.tell(AugmentationRolled.REFUSED);
            return;
        }
        final ItemHolder needed = gemstonesFor(item);
        final Item gemstones = named == null
                ? player.getInventory().getItemByItemId(needed.getId())
                : player.getInventory().getItemByObjectId(named.itemHandle());
        if ((gemstones == null)
                || (gemstones.getId() != needed.getId())
                || ((named != null) && (named.count() != needed.getCount()))) {
            player.tell(AugmentationRolled.REFUSED);
            player.tell(MessageKey.AUGMENTATION_FAILED_DUE_TO_INAPPROPRIATE_CONDITIONS);
            return;
        }

        final Augmentation drawn = AugmentationData.getInstance()
                .generateRandomAugmentation(
                        LifeStone.of(stone.getId()), item.getTemplate().getBodyPart(), stone.getId(), item);
        final List<Transfer> price = List.of(
                Transfer.of(stone, 1, player.getInventory(), null),
                Transfer.of(gemstones, needed.getCount(), player.getInventory(), null));
        if (ItemTransfers.transfer(ItemProcessType.FEE, price, player, item) != null) {
            player.tell(AugmentationRolled.REFUSED);
            player.tell(MessageKey.AUGMENTATION_FAILED_DUE_TO_INAPPROPRIATE_CONDITIONS);
            return;
        }
        if (item.isEquipped()) {
            player.getInventory().takeOff(item);
        }
        item.setAugmentation(drawn);
        player.tell(AugmentationRolled.builder()
                .succeeded(true)
                .option1(firstOption(drawn))
                .option2(secondOption(drawn))
                .build());
    }

    /** Nothing waits for it here: the answer is whether these options are on this item. */
    public static void apply(Player player, int itemHandle, int option1, int option2) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Augmentation present = item == null ? null : item.getAugmentation();
        player.tell(AugmentationApplied.builder()
                .applied((present != null) && (firstOption(present) == option1) && (secondOption(present) == option2))
                .itemHandle(itemHandle)
                .option1(option1)
                .option2(option2)
                .build());
    }

    public static void placeForRemoval(Player player, int itemHandle) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final MessageKey refusal = refusalToRemove(player, item);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        player.tell(RemovalPriceShown.builder()
                .itemHandle(itemHandle)
                .itemTemplateId(item.getDisplayId())
                .option1(firstOption(item.getAugmentation()))
                .option2(secondOption(item.getAugmentation()))
                .adena(removalPrice(item))
                .build());
    }

    public static void remove(Player player, int itemHandle) {
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final MessageKey refusal = refusalToRemove(player, item);
        if (refusal != null) {
            player.tell(refusal);
            player.tell(new AugmentationRemoved(false));
            return;
        }
        if (!isServed(player)) {
            player.tell(new AugmentationRemoved(false));
            return;
        }
        if (!Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, removalPrice(item), null)) {
            player.tell(new AugmentationRemoved(false));
            return;
        }
        if (item.isEquipped()) {
            player.getInventory().takeOff(item);
        }
        item.removeAugmentation();
        player.tell(new AugmentationRemoved(true));
    }

    /** Asks who stands near, not which dialog was open: a client may have the window without any. */
    private static boolean isServed(Player player) {
        final boolean served = player.isGM()
                || World.getVisibleObjectsInRange(player, Npc.class, Npc.INTERACTION_DISTANCE).stream()
                        .anyMatch(npc -> BLACKSMITHS.contains(npc.getId()) && npc.canInteract(player));
        if (!served) {
            player.tell(ServerText.NO_BLACKSMITH_NEAR);
        }
        return served;
    }

    /** @return {@code null} when the player may put options on the item */
    private static @Nullable MessageKey refusalOf(Player player, @Nullable Item item) {
        final MessageKey busy = refusalOf(player);
        if (busy != null) {
            return busy;
        }
        if ((item != null) && item.isAugmented()) {
            return MessageKey.ONCE_AN_ITEM_IS_AUGMENTED_IT_CANNOT_BE_AUGMENTED_AGAIN;
        }
        return (item != null) && canHaveOptions(item) ? null : MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM;
    }

    private static @Nullable MessageKey refusalOf(Player player, @Nullable Item item, @Nullable Item stone) {
        final MessageKey refusal = refusalOf(player, item);
        if (refusal != null) {
            return refusal;
        }
        final LifeStone data = stone == null ? null : LifeStone.of(stone.getId());
        final boolean fits = (data != null)
                && (stone.getItemLocation() == ItemLocation.INVENTORY)
                && (item.isArmor() == (data.grade() == LifeStone.Grade.JEWELRY))
                && (player.getLevel() >= data.playerLevel());
        return fits ? null : MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM;
    }

    private static @Nullable MessageKey refusalOf(Player player) {
        if (PrivateStores.isOpen(player)) {
            return MessageKey.YOU_CANNOT_AUGMENT_ITEMS_WHILE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP_IS_IN_OPERATION;
        }
        if (Exchanges.isOpen(player)) {
            return MessageKey.YOU_CANNOT_AUGMENT_ITEMS_WHILE_ENGAGED_IN_TRADE_ACTIVITIES;
        }
        if (player.isDead()) {
            return MessageKey.YOU_CANNOT_AUGMENT_ITEMS_WHILE_DEAD;
        }
        if (player.isParalyzed()) {
            return MessageKey.YOU_CANNOT_AUGMENT_ITEMS_WHILE_PARALYZED;
        }
        if (Angling.isFishing(player)) {
            return MessageKey.YOU_CANNOT_AUGMENT_ITEMS_WHILE_FISHING;
        }
        if (Seats.isSitting(player)) {
            return MessageKey.YOU_CANNOT_AUGMENT_ITEMS_WHILE_SITTING_DOWN;
        }
        return CursedHolders.isHolder(player) || EnchantWindows.isEnchanting(player)
                ? MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM
                : null;
    }

    private static boolean canHaveOptions(Item item) {
        final AugmentationSettings settings = GameSettings.AUGMENTATION.get();
        if (item.isHeroItem()
                || item.isShadowItem()
                || item.isCommonItem()
                || item.isTimeLimitedItem()
                || (item.isPvp() && !settings.pvpItems())
                || item.getTemplate().getCrystalType().isLesser(CrystalType.C)
                || settings.refusedItems().contains(item.getId())) {
            return false;
        }
        return switch (item.getTemplate()) {
            case Weapon weapon ->
                (weapon.getItemType() != WeaponType.NONE) && (weapon.getItemType() != WeaponType.FISHINGROD);
            case Armor armor ->
                switch (armor.getBodyPart()) {
                    case LR_FINGER, LR_EAR, NECK -> true;
                    default -> false;
                };
            default -> false;
        };
    }

    private static ItemHolder gemstonesFor(Item item) {
        final boolean jewelry = item.isArmor();
        return switch (item.getTemplate().getCrystalType()) {
            case C -> new ItemHolder(GEMSTONE_D, jewelry ? 200 : 20);
            case B -> new ItemHolder(GEMSTONE_D, jewelry ? 300 : 30);
            case A -> new ItemHolder(GEMSTONE_C, jewelry ? 200 : 20);
            case S -> new ItemHolder(GEMSTONE_C, jewelry ? 250 : 25);
            case S80 -> new ItemHolder(GEMSTONE_B, jewelry ? 360 : 36);
            case S84 -> new ItemHolder(GEMSTONE_B, jewelry ? 480 : 36);
            default -> throw new IllegalArgumentException(item + " cannot have options");
        };
    }

    private static @Nullable MessageKey refusalToRemove(Player player, @Nullable Item item) {
        final MessageKey busy = refusalOf(player);
        if (busy != null) {
            return busy;
        }
        if ((item == null) || !item.isAugmented()) {
            return MessageKey.AUGMENTATION_REMOVAL_CAN_ONLY_BE_DONE_ON_AN_AUGMENTED_ITEM;
        }
        return (item.isPvp() && !GameSettings.AUGMENTATION.get().pvpItems()) || (removalPrice(item) == 0)
                ? MessageKey.THIS_IS_NOT_A_SUITABLE_ITEM
                : null;
    }

    /**
     * TODO (#606): 3,200,000 for the best of S84.
     *
     * @return 0 for a grade that has no options
     */
    private static int removalPrice(Item item) {
        final int crystals = item.getCrystalCount();
        return switch (item.getTemplate().getCrystalType()) {
            case C -> crystals < 1_720 ? 95_000 : crystals < 2_452 ? 150_000 : 210_000;
            case B -> crystals < 1_746 ? 240_000 : 270_000;
            case A -> crystals < 2_160 ? 330_000 : crystals < 2_824 ? 390_000 : 420_000;
            case S -> 480_000;
            case S80, S84 -> 920_000;
            default -> 0;
        };
    }

    private static int firstOption(Augmentation augmentation) {
        return augmentation.getAugmentationId() & 0xFFFF;
    }

    private static int secondOption(Augmentation augmentation) {
        return augmentation.getAugmentationId() >> 16;
    }
}
