/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ClickObjectHandler implements ContextCommandHandler<Player, ClickObject> {
    /** The number of a click among the actions the penalty of a reported player may forbid. */
    private static final int CLICKING = -4;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ClickObject command) {
        if (!player.getClient().getFloodProtectors().canPerformPlayerAction()) {
            return;
        }

        if (player.inObserverMode()) {
            refuse(player, MessageKey.OBSERVERS_CANNOT_PARTICIPATE);
            return;
        }
        if (isRestricted(player)) {
            refuse(player, MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            return;
        }

        final WorldObject object = find(player, command.handle());
        if ((object == null) || !mayClick(player, object)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        player.onActionRequest();
        if (!command.shift()) {
            object.onAction(player);
        } else if (showsItsData(player, object)) {
            object.onActionShift(player);
        } else {
            object.onAction(player, false);
        }
    }

    private static void refuse(Player player, MessageKey reason) {
        player.getPort().emit(MessageShown.of(reason));
        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    private static boolean isRestricted(Player player) {
        final BuffInfo penalty = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        return (penalty != null) && penalty.getEffects().stream().anyMatch(effect -> !effect.checkCondition(CLICKING));
    }

    /** {@code null} for a handle that names nothing any more, as after several quick clicks on one item. */
    private static WorldObject find(Player player, int handle) {
        if (player.getTargetId() == handle) {
            return player.getTarget();
        }
        if (player.isInAirShip() && (player.getAirShip().getHelmObjectId() == handle)) {
            return player.getAirShip();
        }
        return World.findObject(handle);
    }

    private static boolean mayClick(Player player, WorldObject object) {
        return (object.isTargetable() || player.isGM())
                && ((object.getInstanceId() == player.getInstanceId()) || (player.getInstanceId() == -1))
                && object.isVisibleFor(player)
                && (player.getActiveRequester() == null);
    }

    private static boolean showsItsData(Player player, WorldObject object) {
        return player.isGM() || (object.isNpc() && NpcConfig.ALT_GAME_VIEWNPC && !object.isFakePlayer());
    }
}
