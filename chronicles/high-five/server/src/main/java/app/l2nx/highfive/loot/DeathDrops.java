/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.zone.ZoneId;
import java.util.Arrays;
import lombok.extern.slf4j.Slf4j;

/** The items a player loses by dying. */
@Slf4j
public final class DeathDrops {
    private static final int LOWEST_LEVEL_LOSING_TO_MONSTERS = 5;

    private DeathDrops() {}

    /** Percentages: that anything falls at all, then of each item. */
    private record Chances(int anything, int worn, int wornWeapon, int carried, int mostItems) {}

    /** Before the death takes the karma down and the equipment off. */
    public static void fall(Player dead, Creature killer) {
        if ((killer == null) || dead.isOnEvent() || (dead.isGM() && !PvpConfig.KARMA_DROP_GM)) {
            return;
        }
        final Player killingPlayer = killer.controller();
        if ((killingPlayer != null)
                && (dead.isInsideZone(ZoneId.PVP) || ((dead.getKarma() <= 0) && isAtWar(killingPlayer, dead)))) {
            return;
        }
        final Chances chances = chances(dead, killer);
        if ((chances == null) || (chances.anything() <= 0) || !happens(chances.anything())) {
            return;
        }

        final PlayerInventory bag = dead.getInventory();
        int fallen = 0;
        try (Snapshot<Item> droppable = ScratchBuffers.empty()) {
            bag.collectItems(droppable, item -> mayFall(dead, item));
            for (Item item : droppable) {
                if (!happens(chanceOf(item, chances))) {
                    continue;
                }
                if (item.isEquipped()) {
                    bag.unEquipItemInSlot(item.getLocationSlot());
                }
                GroundItems.putAtTheFeet(ItemProcessType.DEATH, dead, item, killer);
                bag.show(false);
                log.info(
                        "{} with karma {} lost {} of the item {} by dying",
                        dead.getName(),
                        dead.getKarma(),
                        item.getCount(),
                        item.getId());
                if (++fallen >= chances.mostItems()) {
                    return;
                }
            }
        }
    }

    private static boolean isAtWar(Player killer, Player dead) {
        return (killer.getClan() != null)
                && (dead.getClan() != null)
                && killer.getClan().isAtWarWith(dead.getClanId());
    }

    /** @return {@code null} when nothing can fall */
    private static Chances chances(Player dead, Creature killer) {
        if ((dead.getKarma() > 0) && (dead.getPkKills() >= PvpConfig.KARMA_PK_LIMIT)) {
            return new Chances(
                    RatesConfig.KARMA_RATE_DROP,
                    RatesConfig.KARMA_RATE_DROP_EQUIP,
                    RatesConfig.KARMA_RATE_DROP_EQUIP_WEAPON,
                    RatesConfig.KARMA_RATE_DROP_ITEM,
                    RatesConfig.KARMA_DROP_LIMIT);
        }
        if ((killer instanceof Npc)
                && (dead.getLevel() >= LOWEST_LEVEL_LOSING_TO_MONSTERS)
                && !dead.isFestivalParticipant()) {
            return new Chances(
                    RatesConfig.PLAYER_RATE_DROP,
                    RatesConfig.PLAYER_RATE_DROP_EQUIP,
                    RatesConfig.PLAYER_RATE_DROP_EQUIP_WEAPON,
                    RatesConfig.PLAYER_RATE_DROP_ITEM,
                    RatesConfig.PLAYER_DROP_LIMIT);
        }
        return null;
    }

    private static int chanceOf(Item item, Chances chances) {
        if (!item.isEquipped()) {
            return chances.carried();
        }
        return item.getTemplate().getType2() == ItemTemplate.TYPE2_WEAPON ? chances.wornWeapon() : chances.worn();
    }

    private static boolean happens(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }

    private static boolean mayFall(Player dead, Item item) {
        return !item.isShadowItem()
                && !item.isTimeLimitedItem()
                && item.isDropable()
                && (item.getId() != Inventory.ADENA_ID)
                && (item.getTemplate().getType2() != ItemTemplate.TYPE2_QUEST)
                && !(dead.hasSummon() && (dead.getSummon().getControlObjectId() == item.getObjectId()))
                && (Arrays.binarySearch(PvpConfig.KARMA_LIST_NONDROPPABLE_ITEMS, item.getId()) < 0)
                && (Arrays.binarySearch(PvpConfig.KARMA_LIST_NONDROPPABLE_PET_ITEMS, item.getId()) < 0);
    }
}
