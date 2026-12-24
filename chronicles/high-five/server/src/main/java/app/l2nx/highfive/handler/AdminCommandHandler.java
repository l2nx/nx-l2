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
package app.l2nx.highfive.handler;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.util.GMAudit;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class AdminCommandHandler implements IHandler<IAdminCommandHandler, String> {

    private final Map<String, IAdminCommandHandler> datatable;

    protected AdminCommandHandler() {
        datatable = new HashMap<>();
    }

    @Override
    public void registerHandler(IAdminCommandHandler handler) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A handler registration");
        for (String id : handler.getCommandList()) {
            datatable.put(id, handler);
        }
    }

    @Override
    public void removeHandler(IAdminCommandHandler handler) {
        WorldPartition.assertOwner();
        for (String id : handler.getCommandList()) {
            datatable.remove(id);
        }
    }

    /**
     * WARNING: Please use {@link #onCommand(Player, String, boolean)} instead.
     */
    @Override
    public IAdminCommandHandler getHandler(String adminCommand) {
        WorldPartition.assertOwner();
        String command = adminCommand;
        if (adminCommand.contains(" ")) {
            command = adminCommand.substring(0, adminCommand.indexOf(' '));
        }

        return datatable.get(command);
    }

    public void onCommand(Player player, String fullCommand, boolean useConfirm) {
        WorldPartition.assertOwner();
        if (!player.isGM()) {
            return;
        }

        final String command = fullCommand.split(" ")[0];
        final String commandNoPrefix = command.substring(6);
        final IAdminCommandHandler handler = getHandler(command);
        if (handler == null) {
            player.sendMessage("The command '" + commandNoPrefix + "' does not exist!");
            log.warn("No handler registered for admin command '{}'", command);
            return;
        }

        if (!AdminData.getInstance().hasAccess(command, player.getAccessLevel())) {
            player.tell(ServerText.NO_ACCESS_TO_COMMAND);
            if (handler.valueCommands().contains(command)) {
                ValueDeed.refused(player, fullCommand);
            }
            log.warn("{} tried to use admin command '{}', without proper access level!", player, command);
            return;
        }

        if (useConfirm && AdminData.getInstance().requireConfirm(command)) {
            Questions.ask(
                    player,
                    Question.inWords("Are you sure you want execute command '" + commandNoPrefix + "' ?")
                            .asker(AdminCommandHandler.class)
                            .answered(yes -> {
                                if (yes) {
                                    onCommand(player, fullCommand, false);
                                }
                            })
                            .build());
        } else {
            WorldPartition.loop().execute(() -> {
                // The right, or the player, may be gone since the command was queued.
                if (!player.isOnline()
                        || !player.isGM()
                        || !AdminData.getInstance().hasAccess(command, player.getAccessLevel())) {
                    return;
                }

                try {
                    if (GeneralConfig.GMAUDIT) {
                        final WorldObject target = player.getTarget();
                        GMAudit.logAction(
                                player.getName() + " [" + player.getObjectId() + "]",
                                fullCommand,
                                (target != null ? target.getName() : "no-target"));
                    }

                    if (handler.valueCommands().contains(command)) {
                        ValueDeed.run(
                                player,
                                handler.valueReceiver(fullCommand, player),
                                fullCommand,
                                () -> handler.onCommand(fullCommand, player));
                    } else {
                        handler.onCommand(fullCommand, player);
                    }
                } catch (RuntimeException e) {
                    player.sendMessage("Exception during execution of  '" + fullCommand + "': " + e.toString());
                    log.warn("Exception during execution of {}", fullCommand, e);
                }
            });
        }
    }

    @Override
    public int size() {
        WorldPartition.assertOwner();
        return datatable.size();
    }

    public static AdminCommandHandler getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AdminCommandHandler INSTANCE = new AdminCommandHandler();
    }
}
