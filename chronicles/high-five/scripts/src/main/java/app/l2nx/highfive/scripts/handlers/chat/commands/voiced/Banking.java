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
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;
import java.util.List;

/**
 * This class trades Gold Bars for Adena and vice versa.
 * @author Ahmed, CostyKiller, Mobius
 */
public class Banking implements IVoicedCommandHandler {
    private static final int GOLD_BAR_ID = 3_470;
    private static final String[] VOICED_COMMANDS = {"bank", "withdraw", "deposit"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        if (command.equals("bank")) {
            activeChar.tell(ServerTextShown.builder(ScriptText.HOW_TO_DEPOSIT)
                    .number(BankingConfig.BANKING_SYSTEM_ADENA_COUNT)
                    .number(BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT)
                    .item(GOLD_BAR_ID)
                    .build());
            activeChar.tell(ServerTextShown.builder(ScriptText.HOW_TO_WITHDRAW)
                    .number(BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT)
                    .item(GOLD_BAR_ID)
                    .number(BankingConfig.BANKING_SYSTEM_ADENA_COUNT)
                    .build());
        } else if (command.equals("deposit")) {
            final PlayerInventory inventory = activeChar.getInventory();
            final long currentAdena = inventory.getInventoryItemCount(Inventory.ADENA_ID, 0);
            if (currentAdena >= BankingConfig.BANKING_SYSTEM_ADENA_COUNT) {
                if (!convert(
                        activeChar,
                        Transfer.take(Inventory.ADENA_ID, BankingConfig.BANKING_SYSTEM_ADENA_COUNT, inventory),
                        Transfer.give(GOLD_BAR_ID, BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT, inventory))) {
                    return false;
                }

                activeChar.tell(ServerTextShown.builder(ScriptText.CONVERTED_BARS)
                        .number(BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT)
                        .item(GOLD_BAR_ID)
                        .number(BankingConfig.BANKING_SYSTEM_ADENA_COUNT)
                        .build());
            } else {
                final long needed = BankingConfig.BANKING_SYSTEM_ADENA_COUNT - currentAdena;
                activeChar.tell(ServerTextShown.builder(ScriptText.NOT_ENOUGH_ADENA_FOR)
                        .item(GOLD_BAR_ID)
                        .build());
                activeChar.tell(ServerTextShown.builder(ScriptText.ADENA_NEEDED)
                        .number(BankingConfig.BANKING_SYSTEM_ADENA_COUNT)
                        .number(currentAdena)
                        .number(needed)
                        .build());
            }
        } else if (command.equals("withdraw")) {
            final PlayerInventory inventory = activeChar.getInventory();
            final long currentBars = inventory.getInventoryItemCount(GOLD_BAR_ID, 0);
            if (currentBars >= BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT) {
                if (!convert(
                        activeChar,
                        Transfer.take(GOLD_BAR_ID, BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT, inventory),
                        Transfer.give(Inventory.ADENA_ID, BankingConfig.BANKING_SYSTEM_ADENA_COUNT, inventory))) {
                    return false;
                }

                activeChar.tell(ServerTextShown.builder(ScriptText.CONVERTED_ADENA)
                        .number(BankingConfig.BANKING_SYSTEM_ADENA_COUNT)
                        .number(BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT)
                        .item(GOLD_BAR_ID)
                        .build());
            } else {
                final long needed = BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT - currentBars;
                activeChar.tell(ScriptText.GOLD_BARS_NEEDED);
                activeChar.tell(ServerTextShown.builder(ScriptText.BARS_NEEDED)
                        .number(BankingConfig.BANKING_SYSTEM_GOLDBAR_COUNT)
                        .item(GOLD_BAR_ID)
                        .number(currentBars)
                        .number(needed)
                        .build());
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
