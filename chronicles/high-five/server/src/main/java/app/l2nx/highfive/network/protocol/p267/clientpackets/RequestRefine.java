/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.data.AugmentationData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVariationResult;
import app.l2nx.highfive.network.protocol.p267.serverpackets.InventoryUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;

/**
 * Format:(ch) dddd
 * @author -Wooden-
 */
public class RequestRefine extends AbstractRefinePacket {
    private int targetItemObjId;
    private int refinerItemObjId;
    private int gemStoneItemObjId;
    private long gemStoneCount;

    @Override
    protected void readImpl() {
        targetItemObjId = readInt();
        refinerItemObjId = readInt();
        gemStoneItemObjId = readInt();
        gemStoneCount = readLong();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // The flood limit comes first, so forged packets do not flood the log.
        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are doing that too fast.");
            player.sendPacket(new ExVariationResult(0, 0, 0));
            return;
        }

        if (!NpcServices.admits(player, NpcService.AUGMENT)) {
            player.sendPacket(new ExVariationResult(0, 0, 0));
            return;
        }

        final Item targetItem = player.getInventory().getItemByObjectId(targetItemObjId);
        if (targetItem == null) {
            return;
        }

        final Item refinerItem = player.getInventory().getItemByObjectId(refinerItemObjId);
        if (refinerItem == null) {
            return;
        }

        final Item gemStoneItem = player.getInventory().getItemByObjectId(gemStoneItemObjId);
        if (gemStoneItem == null) {
            return;
        }

        if (!isValid(player, targetItem, refinerItem, gemStoneItem)) {
            player.sendPacket(new ExVariationResult(0, 0, 0));
            player.sendPacket(SystemMessageId.AUGMENTATION_FAILED_DUE_TO_INAPPROPRIATE_CONDITIONS);
            return;
        }

        final LifeStone ls = getLifeStone(refinerItem.getId());
        if (ls == null) {
            return;
        }

        final int lifeStoneGrade = ls.getGrade();
        if (gemStoneCount != getGemStoneCount(targetItem.getTemplate().getCrystalType(), lifeStoneGrade)) {
            player.sendPacket(new ExVariationResult(0, 0, 0));
            player.sendPacket(SystemMessageId.AUGMENTATION_FAILED_DUE_TO_INAPPROPRIATE_CONDITIONS);
            return;
        }

        final int lifeStoneLevel = ls.getLevel();

        // unequip item
        if (targetItem.isEquipped()) {
            final InventoryUpdate iu = new InventoryUpdate();
            for (Item itm : player.getInventory().unEquipItemInSlotAndRecord(targetItem.getLocationSlot())) {
                iu.addModifiedItem(itm);
            }

            player.sendPacket(iu); // Sent inventory update for unequip instantly.
            player.broadcastUserInfo();
        }

        // consume the life stone
        if (!player.destroyItem(ItemProcessType.FEE, refinerItem, 1, null, false)) {
            return;
        }

        // consume the gemstones
        if (!player.destroyItem(ItemProcessType.FEE, gemStoneItem, gemStoneCount, null, false)) {
            return;
        }

        final Augmentation aug = AugmentationData.getInstance()
                .generateRandomAugmentation(
                        lifeStoneLevel,
                        lifeStoneGrade,
                        targetItem.getTemplate().getBodyPart(),
                        refinerItem.getId(),
                        targetItem);
        targetItem.setAugmentation(aug);

        final int stat12 = 0x0000FFFF & aug.getAugmentationId();
        final int stat34 = aug.getAugmentationId() >> 16;
        player.sendPacket(new ExVariationResult(stat12, stat34, 1));

        final InventoryUpdate iu = new InventoryUpdate();
        iu.addModifiedItem(targetItem);
        player.sendPacket(iu); // Sent inventory update for destruction instantly.

        final StatusUpdate su = new StatusUpdate(player);
        su.addAttribute(StatusUpdate.CUR_LOAD, player.getCurrentLoad());
        player.sendPacket(su);
    }
}
