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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.pet.PetBags;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.util.PacketLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Every refusal is told: the client waits for an answer. */
@Slf4j
@Component
class UsePetItemHandler implements ContextCommandHandler<Player, UsePetItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, UsePetItem command) {
        final Pet pet = PetBags.petOf(player);
        if (pet == null) {
            return;
        }
        final Item item = pet.getInventory().getItemByObjectId(command.itemHandle());
        if (item == null || !player.getClient().getFloodProtectors().admits(PacketLimit.USE_ITEM)) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (!item.getTemplate().isForNpc()) {
            PetBags.refuse(player, MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
        } else if (player.isAlikeDead() || pet.isDead()) {
            tell(player, MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS, item);
            player.tell(ActionCancelled.INSTANCE);
        } else if (item.getReuseDelay() > 0 && Cooldowns.leftMillis(pet, item) > 0) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (!item.isEquipped() && !item.getTemplate().checkCondition(pet, pet, true)) {
            // It has said why.
            player.tell(ActionCancelled.INSTANCE);
        } else if (item.isEquipable()) {
            equip(player, pet, item);
        } else {
            use(player, pet, item);
        }
    }

    private static void equip(Player player, Pet pet, Item item) {
        if (!item.getTemplate().isConditionAttached()) {
            PetBags.refuse(player, MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
            return;
        }
        if (item.isEquipped()) {
            pet.getInventory().unEquipItemInSlot(item.getLocationSlot());
            tell(player, MessageKey.YOUR_PET_TOOK_OFF_S1, item);
        } else {
            pet.getInventory().equipItem(item);
            tell(player, MessageKey.YOUR_PET_PUT_ON_S1, item);
        }
        pet.updateAndBroadcastStatus();
    }

    private static void use(Player player, Pet pet, Item item) {
        final IItemHandler handler = ItemHandler.getInstance().getHandler(item.getEtcItem());
        if (handler == null) {
            log.warn("There is no handler for the item {} of a pet", item.getId());
            PetBags.refuse(player, MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
            return;
        }
        if (!handler.onItemUse(pet, item, false)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (item.getReuseDelay() > 0) {
            Cooldowns.start(pet, item, item.getReuseDelay());
        }
        pet.updateAndBroadcastStatus();
    }

    private static void tell(Player player, MessageKey message, Item item) {
        player.tell(MessageShown.builder(message).item(item.getId()).build());
    }
}
