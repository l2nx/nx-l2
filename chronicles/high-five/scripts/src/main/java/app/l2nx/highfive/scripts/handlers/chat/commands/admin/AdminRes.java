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
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import java.util.Set;
import java.util.function.Consumer;

/**
 * This class handles following admin commands: - res = resurrects target Creature
 * @version $Revision: 1.2.4.5 $ $Date: 2005/04/11 10:06:06 $
 */
public class AdminRes implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_res", "admin_res_monster"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_res ")) {
            handleRes(activeChar, command.split(" ")[1]);
        } else if (command.equals("admin_res")) {
            handleRes(activeChar);
        } else if (command.startsWith("admin_res_monster ")) {
            handleNonPlayerRes(activeChar, command.split(" ")[1]);
        } else if (command.equals("admin_res_monster")) {
            handleNonPlayerRes(activeChar);
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_res");
    }

    private void handleRes(Player activeChar) {
        handleRes(activeChar, null);
    }

    private void handleRes(Player activeChar, String resParam) {
        WorldObject obj = activeChar.getTarget();
        if (resParam != null) {
            // Check if a player name was specified as a param.
            final Player plyr = World.getPlayer(resParam);
            if (plyr != null) {
                obj = plyr;
            } else {
                // Otherwise, check if the param was a radius.
                try {
                    final int radius = Integer.parseInt(resParam);
                    resurrectAround(activeChar, radius);
                    return;
                } catch (NumberFormatException e) {
                    activeChar.sendSysMessage("Enter a valid player name or radius.");
                    return;
                }
            }
        }

        if (obj == null) {
            obj = activeChar;
        }

        doResurrect(obj.asCreature());
    }

    private void handleNonPlayerRes(Player activeChar) {
        handleNonPlayerRes(activeChar, "");
    }

    private void handleNonPlayerRes(Player activeChar, String radiusStr) {
        final WorldObject obj = activeChar.getTarget();

        try {
            int radius = 0;
            if (!radiusStr.isEmpty()) {
                radius = Integer.parseInt(radiusStr);
                final int within = radius;
                Crowd.<Creature>each(
                        Kind.CROWD,
                        World.getVisibleObjectsInRange(activeChar, Creature.class, within),
                        near -> {
                            if (!near.isPlayer()) {
                                doResurrect(near);
                            }
                        },
                        () -> activeChar.sendSysMessage(
                                "Resurrected all non-players within a " + within + " unit radius."));
            }
        } catch (NumberFormatException e) {
            activeChar.sendSysMessage("Enter a valid radius.");
            return;
        }

        if ((obj == null) || obj.isPlayer()) {
            activeChar.tell(MessageKey.INCORRECT_ITEM);
            return;
        }

        if (obj instanceof Door door) {
            door.rebuild((int)
                    (door.getMaxHp() * GameSettings.RESPAWN.get().restored().hp() / 100));
            return;
        }

        doResurrect(obj.asCreature());
    }

    private void resurrectAround(Player activeChar, int radius) {
        final Consumer<String> audit = ValueDeed.answerLater();
        Crowd.<Player>each(
                Kind.CROWD,
                World.getVisibleObjectsInRange(activeChar, Player.class, radius),
                player -> {
                    final long before = player.getExp();
                    doResurrect(player);
                    if (player.getExp() != before) {
                        audit.accept("%s [%d] exp: %d -> %d"
                                .formatted(player.getName(), player.getObjectId(), before, player.getExp()));
                    }
                },
                () -> {
                    activeChar.sendSysMessage("Resurrected all players within a " + radius + " unit radius.");
                    audit.accept("those were all who got experience back");
                });
    }

    private void doResurrect(Creature targetChar) {
        if ((targetChar == null) || !targetChar.isDead()) {
            return;
        }

        // If the target is a player, then restore the XP lost on death.
        if (targetChar.isPlayer()) {
            final Player player = targetChar.asPlayer();
            ValueDeed.changes(player);
            LostExp.giveBack(player, 100.0);
        } else {
            DecayTaskManager.getInstance().cancel(targetChar);
        }

        targetChar.doRevive();
    }
}
