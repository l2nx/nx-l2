/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
