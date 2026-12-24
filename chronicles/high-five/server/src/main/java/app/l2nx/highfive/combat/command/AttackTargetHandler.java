/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.combat.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class AttackTargetHandler implements ContextCommandHandler<Player, AttackTarget> {
    /** The number of an attack among the actions the penalty of a reported player may forbid. */
    private static final int ATTACKING = -1;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AttackTarget command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.PLAYER_ACTION)) {
            return;
        }
        if (Vehicle.isOnBoat(player)) {
            refuse(player, MessageKey.THIS_IS_NOT_ALLOWED_WHILE_RIDING_A_FERRY_OR_BOAT);
            return;
        }
        if (Targets.isForbidden(player, ATTACKING)) {
            refuse(player, MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            return;
        }

        final WorldObject target =
                player.getTargetId() == command.handle() ? player.getTarget() : World.findObject(command.handle());
        if ((target == null) || !Targets.mayName(player, target)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        player.onActionRequest();
        if (player.getTarget() != target) {
            target.onAction(player);
        } else if ((target != player) && !PrivateStores.isOpen(player)) {
            target.onForcedAttack(player);
        } else {
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}
