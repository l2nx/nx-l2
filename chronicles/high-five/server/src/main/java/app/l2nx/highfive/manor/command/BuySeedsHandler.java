/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.manor.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
class BuySeedsHandler implements ContextCommandHandler<Player, BuySeeds> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, BuySeeds command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.BUYING_SEEDS_TOO_FAST);
            return;
        }
        // One move: the price, the seeds, the castle's treasury and its seed stock commit together.
        WorldPartition.writeBehind().move(() -> buy(player, command));
    }

    private static void buy(Player player, BuySeeds command) {
        final CastleManorManager manor = CastleManorManager.getInstance();
        final int castleId = command.castleId();
        final Castle castle = CastleManager.getInstance().getCastleById(castleId);
        final Npc manager = Talks.npcOf(player);
        if (manor.isUnderMaintenance()
                || (castle == null)
                || !(manager instanceof Merchant)
                || !manager.canInteract(player)
                || (manager.getTemplate().getParameters().getInt("manor_id", -1) != castleId)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>(command.lines().size() + 1);
        final Map<SeedProduction, Long> fromStock = new LinkedHashMap<>();
        long totalPrice = 0;
        for (BuySeeds.Line line : command.lines()) {
            final SeedProduction seed = manor.getSeedProduct(castleId, line.seedId(), false);
            if ((seed == null)
                    || (seed.getPrice() <= 0)
                    || (seed.getAmount() < line.count())
                    || (fromStock.merge(seed, line.count(), Long::sum) > seed.getAmount())
                    || ((PlayerConfig.MAX_ADENA / line.count()) < seed.getPrice())) {
                player.tell(ActionCancelled.INSTANCE);
                return;
            }

            totalPrice += seed.getPrice() * line.count();
            if (totalPrice > PlayerConfig.MAX_ADENA) {
                PunishmentManager.handleIllegalPlayerAction(
                        player,
                        "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                                + " tried to purchase over " + PlayerConfig.MAX_ADENA + " adena worth of goods.",
                        GeneralConfig.DEFAULT_PUNISH);
                player.tell(ActionCancelled.INSTANCE);
                return;
            }

            deal.add(Transfer.give(line.seedId(), line.count(), inventory));
        }

        deal.add(Transfer.take(Inventory.ADENA_ID, totalPrice, inventory));
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.BUY, deal, player, manager);
        if (refusal != null) {
            player.tell(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
            return;
        }

        fromStock.forEach(SeedProduction::decreaseAmount);
        castle.deposit(totalPrice);
        manor.joinMove(castleId);
        Items.tell(player, deal);
    }
}
