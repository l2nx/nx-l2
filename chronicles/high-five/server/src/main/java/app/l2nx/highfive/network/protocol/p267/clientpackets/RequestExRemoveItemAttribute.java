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

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBaseAttributeCancelResult;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;

public class RequestExRemoveItemAttribute extends ClientPacket {
    private int objectId;
    private long price;
    private byte element;

    @Override
    protected void readImpl() {
        objectId = readInt();
        element = (byte) readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // The flood limit comes first, so forged packets do not flood the log.
        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!NpcServices.admits(player, NpcService.ATTRIBUTE_RELEASE)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final Item targetItem = player.getInventory().getItemByObjectId(objectId);
        if (targetItem == null) {
            return;
        }

        if (!targetItem.hasElementals() || (targetItem.getElemental(element) == null)) {
            return;
        }

        if (Items.charge(ItemProcessType.FEE, player, Inventory.ADENA_ID, getPrice(targetItem), player)) {
            if (targetItem.isEquipped()) {
                targetItem.getElemental(element).removeBonus(player);
            }

            targetItem.clearElementAttr(element);
            player.updateUserInfo();

            MessageShownBuilder sm;
            final byte realElement = targetItem.isArmor() ? Elementals.getOppositeElement(element) : element;
            if (targetItem.isEnchanted()) {
                if (targetItem.isArmor()) {
                    sm = MessageShown.builder(
                            MessageKey.S1_S2_S_S3_ATTRIBUTE_WAS_REMOVED_SO_RESISTANCE_TO_S4_WAS_DECREASED);
                } else {
                    sm = MessageShown.builder(MessageKey.S1_S2_S_S3_ATTRIBUTE_HAS_BEEN_REMOVED);
                }

                sm.number(targetItem.getEnchantLevel());
                sm.item(targetItem.getId());
                sm.element(realElement);
                if (targetItem.isArmor()) {
                    sm.element(Elementals.getOppositeElement(realElement));
                }
            } else {
                if (targetItem.isArmor()) {
                    sm = MessageShown.builder(
                            MessageKey.S1_S_S2_ATTRIBUTE_WAS_REMOVED_AND_RESISTANCE_TO_S3_WAS_DECREASED);
                } else {
                    sm = MessageShown.builder(MessageKey.S1_S_S2_ATTRIBUTE_HAS_BEEN_REMOVED);
                }

                sm.item(targetItem.getId());
                sm.element(realElement);
                if (targetItem.isArmor()) {
                    sm.element(Elementals.getOppositeElement(realElement));
                }
            }

            player.tell(sm.build());
            player.sendPacket(new ExBaseAttributeCancelResult(targetItem.getObjectId(), element));
        } else {
            player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_FUNDS_TO_CANCEL_THIS_ATTRIBUTE);
        }
    }

    private long getPrice(Item item) {
        switch (item.getTemplate().getCrystalType()) {
            case S: {
                if (item.getTemplate() instanceof Weapon) {
                    price = 50000;
                } else {
                    price = 40000;
                }
                break;
            }
            case S80: {
                if (item.getTemplate() instanceof Weapon) {
                    price = 100000;
                } else {
                    price = 80000;
                }
                break;
            }
            case S84: {
                if (item.getTemplate() instanceof Weapon) {
                    price = 200000;
                } else {
                    price = 160000;
                }
                break;
            }
        }

        return price;
    }
}
