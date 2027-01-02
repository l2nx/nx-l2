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
import app.l2nx.highfive.combat.Damage;
import app.l2nx.highfive.combat.DamageRule;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.function.Consumer;

/**
 * This class handles following admin commands: - kill = kills target Creature - kill_monster = kills target non-player - kill <radius> = If radius is specified, then ALL players only in that radius will be killed. - kill_monster <radius> = If radius is specified, then ALL non-players only in that
 * radius will be killed.
 * @version $Revision: 1.2.4.5 $ $Date: 2007/07/31 10:06:06 $
 */
public class AdminKill implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_kill", "admin_kill_monster"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_kill")) {
            final StringTokenizer st = new StringTokenizer(command, " ");
            st.nextToken(); // skip command
            // Whoever kills gets what a kill brings.
            ValueDeed.changes(activeChar);
            if (st.hasMoreTokens()) {
                final String firstParam = st.nextToken();
                final Player plyr = World.getPlayer(firstParam);
                if (plyr != null) {
                    if (st.hasMoreTokens()) {
                        try {
                            final int radius = Integer.parseInt(st.nextToken());
                            killAround(activeChar, plyr, radius);

                            return true;
                        } catch (NumberFormatException e) {
                            activeChar.sendSysMessage("Invalid radius.");
                            return false;
                        }
                    }

                    ValueDeed.changes(plyr);
                    kill(activeChar, plyr);
                } else {
                    try {
                        final int radius = Integer.parseInt(firstParam);
                        killAround(activeChar, activeChar, radius);

                        return true;
                    } catch (NumberFormatException e) {
                        activeChar.sendSysMessage("Usage: //kill <player_name | radius>");
                        return false;
                    }
                }
            } else {
                final WorldObject obj = activeChar.getTarget();
                if (refusesTheBlow(obj, activeChar)) {
                    return true;
                } else if (obj instanceof Door door) {
                    Damage.strike(door, door.getMaxHp() + 1, activeChar, null);
                } else if ((obj == null) || !obj.isCreature()) {
                    activeChar.tell(MessageKey.INVALID_TARGET);
                } else {
                    if (obj.controller() != null) {
                        ValueDeed.changes(obj.controller());
                    }
                    tellThatMonstersGiveLater(obj.asCreature());
                    kill(activeChar, obj.asCreature());
                }
            }
        }

        return true;
    }

    /** Of a target that decides itself who hurts it; the one who strikes is told. */
    static boolean refusesTheBlow(WorldObject target, Player activeChar) {
        final boolean refuses = (target instanceof DamageRule rule) && !rule.canBeHurtBy(activeChar, false, null);
        if (refuses) {
            activeChar.sendSysMessage("You cannot hurt this target.");
        }
        return refuses;
    }

    static void tellThatMonstersGiveLater(Creature target) {
        if (target.isAttackable()) {
            ValueDeed.add("what the monster gives is given later, by the rules of a kill");
        }
    }

    private void killAround(Player activeChar, Creature centre, int radius) {
        final Consumer<String> audit = ValueDeed.answerLater();
        final List<String> dead = new ArrayList<>();
        Crowd.<Creature>each(
                Kind.CROWD,
                World.getVisibleObjectsInRange(centre, Creature.class, radius),
                near -> {
                    if ((near == activeChar) || near.isDead()) {
                        return;
                    }
                    kill(activeChar, near);
                    if (near.isDead() && (near.controller() != null)) {
                        dead.add(
                                near.isPlayer()
                                        ? near.getName()
                                        : "the pet of " + near.controller().getName());
                    }
                },
                () -> {
                    activeChar.sendSysMessage("Killed all characters within a " + radius + " unit radius.");
                    audit.accept("killed of the players and their pets: " + dead
                            + "; what monsters give is given later, by the rules of a kill");
                });
    }

    private void kill(Player activeChar, Creature target) {
        if (target.isPlayer()) {
            if (!target.asPlayer().isGM()) {
                target.stopAllEffects(); // e.g. invincibility effect
            }

            target.reduceCurrentHp(target.getMaxHp() + target.getMaxCp() + 1, activeChar, null);
        } else if (GameSettings.CHAMPION.get().enabled() && target.isChampion()) {
            killChampion(activeChar, target);
        } else {
            boolean targetIsInvul = false;
            if (target.isInvul()) {
                targetIsInvul = true;
                target.setInvul(false);
            }

            target.reduceCurrentHp(target.getMaxHp() + 1, activeChar, null);
            if (targetIsInvul) {
                target.setInvul(true);
            }
        }
    }

    /** A blow at a champion is divided by its HP factor, so it takes that many times its HP; an int would not hold them. */
    static void killChampion(Player killer, Creature champion) {
        champion.reduceCurrentHp(
                ((double) champion.getMaxHp()
                                * GameSettings.CHAMPION.get().strength().hp())
                        + 1,
                killer,
                null);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_kill", "admin_kill_monster");
    }
}
