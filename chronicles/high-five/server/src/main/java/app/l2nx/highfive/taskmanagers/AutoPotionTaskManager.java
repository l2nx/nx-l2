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
package app.l2nx.highfive.taskmanagers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.custom.AutoPotionsConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.concurrent.TimeUnit;

/**
 * @author Mobius, Gigi
 */
@SingleWriter
public class AutoPotionTaskManager implements Runnable {
    private final ObjectLinkedOpenHashSet<Player> players = new ObjectLinkedOpenHashSet<>();

    protected AutoPotionTaskManager() {
        WorldPartition.loop().scheduleAtFixedRate(this, 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    public void run() {
        WorldPartition.assertOwner();
        if (players.isEmpty()) {
            return;
        }

        try (ScratchBuffers.Snapshot<Player> toCheck = ScratchBuffers.snapshot(players)) {
            PLAYER:
            for (Player player : toCheck) {
                if (!players.contains(player)) {
                    continue PLAYER;
                }

                if ((player == null)
                        || player.isAlikeDead()
                        || (player.isOnlineInt() == 0)
                        || (!AutoPotionsConfig.AUTO_POTIONS_IN_OLYMPIAD && OlympiadMatches.isInArena(player))) {
                    remove(player);
                    continue PLAYER;
                }

                boolean success = false;
                if (AutoPotionsConfig.AUTO_HP_ENABLED) {
                    final boolean restoreHP = ((player.getStatus().getCurrentHp() / player.getMaxHp()) * 100)
                            < AutoPotionsConfig.AUTO_HP_PERCENTAGE;
                    HP:
                    for (int itemId : AutoPotionsConfig.AUTO_HP_ITEM_IDS) {
                        final Item hpPotion = player.getInventory().getItemByItemId(itemId);
                        if ((hpPotion != null) && (hpPotion.getCount() > 0)) {
                            success = true;
                            if (restoreHP) {
                                ItemHandler.getInstance()
                                        .getHandler(hpPotion.getEtcItem())
                                        .onItemUse(player, hpPotion, false);
                                player.tell(ServerText.AUTO_POTION_RESTORED_HP);
                                break HP;
                            }
                        }
                    }
                }

                if (AutoPotionsConfig.AUTO_CP_ENABLED) {
                    final boolean restoreCP = ((player.getStatus().getCurrentCp() / player.getMaxCp()) * 100)
                            < AutoPotionsConfig.AUTO_CP_PERCENTAGE;
                    CP:
                    for (int itemId : AutoPotionsConfig.AUTO_CP_ITEM_IDS) {
                        final Item cpPotion = player.getInventory().getItemByItemId(itemId);
                        if ((cpPotion != null) && (cpPotion.getCount() > 0)) {
                            success = true;
                            if (restoreCP) {
                                ItemHandler.getInstance()
                                        .getHandler(cpPotion.getEtcItem())
                                        .onItemUse(player, cpPotion, false);
                                player.tell(ServerText.AUTO_POTION_RESTORED_CP);
                                break CP;
                            }
                        }
                    }
                }

                if (AutoPotionsConfig.AUTO_MP_ENABLED) {
                    final boolean restoreMP = ((player.getStatus().getCurrentMp() / player.getMaxMp()) * 100)
                            < AutoPotionsConfig.AUTO_MP_PERCENTAGE;
                    MP:
                    for (int itemId : AutoPotionsConfig.AUTO_MP_ITEM_IDS) {
                        final Item mpPotion = player.getInventory().getItemByItemId(itemId);
                        if ((mpPotion != null) && (mpPotion.getCount() > 0)) {
                            success = true;
                            if (restoreMP) {
                                ItemHandler.getInstance()
                                        .getHandler(mpPotion.getEtcItem())
                                        .onItemUse(player, mpPotion, false);
                                player.tell(ServerText.AUTO_POTION_RESTORED_MP);
                                break MP;
                            }
                        }
                    }
                }

                if (!success) {
                    player.tell(ServerText.AUTO_POTION_EMPTY);
                }
            }
        }
    }

    public void add(Player player) {
        WorldPartition.assertOwner();
        players.add(player);
    }

    public void remove(Player player) {
        WorldPartition.assertOwner();
        players.remove(player);
    }

    public boolean hasPlayer(Player player) {
        WorldPartition.assertOwner();
        return players.contains(player);
    }

    public static AutoPotionTaskManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AutoPotionTaskManager INSTANCE = new AutoPotionTaskManager();
    }
}
