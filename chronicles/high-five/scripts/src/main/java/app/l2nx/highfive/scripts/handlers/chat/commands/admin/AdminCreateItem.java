/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.EnchantItemGroupsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.view.InventoryInspected;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.function.Consumer;

/**
 * This class handles following admin commands: - itemcreate = show menu - create_item <id> [num] = creates num items with respective id, if num is not specified, assumes 1.
 * @version $Revision: 1.2.2.2.2.3 $ $Date: 2005/04/11 10:06:06 $
 */
public class AdminCreateItem implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_itemcreate",
        "admin_create_item",
        "admin_create_coin",
        "admin_give_item_target",
        "admin_give_item_to_all",
        "admin_delete_item",
        "admin_use_item"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.equals("admin_itemcreate")) {
            AdminHtml.showAdminHtml(activeChar, "itemcreation.htm");
        } else if (command.startsWith("admin_create_item")) {
            try {
                final String val = command.substring(17);
                final StringTokenizer st = new StringTokenizer(val);
                if (st.countTokens() >= 2) {
                    final String id = st.nextToken();
                    final int idval = Integer.parseInt(id);
                    final String num = st.nextToken();
                    final long numval = Long.parseLong(num);
                    if (st.hasMoreTokens()) {
                        final String enchant = st.nextToken();
                        final int enchantval = Integer.parseInt(enchant);
                        createItem(activeChar, activeChar, idval, numval, enchantval);
                    } else {
                        createItem(activeChar, activeChar, idval, numval);
                    }
                } else if (st.countTokens() == 1) {
                    final String id = st.nextToken();
                    final int idval = Integer.parseInt(id);
                    createItem(activeChar, activeChar, idval, 1);
                } else {
                    activeChar.sendSysMessage("Usage: //create_item <itemId> [amount]");
                }
            } catch (NumberFormatException nfe) {
                activeChar.sendSysMessage("Specify a valid number.");
            }

            AdminHtml.showAdminHtml(activeChar, "itemcreation.htm");
        } else if (command.startsWith("admin_create_coin")) {
            try {
                final String val = command.substring(17);
                final StringTokenizer st = new StringTokenizer(val);
                if (st.countTokens() == 2) {
                    final String name = st.nextToken();
                    final int idval = getCoinId(name);
                    if (idval > 0) {
                        final String num = st.nextToken();
                        final long numval = Long.parseLong(num);
                        createItem(activeChar, activeChar, idval, numval);
                    }
                } else if (st.countTokens() == 1) {
                    final String name = st.nextToken();
                    final int idval = getCoinId(name);
                    createItem(activeChar, activeChar, idval, 1);
                } else {
                    activeChar.sendSysMessage("Usage: //create_coin <name> [amount]");
                }
            } catch (NumberFormatException nfe) {
                activeChar.sendSysMessage("Specify a valid number.");
            }

            AdminHtml.showAdminHtml(activeChar, "itemcreation.htm");
        } else if (command.startsWith("admin_give_item_target")) {
            try {
                final WorldObject target = activeChar.getTarget();
                if ((target == null) || !target.isPlayer()) {
                    activeChar.sendSysMessage("Invalid target.");
                    return false;
                }

                final String val = command.substring(22);
                final StringTokenizer st = new StringTokenizer(val);
                if (st.countTokens() == 2) {
                    final String id = st.nextToken();
                    final int idval = Integer.parseInt(id);
                    final String num = st.nextToken();
                    final long numval = Long.parseLong(num);
                    createItem(activeChar, target.asPlayer(), idval, numval);
                } else if (st.countTokens() == 1) {
                    final String id = st.nextToken();
                    final int idval = Integer.parseInt(id);
                    createItem(activeChar, target.asPlayer(), idval, 1);
                } else {
                    activeChar.sendSysMessage("Usage: //give_item_target <itemId> [amount]");
                }
            } catch (NumberFormatException nfe) {
                activeChar.sendSysMessage("Specify a valid number.");
            }

            AdminHtml.showAdminHtml(activeChar, "itemcreation.htm");
        } else if (command.startsWith("admin_give_item_to_all")) {
            return giveToAll(activeChar, command.substring(22));
        } else if (command.startsWith("admin_delete_item")) {
            return deleteItem(activeChar, command.substring(17));
        } else if (command.startsWith("admin_use_item")) {
            return useItem(activeChar, command.substring(14));
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of(
                "admin_create_item",
                "admin_create_coin",
                "admin_give_item_target",
                "admin_give_item_to_all",
                "admin_delete_item",
                "admin_use_item");
    }

    private static boolean giveToAll(Player activeChar, String arguments) {
        final String val = arguments.trim();
        final StringTokenizer st = new StringTokenizer(val);
        final int idval;
        long numval = 1;
        try {
            if (st.countTokens() == 2) {
                idval = Integer.parseInt(st.nextToken());
                numval = Long.parseLong(st.nextToken());
            } else {
                idval = Integer.parseInt(val);
            }
        } catch (NumberFormatException e) {
            activeChar.sendSysMessage("Usage: //give_item_to_all <itemId> [amount]");
            return false;
        }

        final ItemTemplate template = ItemData.getInstance().getTemplate(idval);
        if (template == null) {
            activeChar.sendSysMessage("This item doesn't exist.");
            return false;
        }

        if (!isCreatable(activeChar, template, numval)) {
            return false;
        }

        giveToAll(activeChar, template, numval);
        return true;
    }

    private static boolean deleteItem(Player activeChar, String arguments) {
        final String val = arguments.trim();
        final StringTokenizer st = new StringTokenizer(val);
        final int idval;
        long numval = 1;
        try {
            if (st.countTokens() == 2) {
                idval = Integer.parseInt(st.nextToken());
                numval = Long.parseLong(st.nextToken());
            } else {
                idval = Integer.parseInt(val);
            }
        } catch (NumberFormatException e) {
            activeChar.sendSysMessage("Usage: //delete_item <objectId> [count]");
            return false;
        }

        final Item item = LiveItems.find(idval);
        if (item == null) {
            activeChar.sendSysMessage("There is no such item.");
            return false;
        }
        final int ownerId = item.getOwnerId();
        if (ownerId > 0) {
            final Player player = World.getPlayer(ownerId);
            if (player == null) {
                activeChar.sendSysMessage("Player is not online.");
                return false;
            }

            ValueDeed.changes(player);
            if (numval == 0) {
                numval = item.getCount();
            }

            if ((numval < 0)
                    || !ItemTransfers.take(
                            ItemProcessType.DESTROY, player.getInventory(), item, numval, activeChar, null)) {
                activeChar.sendSysMessage("The player does not hold that many.");
                return false;
            }

            activeChar.tell(InventoryInspected.of(player));
            activeChar.sendSysMessage("Item deleted.");
        } else {
            activeChar.sendSysMessage("Item doesn't have owner.");
            return false;
        }

        return true;
    }

    private static boolean useItem(Player activeChar, String arguments) {
        final int idval;
        try {
            idval = Integer.parseInt(arguments.trim());
        } catch (NumberFormatException e) {
            activeChar.sendSysMessage("Usage: //use_item <objectId>");
            return false;
        }
        final Item item = LiveItems.find(idval);
        if (item == null) {
            activeChar.sendSysMessage("There is no such item.");
            return false;
        }
        final int ownerId = item.getOwnerId();
        if (ownerId > 0) {
            final Player player = World.getPlayer(ownerId);
            if (player == null) {
                activeChar.sendSysMessage("Player is not online.");
                return false;
            }

            ValueDeed.changes(player);
            if (item.isEquipable()) {
                player.useEquippableItem(item, false);
            } else {
                final IItemHandler handler = ItemHandler.getInstance().getHandler(item.getEtcItem());
                if (handler != null) {
                    handler.onItemUse(player, item, false);
                }
            }
            if (player.isCastingNow() || player.isCastingSimultaneouslyNow()) {
                ValueDeed.add("the item is used up and works later, when its cast ends");
            }

            activeChar.tell(InventoryInspected.of(player));
        } else {
            activeChar.sendSysMessage("Item doesn't have owner.");
            return false;
        }

        return true;
    }

    private static void giveToAll(Player activeChar, ItemTemplate template, long count) {
        final Consumer<String> audit = ValueDeed.answerLater();
        final List<String> served = new ArrayList<>();
        final List<String> without = new ArrayList<>();
        Crowd.<Player>each(
                Kind.LOOT,
                World.getPlayers(),
                player -> {
                    if ((player == activeChar)
                            || !player.isOnline()
                            || (player.getClient() == null)
                            || player.getClient().isDetached()) {
                        return;
                    }
                    if (give(activeChar, player, template.getId(), count) < count) {
                        without.add(player.getName());
                        return;
                    }
                    player.sendMessage("Admin spawned " + count + " " + template.getName() + " in your inventory.");
                    served.add(player.getName());
                },
                () -> {
                    activeChar.sendMessage(served.size() + " players rewarded with " + template.getName());
                    audit.accept("item %d, %d each, to %d players, not or not all of it to %s"
                            .formatted(template.getId(), count, served.size(), without));
                });
    }

    /** Tells the GM why not. */
    private static boolean isCreatable(Player activeChar, ItemTemplate template, long count) {
        if (count < 1) {
            activeChar.sendSysMessage("The count must be at least 1.");
            return false;
        }

        if ((count > 10) && !template.isStackable()) {
            activeChar.sendSysMessage("This item does not stack - Creation aborted.");
            return false;
        }

        return true;
    }

    private void createItem(Player activeChar, Player target, int id, long num) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(id);
        if (template == null) {
            activeChar.sendSysMessage("This item doesn't exist.");
            return;
        }

        if (!isCreatable(activeChar, template, num)) {
            return;
        }

        ValueDeed.changes(target);
        final long arrived = give(activeChar, target, id, num);
        if (activeChar != target) {
            target.sendMessage("Admin spawned " + arrived + " " + template.getName() + " in your inventory.");
        }

        target.getInventory().show(false);

        activeChar.sendSysMessage("You have spawned " + arrived + " " + template.getName() + "(" + id + ") in "
                + target.getName() + " inventory.");
    }

    private void createItem(Player activeChar, Player target, int id, long num, int enchant) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(id);
        if (template == null) {
            activeChar.sendSysMessage("This item doesn't exist.");
            return;
        }

        if (!isCreatable(activeChar, template, num)) {
            return;
        }

        ValueDeed.changes(target);
        final long before = countHeld(target, id);
        final long portion = template.isStackable() ? num : 1;
        boolean enchanted = false;
        for (long given = 0; given < num; given += portion) {
            final Item item = ItemTransfers.give(ItemProcessType.REWARD, target, id, portion, activeChar);
            if ((item != null) && item.isEnchantable() && (enchant > 0)) {
                item.setEnchantLevel(
                        GameSettings.ENCHANT.get().overEnchantedTakenAway()
                                ? Math.min(enchant, getMaxEnchant(item))
                                : enchant);
                enchanted = true;
            }
        }
        final long arrived = countHeld(target, id) - before;
        if (!enchanted) {
            activeChar.sendMessage("This item is not enchantable, no enchant applied.");
        }

        if (activeChar != target) {
            target.sendMessage("Admin spawned " + arrived + " " + template.getName() + " in your inventory.");
        }

        target.getInventory().show(false);

        activeChar.sendSysMessage("You have spawned " + arrived + " " + template.getName() + "(" + id + ") in "
                + target.getName() + " inventory.");
    }

    /** @return how many have arrived: adena above the limit are lost */
    private static long give(Player activeChar, Player target, int id, long count) {
        final long before = countHeld(target, id);
        ItemTransfers.give(ItemProcessType.REWARD, target, id, count, activeChar);
        return countHeld(target, id) - before;
    }

    /** With the pending stacks: what is given merges into them too. */
    private static long countHeld(Player target, int id) {
        final List<Item> items = new ArrayList<>();
        target.getInventory().collectItemsIncludingPending(items, item -> item.getId() == id);
        return items.stream().mapToLong(Item::getCount).sum();
    }

    public int getMaxEnchant(Item itemInstance) {
        if (itemInstance.isWeapon()) {
            return EnchantItemGroupsData.getInstance().getMaxWeaponEnchant();
        } else if (itemInstance.getTemplate().getType2() == ItemTemplate.TYPE2_ACCESSORY) {
            return EnchantItemGroupsData.getInstance().getMaxAccessoryEnchant();
        } else {
            return EnchantItemGroupsData.getInstance().getMaxArmorEnchant();
        }
    }

    private int getCoinId(String name) {
        int id;
        if (name.equalsIgnoreCase("adena")) {
            id = 57;
        } else if (name.equalsIgnoreCase("ancientadena")) {
            id = 5575;
        } else if (name.equalsIgnoreCase("festivaladena")) {
            id = 6673;
        } else if (name.equalsIgnoreCase("blueeva")) {
            id = 4355;
        } else if (name.equalsIgnoreCase("goldeinhasad")) {
            id = 4356;
        } else if (name.equalsIgnoreCase("silvershilen")) {
            id = 4357;
        } else if (name.equalsIgnoreCase("bloodypaagrio")) {
            id = 4358;
        } else if (name.equalsIgnoreCase("fantasyislecoin")) {
            id = 13067;
        } else {
            id = 0;
        }

        return id;
    }
}
