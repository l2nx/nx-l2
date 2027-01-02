/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.entity.actor;

import app.l2nx.highfive.mechanics.effects.EffectFlag;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerSit;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.movement.PlayerSatDown;
import app.l2nx.highfive.movement.Posture;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.movement.SitAnimation;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.concurrent.TimeUnit;

/** A player sits down and gets up. Both take a while, and what is asked for meanwhile comes after it. */
public final class Postures {
    private Postures() {}

    public static void sitDown(Player player) {
        sitDown(player, true);
    }

    public static void sitDown(Player player, boolean checkCast) {
        if (SitAnimation.deferWhileRunning(player, true)) {
            return;
        }

        if (checkCast && player.isCastingNow()) {
            player.tell(ServerText.CANNOT_SIT_WHILE_CASTING);
            return;
        }

        if (isHindered(player)) {
            return;
        }

        player.breakAttack();
        if (EventDispatcher.getInstance().hasListener(EventType.ON_PLAYER_SIT, player)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnPlayerSit(player), player);
        }
        DomainEvents.publish(new PlayerSatDown(player));
        Seats.take(player);
        SitAnimation.begin(player, true);
        player.getAI().setIntentionRest();
        Replication.emit(player, PostureChanged.of(player, Posture.SITS));

        // 2500 ms: the sit animation must finish first.
        WorldPartition.loop().schedule(() -> satDown(player), 2500, TimeUnit.MILLISECONDS);
    }

    /** What {@link #sitDown(Player)} asks for, without sitting down. */
    public static boolean canSitDown(Player player) {
        return !player.isCastingNow() && !isHindered(player);
    }

    private static boolean isHindered(Player player) {
        return Seats.isSitting(player)
                || player.isAttackDisabled()
                || player.isOutOfControl()
                || player.isImmobilized();
    }

    private static void satDown(Player player) {
        player.setParalyzed(true);
        if (!SitAnimation.end(player)) {
            standUp(player);
        }
    }

    public static void standUp(Player player) {
        // Asked before the animation is: nobody walks away with an open store.
        if (PrivateStores.isOpen(player) || SitAnimation.deferWhileRunning(player, false)) {
            return;
        }

        if (Seats.isSitting(player) && !player.isAlikeDead()) {
            SitAnimation.begin(player, false);
            if (player.getEffectList().isAffected(EffectFlag.RELAXING)) {
                player.stopEffects(EffectType.RELAXING);
            }

            Replication.emit(player, PostureChanged.of(player, Posture.STANDS));

            // 2500 ms: the stand animation must finish first.
            WorldPartition.loop().schedule(() -> stoodUp(player), 2500, TimeUnit.MILLISECONDS);
        }
    }

    private static void stoodUp(Player player) {
        player.setParalyzed(false);
        Seats.leave(player);
        final boolean sitsAgain = SitAnimation.end(player);
        player.getAI().setIntentionIdle();
        if (sitsAgain) {
            sitDown(player);
        }
    }
}
