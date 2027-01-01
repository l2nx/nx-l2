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
package app.l2nx.highfive.scripts.handlers.actions.click;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.handler.IActionClickHandler;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.world.combat.Hostility;

public class DoorClick implements IActionClickHandler {
    @Override
    public boolean onAction(Player player, WorldObject target, boolean interact) {
        // Check if the Player already target the Npc.
        if (player.getTarget() != target) {
            player.setTarget(target);
        } else if (interact) {
            final Door door = target.asDoor();

            if (Hostility.attacksOnClick(player, target)) {
                if (Math.abs(player.getZ() - target.getZ()) < 400) {
                    player.getAI().setIntentionAttack(target);
                }
            } else if (mayOperate(player, door)) {
                if (!isNear(player, door)) {
                    player.getAI().setIntentionInteract(target);
                } else {
                    ask(player, door);
                }
            }
        }

        return true;
    }

    private static void ask(Player player, Door door) {
        final boolean closes = door.isOpen();
        Questions.ask(
                player,
                Question.builder()
                        .asker(DoorClick.class)
                        .text(
                                closes
                                        ? MessageKey.WOULD_YOU_LIKE_TO_CLOSE_THE_GATE
                                        : MessageKey.WOULD_YOU_LIKE_TO_OPEN_THE_GATE)
                        .answered(yes -> {
                            if (!yes
                                    || (door != player.getTarget())
                                    || !mayOperate(player, door)
                                    || !isNear(player, door)) {
                                return;
                            }
                            if (closes) {
                                Doors.close(door);
                            } else {
                                Doors.open(door);
                            }
                        })
                        .build());
    }

    private static boolean isNear(Player player, Door door) {
        return player.isInsideRadius2D(door, Npc.INTERACTION_DISTANCE);
    }

    private static boolean mayOperate(Player player, Door door) {
        final Clan clan = player.getClan();
        if (clan == null) {
            return false;
        }

        final ClanHall hall = door.getClanHall();
        if ((hall != null) && (clan.getId() == hall.getOwnerId())) {
            return player.hasAccess(ClanAccess.HALL_OPEN_DOOR)
                    && (!hall.isSiegableHall() || !((SiegableHall) hall).isInSiege());
        }

        final Fort fort = door.getFort();
        return (fort != null)
                && (clan == fort.getOwnerClan())
                && player.hasAccess(ClanAccess.CASTLE_OPEN_DOOR)
                && door.isOpenableByClick()
                && !fort.getSiege().isInProgress();
    }

    @Override
    public InstanceType getInstanceType() {
        return InstanceType.Door;
    }
}
