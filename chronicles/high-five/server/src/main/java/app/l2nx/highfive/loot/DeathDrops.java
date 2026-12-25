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
package app.l2nx.highfive.loot;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.pvp.PvpSettings;
import lombok.extern.slf4j.Slf4j;

/** The items a player loses by dying. */
@Slf4j
public final class DeathDrops {
    private static final int LOWEST_LEVEL_LOSING_TO_MONSTERS = 5;

    private DeathDrops() {}

    /** Percentages that anything falls at all, then of each item; at most {@code limit} items. */
    private record Chances(int anything, int worn, int wornWeapon, int carried, int limit) {}

    /** Before the death takes the karma down and the equipment off. */
    public static void takeFrom(Player dead, Creature killer) {
        if ((killer == null)
                || EventPlayers.isOn(dead)
                || (dead.isGM() && !GameSettings.PVP.get().drop().gameMasters())) {
            return;
        }
        final Player killingPlayer = killer.controller();
        if ((killingPlayer != null)
                && (dead.isInsideZone(ZoneId.PVP) || ((Karma.of(dead) <= 0) && isAtWar(killingPlayer, dead)))) {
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
                GroundItems.putAtTheFeet(dead, item, killer);
                bag.show(false);
                log.info(
                        "{} with karma {} lost {} of the item {} by dying",
                        dead.getName(),
                        Karma.of(dead),
                        item.getCount(),
                        item.getId());
                if (++fallen >= chances.limit()) {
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
        final RatesSettings settings = GameSettings.RATES.get();
        if ((Karma.of(dead) > 0)
                && (Kills.murders(dead) >= GameSettings.PVP.get().drop().minMurders())) {
            return new Chances(
                    settings.murdererLoss().chance(),
                    settings.murdererLoss().worn(),
                    settings.murdererLoss().weapon(),
                    settings.murdererLoss().carried(),
                    settings.murdererLoss().most());
        }
        if ((killer instanceof Npc)
                && (dead.getLevel() >= LOWEST_LEVEL_LOSING_TO_MONSTERS)
                && !dead.isFestivalParticipant()) {
            return new Chances(
                    settings.playerLoss().chance(),
                    settings.playerLoss().worn(),
                    settings.playerLoss().weapon(),
                    settings.playerLoss().carried(),
                    settings.playerLoss().most());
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
        final PvpSettings.Drop drop = GameSettings.PVP.get().drop();
        return !item.isShadowItem()
                && !item.isTimeLimitedItem()
                && item.isDropable()
                && (item.getId() != Inventory.ADENA_ID)
                && (item.getTemplate().getType2() != ItemTemplate.TYPE2_QUEST)
                && !(dead.hasSummon() && (dead.getSummon().getControlObjectId() == item.getObjectId()))
                && !drop.neverItems().contains(item.getId())
                && !drop.neverPetItems().contains(item.getId());
    }
}
