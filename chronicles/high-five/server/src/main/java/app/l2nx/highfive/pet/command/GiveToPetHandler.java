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
package app.l2nx.highfive.pet.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.pet.PetBags;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.List;
import org.springframework.stereotype.Component;

/** Every refusal is told: the client waits for an answer. */
@Component
class GiveToPetHandler implements ContextCommandHandler<Player, GiveToPet> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, GiveToPet command) {
        final Pet pet = PetBags.petOf(player);
        if (pet == null || !PetBags.mayMoveItems(player, ServerText.GIVING_TO_PET_TOO_FAST) || !mayGive(player)) {
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(command.itemHandle());
        if (item == null) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (command.count() < 1 || command.count() > item.getCount()) {
            PetBags.refuse(player, MessageKey.INCORRECT_ITEM_COUNT);
        } else if (!isForAPet(item)) {
            PetBags.refuse(player, MessageKey.YOUR_PET_CANNOT_CARRY_THIS_ITEM);
        } else if (pet.isDead()) {
            PetBags.refuse(
                    player,
                    MessageKey.YOUR_PET_IS_DEAD_AND_ANY_ATTEMPT_YOU_MAKE_TO_GIVE_IT_SOMETHING_GOES_UNRECOGNIZED);
        } else if (player.checkItemManipulation(command.itemHandle(), command.count(), "transfer") == null) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (ItemTransfers.transfer(
                        ItemProcessType.TRANSFER,
                        List.of(Transfer.of(item, command.count(), player.getInventory(), pet.getInventory())),
                        player,
                        pet)
                != null) {
            PetBags.refuse(player, MessageKey.YOUR_PET_CANNOT_CARRY_ANY_MORE_ITEMS);
        }
    }

    private static boolean mayGive(Player player) {
        if (Exchanges.isOpen(player) || PrivateStores.isOpen(player)) {
            player.tell(ServerText.CANNOT_GIVE_WHILE_TRADING);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE && Karma.of(player) > 0) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return true;
    }

    private static boolean isForAPet(Item item) {
        return !item.isAugmented()
                && !item.isHeroItem()
                && item.isDropable()
                && item.isDestroyable()
                && item.isTradeable();
    }
}
