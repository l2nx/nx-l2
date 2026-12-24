/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.ItemType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.GameContexts;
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
        if (command.itemTemplateIds().isEmpty()
                || (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP && (player.getKarma() > 0))) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final BuyListHolder list = BuyListData.getInstance().getBuyList(command.listId());
        if (list == null) {
            punish(player, "the list " + command.listId());
        } else if (NpcServices.admits(player, NpcService.EQUIPMENT_PREVIEW, npc -> list.isNpcAllowed(npc.getId()))) {
            tryOn(player, list, command.itemTemplateIds());
        }
    }

    private static void tryOn(Player player, BuyListHolder list, List<Integer> itemTemplateIds) {
        final Map<Integer, Integer> worn = new HashMap<>();
        for (int itemTemplateId : itemTemplateIds) {
            final Product product = list.getProductByItemId(itemTemplateId);
            if (product == null) {
                punish(player, "the item " + itemTemplateId + " of the list " + list.getListId());
                return;
            }
            final ItemTemplate item = product.getItem();
            final int slot = BodyPart.getPaperdollIndex(item.getBodyPart());
            if ((slot < 0) || !isMadeFor(player, item)) {
                continue;
            }
            if (worn.putIfAbsent(slot, itemTemplateId) != null) {
                player.tell(MessageKey.YOU_CAN_NOT_TRY_THOSE_ITEMS_ON_AT_THE_SAME_TIME);
                return;
            }
        }
        if (worn.isEmpty()
                || !Items.charge(
                        ItemProcessType.FEE,
                        player,
                        Inventory.ADENA_ID,
                        (long) GeneralConfig.WEAR_PRICE * worn.size(),
                        NpcServices.npcOf(player, NpcService.EQUIPMENT_PREVIEW))) {
            return;
        }

        player.tell(new TriedOnShown(worn));
        WorldPartition.loop().schedule(() -> takeOff(player), GeneralConfig.WEAR_DELAY, TimeUnit.SECONDS);
    }

    /** TODO: a Kamael is refused the three weapons of its own race, the reverse of what it may wield. */
    private static boolean isMadeFor(Player player, ItemTemplate item) {
        if (player.getRace() != Race.KAMAEL) {
            return true;
        }
        final ItemType type = item.getItemType();
        return switch (item) {
            case Weapon _ ->
                (type != WeaponType.NONE)
                        && (type != WeaponType.RAPIER)
                        && (type != WeaponType.CROSSBOW)
                        && (type != WeaponType.ANCIENTSWORD);
            case Armor _ -> (type != ArmorType.HEAVY) && (type != ArmorType.MAGIC);
            default -> true;
        };
    }

    private static void takeOff(Player player) {
        player.tell(MessageKey.YOU_ARE_NO_LONGER_TRYING_ON_EQUIPMENT_2);
        player.updateUserInfo();
    }

    private static void punish(Player player, String what) {
        PunishmentManager.handleIllegalPlayerAction(
                player,
                "Character " + player.getName() + " of account " + player.getAccountName() + " tried on " + what,
                GeneralConfig.DEFAULT_PUNISH);
    }
}
