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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.config.custom.BankingConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.view.MessageShown;
import java.util.List;

/**
 * This class trades Gold Bars for Adena and vice versa.
 * @author Ahmed, CostyKiller, Mobius
 */
public class Banking implements IVoicedCommandHandler {
    private static final String[] VOICED_COMMANDS = {"bank", "withdraw", "deposit"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        final String goldBarText = "Gold " + (BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT > 1 ? "Bars" : "Bar");

        if (command.equals("bank")) {
            activeChar.sendMessage("Use .deposit to convert " + BankingConfig.BANKING_SYSTEM_ADENA_COUNT + " Adena to "
                    + BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT + " " + goldBarText + ".");
            activeChar.sendMessage("Use .withdraw to convert " + BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT + " "
                    + goldBarText + " to " + BankingConfig.BANKING_SYSTEM_ADENA_COUNT + " Adena.");
        } else if (command.equals("deposit")) {
            final PlayerInventory inventory = activeChar.getInventory();
            final long currentAdena = inventory.getInventoryItemCount(Inventory.ADENA_ID, 0);
            if (currentAdena >= BankingConfig.BANKING_SYSTEM_ADENA_COUNT) {
                if (!convert(
                        activeChar,
                        Transfer.take(Inventory.ADENA_ID, BankingConfig.BANKING_SYSTEM_ADENA_COUNT, inventory),
                        Transfer.give(3470, BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT, inventory))) {
                    return false;
                }

                activeChar.sendMessage("Successfully converted " + BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT + " "
                        + goldBarText + " into " + BankingConfig.BANKING_SYSTEM_ADENA_COUNT + " Adena.");
            } else {
                final long needed = BankingConfig.BANKING_SYSTEM_ADENA_COUNT - currentAdena;
                activeChar.sendMessage("You don't have enough Adena to convert to " + goldBarText + ".");
                activeChar.sendMessage("You need " + BankingConfig.BANKING_SYSTEM_ADENA_COUNT
                        + " Adena but you only have " + currentAdena + ". You need " + needed + " more.");
            }
        } else if (command.equals("withdraw")) {
            final PlayerInventory inventory = activeChar.getInventory();
            final long currentBars = inventory.getInventoryItemCount(3470, 0);
            if (currentBars >= BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT) {
                if (!convert(
                        activeChar,
                        Transfer.take(3470, BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT, inventory),
                        Transfer.give(Inventory.ADENA_ID, BankingConfig.BANKING_SYSTEM_ADENA_COUNT, inventory))) {
                    return false;
                }

                activeChar.sendMessage("Successfully converted " + BankingConfig.BANKING_SYSTEM_ADENA_COUNT
                        + " Adena to " + BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT + " " + goldBarText + ".");
            } else {
                final long needed = BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT - currentBars;
                activeChar.sendMessage("You don't have enough Gold Bars to convert to Adena.");
                activeChar.sendMessage("You need " + BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT + " " + goldBarText
                        + " but you only have " + currentBars + ". You need " + needed + " more.");
            }
        }

        return true;
    }

    private static boolean convert(Player player, Transfer price, Transfer goods) {
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.COMPENSATE, List.of(price, goods), player, null);
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message()));
        }
        return refusal == null;
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
