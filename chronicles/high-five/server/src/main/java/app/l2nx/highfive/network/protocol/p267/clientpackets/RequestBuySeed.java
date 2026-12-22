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

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author l3x
 */
public class RequestBuySeed extends ClientPacket {
    private static final int BATCH_LENGTH = 12;
    private int manorId;
    private List<ItemHolder> items = null;

    @Override
    protected void readImpl() {
        manorId = readInt();
        final int count = readInt();
        if ((count <= 0) || (count > PlayerConfig.MAX_ITEM_IN_PACKET) || ((count * BATCH_LENGTH) != remaining())) {
            return;
        }

        items = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            final int itemId = readInt();
            final long cnt = readLong();
            if ((cnt < 1) || (itemId < 1)) {
                items = null;
                return;
            }

            items.add(new ItemHolder(itemId, cnt));
        }
    }

    @Override
    protected void runImpl() {
        WorldPartition.writeBehind().move(this::buy);
    }

    // One move: the price, the seeds, the castle's treasury and its seed stock commit together.
    private void buy() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().canPerformTransaction()) {
            player.sendMessage("You are buying seeds too fast!");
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

        final Castle castle = CastleManager.getInstance().getCastleById(manorId);
        if (castle == null) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final Npc manager = Talks.npcOf(player);
        if (!(manager instanceof Merchant)
                || !manager.canInteract(player)
                || (manager.getTemplate().getParameters().getInt("manor_id", -1) != manorId)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>(items.size() + 1);
        final Map<SeedProduction, Long> sown = new LinkedHashMap<>();
        long totalPrice = 0;
        for (ItemHolder ih : items) {
            final SeedProduction sp = manor.getSeedProduct(manorId, ih.getId(), false);
            if ((sp == null)
                    || (sp.getPrice() <= 0)
                    || (sp.getAmount() < ih.getCount())
                    || (sown.merge(sp, ih.getCount(), Long::sum) > sp.getAmount())
                    || ((PlayerConfig.MAX_ADENA / ih.getCount()) < sp.getPrice())) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            totalPrice += (sp.getPrice() * ih.getCount());
            if (totalPrice > PlayerConfig.MAX_ADENA) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to purchase over " + PlayerConfig.MAX_ADENA + " adena worth of goods.",
                        GeneralConfig.DEFAULT_PUNISH);
                player.sendPacket(ActionFailed.STATIC_PACKET);
                return;
            }

            deal.add(Transfer.give(ih.getId(), ih.getCount(), inventory));
        }

        deal.add(Transfer.take(Inventory.ADENA_ID, totalPrice, inventory));
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.BUY, deal, player, manager);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
            return;
        }

        sown.forEach(SeedProduction::decreaseAmount);
        castle.deposit(totalPrice);
        manor.joinMove(manorId);
        for (ItemHolder seed : items) {
            player.getPort().emit(Items.earned(seed.getId(), seed.getCount()));
        }
        final SystemMessage sm = new SystemMessage(SystemMessageId.S1_ADENA_DISAPPEARED);
        sm.addLong(totalPrice);
        player.sendPacket(sm);
    }
}
