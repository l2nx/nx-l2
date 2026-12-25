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
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.inventory.EquipChecks;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.shop.BuyListData;
import app.l2nx.highfive.shop.BuyListHolder;
import app.l2nx.highfive.shop.Product;
import app.l2nx.highfive.shop.ShopSettings;
import app.l2nx.highfive.shop.view.TriedOnShown;
import app.l2nx.highfive.util.PacketLimit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
class TryOnItemsHandler implements ContextCommandHandler<Player, TryOnItems> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, TryOnItems command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.PREVIEWING_TOO_FAST);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!player.getAccessLevel().allowTransaction()) {
            player.tell(ServerText.TRANSACTIONS_DISABLED);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (command.itemTemplateIds().isEmpty() || (!GameSettings.KARMA.get().shops() && (Karma.of(player) > 0))) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final BuyListHolder list = BuyListData.getInstance().getBuyList(command.listId());
        if (list == null) {
            RefusalLog.write(player, ImpossibleRequest.TRY_ON, "the list " + command.listId());
        } else if (NpcServices.admits(player, NpcService.EQUIPMENT_PREVIEW, npc -> list.isNpcAllowed(npc.getId()))) {
            tryOn(player, list, command.itemTemplateIds());
        }
    }

    private static void tryOn(Player player, BuyListHolder list, List<Integer> itemTemplateIds) {
        final Map<Integer, Integer> worn = new HashMap<>();
        for (int itemTemplateId : itemTemplateIds) {
            final Product product = list.getProductByItemId(itemTemplateId);
            if (product == null) {
                RefusalLog.write(
                        player,
                        ImpossibleRequest.TRY_ON,
                        "the item " + itemTemplateId + " of the list " + list.getListId());
                return;
            }
            final ItemTemplate item = product.getItem();
            final int slot = BodyPart.getPaperdollIndex(item.getBodyPart());
            if ((slot < 0) || !EquipChecks.fitsRace(player.getRace(), item)) {
                continue;
            }
            if (worn.putIfAbsent(slot, itemTemplateId) != null) {
                player.tell(MessageKey.YOU_CAN_NOT_TRY_THOSE_ITEMS_ON_AT_THE_SAME_TIME);
                return;
            }
        }
        final ShopSettings.TryingOn tryingOn = GameSettings.SHOP.get().tryingOn();
        if (worn.isEmpty()
                || !Items.charge(
                        ItemProcessType.FEE,
                        player,
                        Inventory.ADENA_ID,
                        (long) tryingOn.price() * worn.size(),
                        NpcServices.npcOf(player, NpcService.EQUIPMENT_PREVIEW))) {
            return;
        }

        player.tell(new TriedOnShown(worn));
        WorldPartition.loop().schedule(() -> takeOff(player), tryingOn.lasts().toMillis(), TimeUnit.MILLISECONDS);
    }

    private static void takeOff(Player player) {
        player.tell(MessageKey.YOU_ARE_NO_LONGER_TRYING_ON_EQUIPMENT_2);
        player.updateUserInfo();
    }
}
