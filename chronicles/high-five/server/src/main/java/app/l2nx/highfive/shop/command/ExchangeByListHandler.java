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
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.MultisellGood;
import app.l2nx.highfive.shop.MultisellOffer;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopRefusal;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.shop.model.MultisellWindow;
import app.l2nx.highfive.util.PacketLimit;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ExchangeByListHandler implements ContextCommandHandler<Player, ExchangeByList> {
    private static final Comparator<Item> PLAIN_FIRST = Comparator.comparingInt(Item::getEnchantLevel)
            .thenComparing(Item::isAugmented)
            .thenComparing(Item::hasElementals);

    private final Multisells multisells;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ExchangeByList command) {
        // Only the click is ignored, the window stays good for the next one.
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.MULTISELL)) {
            player.tell(ServerText.BUYING_TOO_FAST);
            return;
        }
        final MultisellWindow window = multisells.windowForDeal(player, command.listId());
        if (window == null) {
            return;
        }
        final MultisellOffer offer = window.offers().stream()
                .filter(shown -> shown.entryId() == command.entryId())
                .findFirst()
                .orElse(null);
        if (offer == null) {
            RefusalLog.write(
                    player,
                    ShopRefusal.ITEM_NOT_IN_THE_LIST,
                    "entry " + command.entryId() + " of the multisell " + command.listId());
            multisells.showAnew(player, window);
        } else if (hasLostTheShownItem(player, offer)) {
            multisells.showAnew(player, window);
        } else if ((command.amount() > GameSettings.SHOP.get().mostPerExchange())
                || (!offer.stackable() && (command.amount() > 1))) {
            Shops.refuse(player, MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
        } else {
            final Exchange exchange = Exchange.builder()
                    .player(player)
                    .window(window)
                    .offer(offer)
                    .amount(command.amount())
                    .build();
            WorldPartition.writeBehind().move(exchange::run);
        }
    }

    /** Gone, worn, or changed since: the player would pay with something else than they see. */
    private static boolean hasLostTheShownItem(Player player, MultisellOffer offer) {
        return offer.price().stream()
                .map(MultisellGood::like)
                .filter(Objects::nonNull)
                .anyMatch(like -> {
                    final Item item = player.getInventory().getItemByObjectId(like.handle());
                    return (item == null) || item.isEquipped() || !looksLike(item, like);
                });
    }

    private static boolean looksLike(Item item, ItemView like) {
        final ItemView now = ItemViews.of(item);
        return (now.enchantLevel() == like.enchantLevel())
                && Objects.equals(now.augmentation(), like.augmentation())
                && Objects.equals(now.elements(), like.elements());
    }

    /** One deal, inside one move: the price, the products, the points and the tax of the castle commit together. */
    @Builder(toBuilder = true)
    private record Exchange(Player player, MultisellWindow window, MultisellOffer offer, long amount) {
        void run() {
            // Fame and PC cafe points are the character's own state, which no container change brings into the move.
            ItemHolding.link(player.getItemHolding(), null);
            for (MultisellGood product : offer.products()) {
                if ((product.points() != null) && !product.points().hasRoom(player)) {
                    refuse(ServerText.NO_ROOM_FOR_POINTS);
                    return;
                }
            }
            final Reference2LongMap<Item> taken = new Reference2LongLinkedOpenHashMap<>();
            for (MultisellGood good : offer.price()) {
                if (!plan(good, taken)) {
                    player.tell(ActionCancelled.INSTANCE);
                    return;
                }
            }

            final Npc npc = Multisells.npcOf(player, window);
            final Refusal refusal = ItemTransfers.transfer(ItemProcessType.BUY, deal(taken), player, npc);
            if (refusal != null) {
                Shops.refuse(player, refusal.message());
                return;
            }

            for (MultisellGood good : offer.price()) {
                if (good.points() != null) {
                    good.points().take(player, good.count() * amount);
                }
            }
            taken.reference2LongEntrySet()
                    .forEach(item -> player.tell(Items.lost(item.getKey().getId(), item.getLongValue())));
            for (MultisellGood product : offer.products()) {
                if (product.points() != null) {
                    product.points().give(player, product.count() * amount);
                } else {
                    tellEarned(product);
                }
            }
            player.getInventory().show(false);
            if (offer.tax() > 0) {
                npc.getCastle().depositTax(offer.tax() * amount);
            }
        }

        private List<Transfer> deal(Reference2LongMap<Item> taken) {
            final PlayerInventory inventory = player.getInventory();
            final List<Transfer> deal = new ArrayList<>();
            taken.reference2LongEntrySet()
                    .forEach(item -> deal.add(Transfer.of(item.getKey(), item.getLongValue(), inventory, null)));
            for (MultisellGood product : offer.products()) {
                if (product.points() == null) {
                    deal.add(Transfer.give(
                            product.itemTemplateId(), product.count() * amount, inventory, asShown(product)));
                }
            }
            return deal;
        }

        /**
         * Plans one kind of the price into {@code taken}: the shown item, or the plainest first; nothing the player wears.
         *
         * @return whether the player has it; if not they read what is missing
         */
        private boolean plan(MultisellGood good, Reference2LongMap<Item> taken) {
            // A line may name an item twice, two swords for a dual one.
            final long all = offer.price().stream()
                    .filter(another -> (another.itemTemplateId() == good.itemTemplateId())
                            && (another.points() == good.points())
                            && (another.enchantLevel() == good.enchantLevel()))
                    .mapToLong(MultisellGood::count)
                    .sum();
            if (all > (Integer.MAX_VALUE / amount)) {
                player.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
                return false;
            }
            if (good.points() != null) {
                final MessageKey obstacle = good.points().obstacle(player, all * amount);
                if (obstacle != null) {
                    player.tell(obstacle);
                }
                return obstacle == null;
            }

            final boolean spent = PlayerConfig.ALT_BLACKSMITH_USE_RECIPES || !good.kept();
            long missing = spent ? good.count() * amount : good.count();
            for (Item item : payable(good)) {
                final long part = Math.min(missing, item.getCount() - taken.getLong(item));
                if ((part > 0) && spent) {
                    taken.mergeLong(item, part, Long::sum);
                }
                missing -= part;
            }
            if (missing > 0) {
                player.tell(MessageShown.builder(MessageKey.S2_UNIT_S_OF_THE_ITEM_S1_IS_ARE_REQUIRED)
                        .item(good.itemTemplateId())
                        .number(spent ? all * amount : all)
                        .build());
            }
            return missing <= 0;
        }

        private List<Item> payable(MultisellGood good) {
            final PlayerInventory inventory = player.getInventory();
            if (good.like() != null) {
                return List.of(inventory.getItemByObjectId(good.like().handle()));
            }
            final List<Item> held = new ArrayList<>(
                    window.list().getMaintainEnchantment() || (good.enchantLevel() > 0)
                            ? inventory.getAllItemsByItemId(good.itemTemplateId(), good.enchantLevel(), false)
                            : inventory.getAllItemsByItemId(good.itemTemplateId(), false));
            held.sort(PLAIN_FIRST);
            return held;
        }

        /** The enchant the line shows, with the augmentation and attributes of the shown item. */
        private Consumer<Item> asShown(MultisellGood product) {
            if (product.like() == null) {
                return product.enchantLevel() == 0 ? null : made -> made.setEnchantLevel(product.enchantLevel());
            }

            // Read before the item goes.
            final Item shown =
                    player.getInventory().getItemByObjectId(product.like().handle());
            final Augmentation augmentation = shown.getAugmentation();
            final List<Elementals> attributes = shown.hasElementals() ? List.of(shown.getElementals()) : List.of();
            return made -> {
                if (augmentation != null) {
                    made.setAugmentation(new Augmentation(augmentation.getAugmentationId()));
                }
                attributes.forEach(attribute -> made.setElementAttr(attribute.getElement(), attribute.getValue()));
                made.setEnchantLevel(product.enchantLevel());
            };
        }

        private void tellEarned(MultisellGood product) {
            final long count = product.count() * amount;
            if ((count > 1) || !window.list().getMaintainEnchantment() || (product.enchantLevel() == 0)) {
                player.tell(Items.earned(product.itemTemplateId(), count));
                return;
            }
            player.tell(MessageShown.builder(MessageKey.ACQUIRED_S1_S2)
                    .number(product.enchantLevel())
                    .item(product.itemTemplateId())
                    .build());
        }

        private void refuse(ServerText reason) {
            player.tell(reason);
            player.tell(ActionCancelled.INSTANCE);
        }
    }
}
