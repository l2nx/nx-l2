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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.protocol.game.p267.clientpackets.CAttackRequest;

public class AttackRequest extends ClientPacket {
    // cddddc
    private int objectId;

    @Override
    protected void readImpl() {
        objectId = CAttackRequest.decode(frame()).objectId();
    }

    @Override
    protected void runImpl() {
        if (!getClient().getFloodProtectors().canPerformPlayerAction()) {
            return;
        }

        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // Avoid Attacks in Boat.
        if (player.isPlayable() && player.isInBoat()) {
            player.tell(MessageKey.THIS_IS_NOT_ALLOWED_WHILE_RIDING_A_FERRY_OR_BOAT);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final BuffInfo info = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        if (info != null) {
            for (AbstractEffect effect : info.getEffects()) {
                if (!effect.checkCondition(-1)) {
                    player.tell(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
                    player.tell(ActionCancelled.INSTANCE);
                    return;
                }
            }
        }

        // Avoid using expensive operations if not needed.
        final WorldObject target;
        if (player.getTargetId() == objectId) {
            target = player.getTarget();
        } else {
            target = World.findObject(objectId);
        }

        if (target == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!target.isTargetable() && !player.isGM()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        // Players can't attack objects in the other instances.
        // except from multiverse
        else if ((target.getInstanceId() != player.getInstanceId()) && (player.getInstanceId() != -1)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        // Only GMs can directly attack invisible characters.
        else if (!target.isVisibleFor(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        player.onActionRequest();

        if (player.getTarget() != target) {
            target.onAction(player);
        } else {
            if ((target.getObjectId() != player.getObjectId())
                    && !PrivateStores.isOpen(player)
                    && (player.getActiveRequester() == null)) {
                target.onForcedAttack(player);
            } else {
                player.tell(ActionCancelled.INSTANCE);
            }
        }
    }
}
