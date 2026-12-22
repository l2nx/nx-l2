/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.UniqueItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;

/**
 * @author l3x
 */
public class RequestProcureCropList extends ClientPacket {
    private static final int BATCH_LENGTH = 20;

    private List<CropHolder> items = null;

    @Override
    protected void readImpl() {
        final int count = readInt();
        if ((count <= 0) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            final int objId = readInt();
            final int itemId = readInt();
            final int manorId = readInt();
            final long cnt = readLong();
            if ((objId < 1) || (itemId < 1) || (manorId < 0) || (cnt < 0)) {
                items = null;
                return;
            }

            items.add(new CropHolder(objId, itemId, cnt, manorId));
        }
    }

    @Override
    protected void runImpl() {
        WorldPartition.writeBehind().move(this::sell);
    }

    // One move: the crops sold, the reward and the stock of every manor that bought them commit together.
    private void sell() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (items == null) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final CastleManorManager manor = CastleManorManager.getInstance();
        if (manor.isUnderMaintenance()) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final Npc manager = Talks.npcOf(player);
        if (!(manager instanceof Merchant) || !manager.canInteract(player)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final int castleId = manager.getCastle().getResidenceId();
        if (manager.getTemplate().getParameters().getInt("manor_id", -1) != castleId) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>(items.size() * 3);
        final Map<CropProcure, Long> bought = new LinkedHashMap<>();
        final Set<Integer> buyingManors = new HashSet<>();
        long fees = 0;
        for (CropHolder crop : items) {
            if (!isSellable(player, crop)
                    || (bought.merge(crop.getCropProcure(), crop.getCount(), Long::sum)
                            > crop.getCropProcure().getAmount())) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            if (crop.getRewardCount() < 1) {
                tellFailed(player, crop);
                return;
            }

            // Fee for selling to other manors.
            fees += (castleId == crop.getManorId()) ? 0 : (long) (crop.getPrice() * 0.05);
            deal.add(Transfer.of(inventory.getItemByObjectId(crop.getObjectId()), crop.getCount(), inventory, null));
            deal.add(Transfer.give(crop.getRewardId(), crop.getRewardCount(), inventory));
            buyingManors.add(crop.getManorId());
        }

        if (fees > 0) {
            deal.add(Transfer.take(Inventory.ADENA_ID, fees, inventory));
        }

        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.SELL, deal, player, manager);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
            return;
        }

        bought.forEach(CropProcure::decreaseAmount);
        for (int manorId : buyingManors) {
            manor.joinMove(manorId);
        }
        if (fees > 0) {
            final SystemMessage sm = new SystemMessage(SystemMessageId.S1_ADENA_DISAPPEARED);
            sm.addLong(fees);
            player.sendPacket(sm);
        }
        for (CropHolder crop : items) {
            player.getPort().emit(Items.lost(crop.getId(), crop.getCount()));
            player.getPort().emit(Items.earned(crop.getRewardId(), crop.getRewardCount()));
        }
    }

    private static boolean isSellable(Player player, CropHolder crop) {
        final Item item = player.getInventory().getItemByObjectId(crop.getObjectId());
        final CropProcure cp = crop.getCropProcure();
        return (item != null)
                && (item.getId() == crop.getId())
                && (item.getCount() >= crop.getCount())
                && (cp != null)
                && (cp.getAmount() >= crop.getCount());
    }

    private static void tellFailed(Player player, CropHolder crop) {
        final SystemMessage sm = new SystemMessage(SystemMessageId.FAILED_IN_TRADING_S2_OF_S1_CROPS);
        sm.addItemName(crop.getId());
        sm.addLong(crop.getCount());
        player.sendPacket(sm);
    }

    private class CropHolder extends UniqueItemHolder {
        @Getter
        private final int manorId;

        private CropProcure cp;
        private int rewardId = 0;

        public CropHolder(int objectId, int id, long count, int manorId) {
            super(id, objectId, count);
            this.manorId = manorId;
        }

        public long getPrice() {
            return getCount() * cp.getPrice();
        }

        /** 0 when the price does not pay a single one. */
        public long getRewardCount() {
            final long price = ItemData.getInstance().getTemplate(getRewardId()).getReferencePrice();
            return price == 0 ? 0 : getPrice() / price;
        }

        public CropProcure getCropProcure() {
            if (cp == null) {
                cp = CastleManorManager.getInstance().getCropProcure(manorId, getId(), false);
            }

            return cp;
        }

        public int getRewardId() {
            if (rewardId == 0) {
                rewardId = CastleManorManager.getInstance()
                        .getSeedByCrop(cp.getId())
                        .getReward(cp.getReward());
            }

            return rewardId;
        }
    }
}
