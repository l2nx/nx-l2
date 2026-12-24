/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class SellCropsHandler implements ContextCommandHandler<Player, SellCrops> {
    private static final double FEE_OF_ANOTHER_MANOR = 0.05;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SellCrops command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.SELLING_CROPS_TOO_FAST);
            return;
        }
        // One move: the crops sold, the reward and the stock of every manor that bought them commit together.
        WorldPartition.writeBehind().move(() -> sell(player, command.lines()));
    }

    private static void sell(Player player, List<SellCrops.Line> lines) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        final Npc manager = Talks.npcOf(player);
        if (manor.isUnderMaintenance() || !(manager instanceof Merchant) || !manager.canInteract(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final int castleId = manager.getCastle().getResidenceId();
        if (manager.getTemplate().getParameters().getInt("manor_id", -1) != castleId) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>((lines.size() * 2) + 1);
        final Map<CropProcure, Long> bought = new LinkedHashMap<>();
        long fees = 0;
        for (SellCrops.Line line : lines) {
            final Item crops = inventory.getItemByObjectId(line.itemHandle());
            final CropProcure wanted = manor.getCropProcure(line.castleId(), line.cropId(), false);
            if ((crops == null)
                    || (crops.getId() != line.cropId())
                    || (crops.getCount() < line.count())
                    || (wanted == null)
                    || (wanted.getAmount() < line.count())
                    || (bought.merge(wanted, line.count(), Long::sum) > wanted.getAmount())) {
                player.tell(ActionCancelled.INSTANCE);
                return;
            }

            final long price = line.count() * wanted.getPrice();
            final int reward = manor.getSeedByCrop(line.cropId()).getReward(wanted.getReward());
            final long priceOfReward =
                    ItemData.getInstance().getTemplate(reward).getReferencePrice();
            // 0 when the price does not pay a single one.
            final long rewards = priceOfReward == 0 ? 0 : (price / priceOfReward);
            if (rewards < 1) {
                player.tell(MessageShown.builder(MessageKey.FAILED_IN_TRADING_S2_OF_S1_CROPS)
                        .item(line.cropId())
                        .number(line.count())
                        .build());
                return;
            }

            fees += (castleId == line.castleId()) ? 0 : (long) (price * FEE_OF_ANOTHER_MANOR);
            deal.add(Transfer.of(crops, line.count(), inventory, null));
            deal.add(Transfer.give(reward, rewards, inventory));
        }

        if (fees > 0) {
            deal.add(Transfer.take(Inventory.ADENA_ID, fees, inventory));
        }

        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.SELL, deal, player, manager);
        if (refusal != null) {
            player.tell(refusal.message(
                    fees > 0 ? MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA : MessageKey.INCORRECT_ITEM_COUNT));
            return;
        }

        bought.forEach(CropProcure::decreaseAmount);
        lines.forEach(line -> manor.joinMove(line.castleId()));
        Items.tell(player, deal);
    }
}
