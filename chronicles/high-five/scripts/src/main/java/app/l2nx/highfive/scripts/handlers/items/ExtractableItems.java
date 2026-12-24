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
package app.l2nx.highfive.scripts.handlers.items;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ExtractableProduct;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.scripts.ScriptText;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.random.RandomGenerator;
import lombok.extern.slf4j.Slf4j;

/**
 * Extractable Items handler.
 * @author HorridoJoho, Mobius
 */
@Slf4j
public class ExtractableItems implements IItemHandler {
    @Override
    public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
        if (!playable.isPlayer()) {
            playable.tell(MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
            return false;
        }

        final EtcItem etcitem = (EtcItem) item.getTemplate();
        final List<ExtractableProduct> exitems = etcitem.getExtractableItems();
        if (exitems == null) {
            log.info("No extractable data defined for {}", etcitem);
            return false;
        }

        final Player player = playable.asPlayer();
        if (!player.isInventoryUnder80(false)) {
            player.tell(ScriptText.EXTRACT_NO_ROOM);
            return false;
        }

        // destroy item
        app.l2nx.highfive.partition.WorldPartition.loop().schedule(() -> Items.charge(ItemProcessType.FEE, player, item, 1, player), 3, java.util.concurrent.TimeUnit.SECONDS);

        final RandomGenerator random = ClockBridge.random();
        final Map<Item, Long> extractedItems = new HashMap<>();
        final int least = etcitem.getExtractableCountMin();
        final int most = etcitem.getExtractableCountMax();
        do {
            for (ExtractableProduct product : exitems) {
                if ((most > 0) && (extractedItems.size() == most)) {
                    break;
                }

                if (random.nextInt(100000) > product.getChance()) {
                    continue;
                }

                final boolean repeated =
                        extractedItems.keySet().stream().anyMatch(extracted -> extracted.getId() == product.getId());
                if (!repeated || (least == 0) || (exitems.size() < most)) {
                    extract(player, item, product, extractedItems);
                }
            }
        } while (extractedItems.size() < least);

        if (extractedItems.isEmpty()) {
            player.tell(MessageKey.THERE_WAS_NOTHING_FOUND_INSIDE);
        }

        for (Entry<Item, Long> entry : extractedItems.entrySet()) {
            sendMessage(player, entry.getKey(), entry.getValue().longValue());
        }

        return true;
    }

    private static void extract(Player player, Item from, ExtractableProduct product, Map<Item, Long> extractedItems) {
        final RandomGenerator random = ClockBridge.random();
        final long min = (long) (product.getMin() * RatesConfig.RATE_EXTRACTABLE);
        final long max = (long) (product.getMax() * RatesConfig.RATE_EXTRACTABLE);
        final long amount = (max > min) ? random.nextLong(min, max + 1) : min;
        final ItemTemplate template = ItemData.getInstance().getTemplate(product.getId());
        if (template == null) {
            log.warn("Could not find {} product template with id {}!", from, product.getId());
            return;
        }

        final long piece = template.isStackable() ? amount : 1;
        for (long left = amount; left > 0; left -= piece) {
            final Item newItem = ItemTransfers.give(ItemProcessType.REWARD, player, product.getId(), piece, player);
            if (product.getMaxEnchant() > 0) {
                newItem.setEnchantLevel(
                        product.getMinEnchant() < product.getMaxEnchant()
                                ? random.nextInt(product.getMinEnchant(), product.getMaxEnchant() + 1)
                                : product.getMinEnchant());
            }
            extractedItems.merge(newItem, piece, Long::sum);
        }
    }

    private void sendMessage(Player player, Item item, long count) {
        final MessageShownBuilder sm;
        if (count > 1) {
            sm = MessageShown.builder(MessageKey.YOU_HAVE_OBTAINED_S2_S1);
            sm.item(item.getId());
            sm.number(count);
        } else if (item.isEnchanted()) {
            sm = MessageShown.builder(MessageKey.YOU_HAVE_OBTAINED_A_S1_S2);
            sm.number(item.getEnchantLevel());
            sm.item(item.getId());
        } else {
            sm = MessageShown.builder(MessageKey.YOU_HAVE_OBTAINED_S1);
            sm.item(item.getId());
        }

        player.tell(sm.build());
    }
}
