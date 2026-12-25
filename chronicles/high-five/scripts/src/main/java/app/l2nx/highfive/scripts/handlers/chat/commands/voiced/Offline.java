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

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.OfflineTraderTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.trade.PrivateStores;

/**
 * @author Mobius
 */
public class Offline implements IVoicedCommandHandler {
    private static final String[] VOICED_COMMANDS = {"offline", "offlinetrade", "offline_trade"};

    @Override
    public boolean onCommand(String command, Player player, String target) {
        if (command.equals("offline") && isAllowedAtAll()) {
            if (!mayLeave(player)) {
                return false;
            }

            Questions.ask(
                    player,
                    Question.inWords("Do you wish to exit and continue trading?")
                            .asker(Offline.class)
                            .answered(yes -> {
                                if (yes) {
                                    leave(player);
                                }
                            })
                            .build());
        }

        return true;
    }

    private static boolean mayLeave(Player player) {
        if (!PrivateStores.isOpen(player)) {
            player.tell(MessageKey.PRIVATE_STORE_ALREADY_CLOSED);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (player.isInInstance() || Vehicle.isAboard(player) || !player.canLogout()) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return true;
    }

    private static boolean isAllowedAtAll() {
        return GameSettings.OFFLINE_TRADE.get().command()
                && (GameSettings.OFFLINE_TRADE.get().stores()
                        || GameSettings.OFFLINE_TRADE.get().workshops());
    }

    private static void leave(Player player) {
        if (!isAllowedAtAll() || !mayLeave(player)) {
            return;
        }

        player.removeFromBossZone();
        if (OlympiadManager.getInstance().isRegistered(player)) {
            OlympiadManager.getInstance().unRegisterNoble(player);
        }
        if (!OfflineTraderTable.getInstance().enteredOfflineMode(player)) {
            Disconnection.of(player.getClient(), player).storeAndCloseWith(WorldLeft.INSTANCE);
        }
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
