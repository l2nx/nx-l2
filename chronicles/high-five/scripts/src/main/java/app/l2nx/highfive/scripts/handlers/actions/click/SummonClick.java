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

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.handler.IActionClickHandler;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSummonTalk;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.TalkPause;
import app.l2nx.highfive.pet.view.SummonWindowShown;
import app.l2nx.highfive.world.combat.Hostility;

public class SummonClick implements IActionClickHandler {
    @Override
    public boolean onAction(Player player, WorldObject target, boolean interact) {
        // Aggression target lock effect.
        if (player.isLockedTarget() && (player.getLockedTarget() != target)) {
            player.getPort().emit(MessageShown.of(MessageKey.OTHER_TARGET_LOCKED));
            return false;
        }

        if ((player == target.asSummon().getOwner()) && (player.getTarget() == target)) {
            player.tell(new SummonWindowShown(target.getObjectId(), target.isPet()));
            TalkPause.begin(player);
            player.getPort().emit(ActionCancelled.INSTANCE);

            // Notify to scripts
            if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_SUMMON_TALK, target)) {
                EventDispatcher.getInstance().notifyEventAsync(new OnPlayerSummonTalk(target.asSummon()), target);
            }
        } else if (player.getTarget() != target) {
            player.setTarget(target);
        } else if (interact) {
            if (Hostility.attacksOnClick(player, target)) {
                player.getAI().setIntentionAttack(target);
                player.onActionRequest();
            } else {
                // This Action Failed packet avoids player getting stuck when clicking three or more times.
                player.getPort().emit(ActionCancelled.INSTANCE);
                if (target.asSummon().isInsideRadius2D(player, 150)) {
                    TalkPause.begin(player);
                }

                // else if (Geo.canMove(player, target))
                // {
                player.getAI().setIntentionFollow(target);
                // }
            }
        }

        return true;
    }

    @Override
    public InstanceType getInstanceType() {
        return InstanceType.Summon;
    }
}
