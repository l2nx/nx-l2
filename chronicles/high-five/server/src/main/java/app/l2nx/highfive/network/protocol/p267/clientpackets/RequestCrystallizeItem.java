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
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;

/**
 * @version $Revision: 1.2.2.3.2.5 $ $Date: 2005/03/27 15:29:30 $
 */
public class RequestCrystallizeItem extends ClientPacket {
    private int objectId;
    private long count;

    @Override
    protected void readImpl() {
        objectId = readInt();
        count = readLong();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            // PacketLogger.finer("RequestCrystalizeItem: activeChar was null");
            return;
        }

        if (!getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.CRYSTALLIZING_TOO_FAST);
            return;
        }

        if (count < 1) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "[RequestCrystallizeItem] count <= 0! ban! oid: " + objectId + " owner: " + player.getName(),
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        if (PrivateStores.isOpen(player)) {
            player.tell(
                    MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
            return;
        }

        final int skillLevel = player.getSkillLevel(CommonSkill.CRYSTALLIZE.getId());
        if (skillLevel <= 0) {
            player.tell(MessageKey.YOU_MAY_NOT_CRYSTALLIZE_THIS_ITEM_YOUR_CRYSTALLIZATION_SKILL_LEVEL_IS_TOO_LOW);
            player.tell(ActionCancelled.INSTANCE);
            if ((player.getRace() != Race.DWARF)
                    && (player.getPlayerClass().getId() != 117)
                    && (player.getPlayerClass().getId() != 55)) {
                warn(
                        "Player {} used crystalize with classid: {}",
                        getClient(),
                        player.getPlayerClass().getId());
            }
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        if (inventory != null) {
            final Item item = inventory.getItemByObjectId(objectId);
            if ((item == null)
                    || item.isHeroItem()
                    || (!PlayerConfig.ALT_ALLOW_AUGMENT_DESTROY && item.isAugmented())) {
                player.tell(ActionCancelled.INSTANCE);
                return;
            }

            if (count > item.getCount()) {
                count = player.getInventory().getItemByObjectId(objectId).getCount();
            }
        }

        final Item itemToRemove = player.getInventory().getItemByObjectId(objectId);
        if ((itemToRemove == null) || itemToRemove.isShadowItem() || itemToRemove.isTimeLimitedItem()) {
            return;
        }

        if (!itemToRemove.getTemplate().isCrystallizable()
                || (itemToRemove.getTemplate().getCrystalCount() <= 0)
                || (itemToRemove.getTemplate().getCrystalType() == CrystalType.NONE)) {
            warn(
                    "{} ({}) tried to crystallize {}",
                    player.getName(),
                    player.getObjectId(),
                    itemToRemove.getTemplate().getId());
            return;
        }

        if (!player.getInventory().canManipulateWithItemId(itemToRemove.getId())) {
            player.tell(ServerText.CANNOT_USE_ITEM);
            return;
        }

        // Check if the char can crystallize items and return if false;
        boolean canCrystallize = true;

        switch (itemToRemove.getTemplate().getCrystalTypePlus()) {
            case C: {
                if (skillLevel <= 1) {
                    canCrystallize = false;
                }
                break;
            }
            case B: {
                if (skillLevel <= 2) {
                    canCrystallize = false;
                }
                break;
            }
            case A: {
                if (skillLevel <= 3) {
                    canCrystallize = false;
                }
                break;
            }
            case S: {
                if (skillLevel <= 4) {
                    canCrystallize = false;
                }
                break;
            }
        }

        if (!canCrystallize) {
            player.tell(MessageKey.YOU_MAY_NOT_CRYSTALLIZE_THIS_ITEM_YOUR_CRYSTALLIZATION_SKILL_LEVEL_IS_TOO_LOW);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final boolean worn = itemToRemove.isEquipped();
        final int enchantLevel = itemToRemove.getEnchantLevel();
        final int crystalId = itemToRemove.getTemplate().getCrystalItemId();
        final int crystalAmount = itemToRemove.getCrystalCount();
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.COMPENSATE,
                List.of(
                        Transfer.of(itemToRemove, count, player.getInventory(), null),
                        Transfer.give(crystalId, crystalAmount, player.getInventory())),
                player,
                null);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message()));
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        MessageShownBuilder sm;
        if (worn) {
            if (enchantLevel > 0) {
                sm = MessageShown.builder(MessageKey.THE_EQUIPMENT_S1_S2_HAS_BEEN_REMOVED);
                sm.number(enchantLevel);
                sm.item(itemToRemove.getId());
            } else {
                sm = MessageShown.builder(MessageKey.S1_HAS_BEEN_DISARMED);
                sm.item(itemToRemove.getId());
            }

            player.tell(sm.build());
        }

        sm = MessageShown.builder(MessageKey.S1_HAS_BEEN_CRYSTALLIZED);
        sm.item(itemToRemove.getId());
        player.tell(sm.build());
        player.getPort().emit(Items.earned(crystalId, crystalAmount));
        player.broadcastUserInfo();
    }
}
