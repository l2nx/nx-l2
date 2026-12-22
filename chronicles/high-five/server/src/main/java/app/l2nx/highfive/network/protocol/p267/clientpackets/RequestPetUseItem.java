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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PetItemList;
import app.l2nx.highfive.skill.Cooldowns;

public class RequestPetUseItem extends ClientPacket {
    private int objectId;

    @Override
    protected void readImpl() {
        objectId = readInt();

        // TODO: implement me properly
        // readLong();
        // readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if ((player == null) || !player.hasPet()) {
            return;
        }

        if (!getClient().getFloodProtectors().canUseItem()) {
            return;
        }

        final Pet pet = player.getSummon().asPet();
        final Item item = pet.getInventory().getItemByObjectId(objectId);
        if (item == null) {
            return;
        }

        if (!item.getTemplate().isForNpc()) {
            player.tell(MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
            return;
        }

        if (player.isAlikeDead() || pet.isDead()) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.item(item.getId());
            player.tell(sm.build());
            return;
        }

        // If the item has reuse time and it has not passed.
        // Message from reuse delay must come from item.
        final int reuseDelay = item.getReuseDelay();
        if (reuseDelay > 0) {
            final long reuse = Cooldowns.leftMillis(pet, item);
            if (reuse > 0) {
                return;
            }
        }

        if (!item.isEquipped() && !item.getTemplate().checkCondition(pet, pet, true)) {
            return;
        }

        useItem(pet, item, player);
    }

    private void useItem(Pet pet, Item item, Player player) {
        if (item.isEquipable()) {
            if (!item.getTemplate().isConditionAttached()) {
                player.tell(MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
                return;
            }

            if (item.isEquipped()) {
                pet.getInventory().unEquipItemInSlot(item.getLocationSlot());
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOUR_PET_TOOK_OFF_S1);
                sm.item(item.getId());
                player.tell(sm.build());
            } else {
                pet.getInventory().equipItem(item);
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOUR_PET_PUT_ON_S1);
                sm.item(item.getId());
                player.tell(sm.build());
            }

            player.sendPacket(new PetItemList(pet.getInventory().getItems()));
            pet.updateAndBroadcastStatus();
        } else {
            final IItemHandler handler = ItemHandler.getInstance().getHandler(item.getEtcItem());
            if (handler != null) {
                if (handler.onItemUse(pet, item, false)) {
                    final int reuseDelay = item.getReuseDelay();
                    if (reuseDelay > 0) {
                        Cooldowns.start(pet, item, reuseDelay);
                    }

                    pet.updateAndBroadcastStatus();
                }
            } else {
                player.tell(MessageKey.THIS_PET_CANNOT_USE_THIS_ITEM);
                warn("No item handler registered for itemId: {}", item.getId());
            }
        }
    }
}
