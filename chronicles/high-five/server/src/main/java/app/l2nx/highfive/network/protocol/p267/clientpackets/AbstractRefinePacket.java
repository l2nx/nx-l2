/*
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;

public abstract class AbstractRefinePacket extends ClientPacket {
    public static final int GRADE_NONE = 0;
    public static final int GRADE_MID = 1;
    public static final int GRADE_HIGH = 2;
    public static final int GRADE_TOP = 3;
    public static final int GRADE_ACC = 4; // Accessory LS

    protected static final int GEMSTONE_D = 2130;
    protected static final int GEMSTONE_C = 2131;
    protected static final int GEMSTONE_B = 2132;

    private static final Map<Integer, LifeStone> lifeStones = new HashMap<>();

    protected static class LifeStone {
        // lifestone level to player level table
        private static final int[] LEVELS = {46, 49, 52, 55, 58, 61, 64, 67, 70, 76, 80, 82, 84, 85};

        @Getter
        private final int grade;

        @Getter
        private final int level;

        public LifeStone(int grade, int level) {
            this.grade = grade;
            this.level = level;
        }

        public int getPlayerLevel() {
            return LEVELS[level];
        }
    }

    static {
        // itemId, (LS grade, LS level)
        lifeStones.put(8723, new LifeStone(GRADE_NONE, 0));
        lifeStones.put(8724, new LifeStone(GRADE_NONE, 1));
        lifeStones.put(8725, new LifeStone(GRADE_NONE, 2));
        lifeStones.put(8726, new LifeStone(GRADE_NONE, 3));
        lifeStones.put(8727, new LifeStone(GRADE_NONE, 4));
        lifeStones.put(8728, new LifeStone(GRADE_NONE, 5));
        lifeStones.put(8729, new LifeStone(GRADE_NONE, 6));
        lifeStones.put(8730, new LifeStone(GRADE_NONE, 7));
        lifeStones.put(8731, new LifeStone(GRADE_NONE, 8));
        lifeStones.put(8732, new LifeStone(GRADE_NONE, 9));

        lifeStones.put(8733, new LifeStone(GRADE_MID, 0));
        lifeStones.put(8734, new LifeStone(GRADE_MID, 1));
        lifeStones.put(8735, new LifeStone(GRADE_MID, 2));
        lifeStones.put(8736, new LifeStone(GRADE_MID, 3));
        lifeStones.put(8737, new LifeStone(GRADE_MID, 4));
        lifeStones.put(8738, new LifeStone(GRADE_MID, 5));
        lifeStones.put(8739, new LifeStone(GRADE_MID, 6));
        lifeStones.put(8740, new LifeStone(GRADE_MID, 7));
        lifeStones.put(8741, new LifeStone(GRADE_MID, 8));
        lifeStones.put(8742, new LifeStone(GRADE_MID, 9));

        lifeStones.put(8743, new LifeStone(GRADE_HIGH, 0));
        lifeStones.put(8744, new LifeStone(GRADE_HIGH, 1));
        lifeStones.put(8745, new LifeStone(GRADE_HIGH, 2));
        lifeStones.put(8746, new LifeStone(GRADE_HIGH, 3));
        lifeStones.put(8747, new LifeStone(GRADE_HIGH, 4));
        lifeStones.put(8748, new LifeStone(GRADE_HIGH, 5));
        lifeStones.put(8749, new LifeStone(GRADE_HIGH, 6));
        lifeStones.put(8750, new LifeStone(GRADE_HIGH, 7));
        lifeStones.put(8751, new LifeStone(GRADE_HIGH, 8));
        lifeStones.put(8752, new LifeStone(GRADE_HIGH, 9));

        lifeStones.put(8753, new LifeStone(GRADE_TOP, 0));
        lifeStones.put(8754, new LifeStone(GRADE_TOP, 1));
        lifeStones.put(8755, new LifeStone(GRADE_TOP, 2));
        lifeStones.put(8756, new LifeStone(GRADE_TOP, 3));
        lifeStones.put(8757, new LifeStone(GRADE_TOP, 4));
        lifeStones.put(8758, new LifeStone(GRADE_TOP, 5));
        lifeStones.put(8759, new LifeStone(GRADE_TOP, 6));
        lifeStones.put(8760, new LifeStone(GRADE_TOP, 7));
        lifeStones.put(8761, new LifeStone(GRADE_TOP, 8));
        lifeStones.put(8762, new LifeStone(GRADE_TOP, 9));

        lifeStones.put(9573, new LifeStone(GRADE_NONE, 10));
        lifeStones.put(9574, new LifeStone(GRADE_MID, 10));
        lifeStones.put(9575, new LifeStone(GRADE_HIGH, 10));
        lifeStones.put(9576, new LifeStone(GRADE_TOP, 10));

        lifeStones.put(10483, new LifeStone(GRADE_NONE, 11));
        lifeStones.put(10484, new LifeStone(GRADE_MID, 11));
        lifeStones.put(10485, new LifeStone(GRADE_HIGH, 11));
        lifeStones.put(10486, new LifeStone(GRADE_TOP, 11));

        lifeStones.put(12754, new LifeStone(GRADE_ACC, 0));
        lifeStones.put(12755, new LifeStone(GRADE_ACC, 1));
        lifeStones.put(12756, new LifeStone(GRADE_ACC, 2));
        lifeStones.put(12757, new LifeStone(GRADE_ACC, 3));
        lifeStones.put(12758, new LifeStone(GRADE_ACC, 4));
        lifeStones.put(12759, new LifeStone(GRADE_ACC, 5));
        lifeStones.put(12760, new LifeStone(GRADE_ACC, 6));
        lifeStones.put(12761, new LifeStone(GRADE_ACC, 7));
        lifeStones.put(12762, new LifeStone(GRADE_ACC, 8));
        lifeStones.put(12763, new LifeStone(GRADE_ACC, 9));

        lifeStones.put(12821, new LifeStone(GRADE_ACC, 10));
        lifeStones.put(12822, new LifeStone(GRADE_ACC, 11));

        lifeStones.put(12840, new LifeStone(GRADE_ACC, 0));
        lifeStones.put(12841, new LifeStone(GRADE_ACC, 1));
        lifeStones.put(12842, new LifeStone(GRADE_ACC, 2));
        lifeStones.put(12843, new LifeStone(GRADE_ACC, 3));
        lifeStones.put(12844, new LifeStone(GRADE_ACC, 4));
        lifeStones.put(12845, new LifeStone(GRADE_ACC, 5));
        lifeStones.put(12846, new LifeStone(GRADE_ACC, 6));
        lifeStones.put(12847, new LifeStone(GRADE_ACC, 7));
        lifeStones.put(12848, new LifeStone(GRADE_ACC, 8));
        lifeStones.put(12849, new LifeStone(GRADE_ACC, 9));
        lifeStones.put(12850, new LifeStone(GRADE_ACC, 10));
        lifeStones.put(12851, new LifeStone(GRADE_ACC, 11));

        lifeStones.put(14008, new LifeStone(GRADE_ACC, 12));

        lifeStones.put(14166, new LifeStone(GRADE_NONE, 12));
        lifeStones.put(14167, new LifeStone(GRADE_MID, 12));
        lifeStones.put(14168, new LifeStone(GRADE_HIGH, 12));
        lifeStones.put(14169, new LifeStone(GRADE_TOP, 12));

        lifeStones.put(16160, new LifeStone(GRADE_NONE, 13));
        lifeStones.put(16161, new LifeStone(GRADE_MID, 13));
        lifeStones.put(16162, new LifeStone(GRADE_HIGH, 13));
        lifeStones.put(16163, new LifeStone(GRADE_TOP, 13));
        lifeStones.put(16177, new LifeStone(GRADE_ACC, 13));

        lifeStones.put(16164, new LifeStone(GRADE_NONE, 13));
        lifeStones.put(16165, new LifeStone(GRADE_MID, 13));
        lifeStones.put(16166, new LifeStone(GRADE_HIGH, 13));
        lifeStones.put(16167, new LifeStone(GRADE_TOP, 13));
        lifeStones.put(16178, new LifeStone(GRADE_ACC, 13));
    }

    protected static LifeStone getLifeStone(int itemId) {
        return lifeStones.get(itemId);
    }

    /**
     * Checks player, source item, lifestone and gemstone validity for augmentation process
     * @param player
     * @param item
     * @param refinerItem
     * @param gemStones
     * @return
     */
    protected static boolean isValid(Player player, Item item, Item refinerItem, Item gemStones) {
        if (!isValid(player, item, refinerItem)) {
            return false;
        }

        // GemStones must belong to owner.
        if (gemStones.getOwnerId() != player.getObjectId()) {
            return false;
        }

        // .. and located in inventory
        if (gemStones.getItemLocation() != ItemLocation.INVENTORY) {
            return false;
        }

        final CrystalType grade = item.getTemplate().getCrystalType();
        // Check for item id.
        if (getGemStoneId(grade) != gemStones.getId()) {
            return false;
        }

        // Count must be greater or equal of required number.
        final LifeStone ls = lifeStones.get(refinerItem.getId());
        if (getGemStoneCount(grade, ls.getGrade()) > gemStones.getCount()) {
            return false;
        }

        return true;
    }

    /**
     * Checks player, source item and lifestone validity for augmentation process
     * @param player
     * @param item
     * @param refinerItem
     * @return
     */
    protected static boolean isValid(Player player, Item item, Item refinerItem) {
        if (!isValid(player, item)) {
            return false;
        }

        // Item must belong to owner.
        if (refinerItem.getOwnerId() != player.getObjectId()) {
            return false;
        }

        // Lifestone must be located in inventory.
        if (refinerItem.getItemLocation() != ItemLocation.INVENTORY) {
            return false;
        }

        final LifeStone ls = lifeStones.get(refinerItem.getId());
        if (ls == null) {
            return false;
        }

        // weapons can't be augmented with accessory ls
        if ((item.getTemplate() instanceof Weapon) && (ls.getGrade() == GRADE_ACC)) {
            return false;
        }

        // and accessory can't be augmented with weapon ls
        if ((item.getTemplate() instanceof Armor) && (ls.getGrade() != GRADE_ACC)) {
            return false;
        }

        // check for level of the lifestone
        if (player.getLevel() < ls.getPlayerLevel()) {
            return false;
        }

        return true;
    }

    /**
     * Check both player and source item conditions for augmentation process
     * @param player
     * @param item
     * @return
     */
    protected static boolean isValid(Player player, Item item) {
        if (!isValid(player)) {
            return false;
        }

        // Item must belong to owner.
        if (item.getOwnerId() != player.getObjectId()) {
            return false;
        }

        if (item.isAugmented()) {
            return false;
        }

        if (item.isHeroItem()) {
            return false;
        }

        if (item.isShadowItem()) {
            return false;
        }

        if (item.isCommonItem()) {
            return false;
        }

        if (item.isEtcItem()) {
            return false;
        }

        if (item.isTimeLimitedItem()) {
            return false;
        }

        if (item.isPvp() && !PlayerConfig.ALT_ALLOW_AUGMENT_PVP_ITEMS) {
            return false;
        }

        if (item.getTemplate().getCrystalType().isLesser(CrystalType.C)) {
            return false;
        }

        // Source item can be equipped or in inventory.
        switch (item.getItemLocation()) {
            case INVENTORY:
            case PAPERDOLL: {
                break;
            }
            default: {
                return false;
            }
        }

        if (item.getTemplate() instanceof Weapon) {
            switch (((Weapon) item.getTemplate()).getItemType()) {
                case NONE:
                case FISHINGROD: {
                    return false;
                }
                default: {
                    break;
                }
            }
        } else if (item.getTemplate() instanceof Armor) {
            // Only accessories can be augmented.
            switch (item.getTemplate().getBodyPart()) {
                case BodyPart.LR_FINGER:
                case BodyPart.LR_EAR:
                case BodyPart.NECK: {
                    break;
                }
                default: {
                    return false;
                }
            }
        } else {
            return false; // neither weapon nor armor ?
        }

        // blacklist check
        if (Arrays.binarySearch(PlayerConfig.AUGMENTATION_BLACKLIST, item.getId()) >= 0) {
            return false;
        }

        return true;
    }

    /**
     * Check if player's conditions valid for augmentation process
     * @param player
     * @return
     */
    protected static boolean isValid(Player player) {
        if (PrivateStores.isOpen(player)) {
            player.sendPacket(
                    SystemMessageId.YOU_CANNOT_AUGMENT_ITEMS_WHILE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP_IS_IN_OPERATION);
            return false;
        }

        if (Exchanges.isOpen(player)) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_AUGMENT_ITEMS_WHILE_ENGAGED_IN_TRADE_ACTIVITIES);
            return false;
        }

        if (player.isDead()) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_AUGMENT_ITEMS_WHILE_DEAD);
            return false;
        }

        if (player.isParalyzed()) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_AUGMENT_ITEMS_WHILE_PARALYZED);
            return false;
        }

        if (Angling.isFishing(player)) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_AUGMENT_ITEMS_WHILE_FISHING);
            return false;
        }

        if (player.isSitting()) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_AUGMENT_ITEMS_WHILE_SITTING_DOWN);
            return false;
        }

        if (player.isCursedWeaponEquipped()) {
            return false;
        }

        if (EnchantWindows.isEnchanting(player) || Exchanges.isBusy(player)) {
            return false;
        }

        return true;
    }

    /**
     * @param itemGrade
     * @return GemStone itemId based on item grade
     */
    protected static int getGemStoneId(CrystalType itemGrade) {
        switch (itemGrade) {
            case C:
            case B: {
                return GEMSTONE_D;
            }
            case A:
            case S: {
                return GEMSTONE_C;
            }
            case S80:
            case S84: {
                return GEMSTONE_B;
            }
            default: {
                return 0;
            }
        }
    }

    /**
     * Different for weapon and accessory augmentation.
     * @param itemGrade
     * @param lifeStoneGrade
     * @return GemStone count based on item grade and life stone grade
     */
    protected static int getGemStoneCount(CrystalType itemGrade, int lifeStoneGrade) {
        switch (lifeStoneGrade) {
            case GRADE_ACC: {
                switch (itemGrade) {
                    case C: {
                        return 200;
                    }
                    case B: {
                        return 300;
                    }
                    case A: {
                        return 200;
                    }
                    case S: {
                        return 250;
                    }
                    case S80: {
                        return 360;
                    }
                    case S84: {
                        return 480;
                    }
                    default: {
                        return 0;
                    }
                }
            }
            default: {
                switch (itemGrade) {
                    case C: {
                        return 20;
                    }
                    case B: {
                        return 30;
                    }
                    case A: {
                        return 20;
                    }
                    case S: {
                        return 25;
                    }
                    case S80:
                    case S84: {
                        return 36;
                    }
                    default: {
                        return 0;
                    }
                }
            }
        }
    }
}
