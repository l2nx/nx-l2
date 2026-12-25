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
package app.l2nx.highfive.character;

import app.l2nx.highfive.ai.Action;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.NextAction;
import app.l2nx.highfive.character.view.CoupleGestureAsked;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.view.Turned;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.shape.Shapes;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.LocationUtil;

/** Two players make a gesture together when the other one agrees. */
public final class CoupleGestures {
    private static final int NEAREST = 15;
    private static final int FARTHEST = 125;

    private CoupleGestures() {}

    public static void ask(Player player, int gesture) {
        if (!(player.getTarget() instanceof Player partner) || (partner == player)) {
            player.tell(MessageKey.INVALID_TARGET);
            return;
        }
        if (!mayAsk(player, partner)) {
            return;
        }
        // Who walks or casts comes to an end with it first, and may never get there: nobody is asked before.
        if (player.isMoving()) {
            player.getAI()
                    .setNextAction(new NextAction(
                            Action.ARRIVED, Intention.MOVE_TO, () -> askLater(player, partner, gesture)));
        } else if (player.isCastingNow() || player.isCastingSimultaneouslyNow()) {
            player.getAI()
                    .setNextAction(new NextAction(
                            Action.FINISH_CASTING, Intention.CAST, () -> askLater(player, partner, gesture)));
        } else {
            put(player, partner, gesture);
        }
    }

    private static void askLater(Player player, Player partner, int gesture) {
        if ((World.getPlayer(partner.getObjectId()) == partner) && mayAsk(player, partner)) {
            put(player, partner, gesture);
        }
    }

    private static void put(Player player, Player partner, int gesture) {
        if (PlayerRequests.ask(player, partner, new CoupleGestureRequest(gesture))) {
            player.tell(about(MessageKey.YOU_HAVE_REQUESTED_A_COUPLE_ACTION_WITH_C1, partner));
            partner.tell(new CoupleGestureAsked(player.getObjectId(), gesture));
        }
    }

    /** Tells the asking player why not. */
    private static boolean mayAsk(Player player, Player partner) {
        if (!isInReach(player, partner)) {
            player.tell(
                    MessageKey.THE_REQUEST_CANNOT_BE_COMPLETED_BECAUSE_THE_TARGET_DOES_NOT_MEET_LOCATION_REQUIREMENTS);
            return false;
        }
        if (Angling.isFishing(player)) {
            player.tell(MessageKey.YOU_CANNOT_DO_THAT_WHILE_FISHING_3);
            return false;
        }
        if (isUnfit(player, player) || isUnfit(partner, player)) {
            return false;
        }
        if (player.isAllSkillsDisabled() || partner.isAllSkillsDisabled()) {
            player.tell(MessageKey.THE_COUPLE_ACTION_WAS_CANCELLED);
            return false;
        }
        return true;
    }

    public static void answer(Player asked, CoupleAnswer answer) {
        final ReceivedRequest<CoupleGestureRequest> received =
                PlayerRequests.take(asked, CoupleGestureRequest.class, answer == CoupleAnswer.ACCEPTED);
        if (received == null) {
            return;
        }
        final Player asking = received.from();
        switch (answer) {
            case DECLINED -> asking.tell(MessageKey.THE_COUPLE_ACTION_WAS_DENIED);
            case REFUSES_ALL ->
                asking.tell(about(
                        MessageKey.C1_IS_SET_TO_REFUSE_COUPLE_ACTIONS_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION,
                        asked));
            case ACCEPTED -> make(asking, asked, received.request().gesture());
        }
    }

    private static void make(Player asking, Player asked, int gesture) {
        if (!isInReach(asking, asked)) {
            final MessageKey tooFar =
                    MessageKey.THE_REQUEST_CANNOT_BE_COMPLETED_BECAUSE_THE_TARGET_DOES_NOT_MEET_LOCATION_REQUIREMENTS;
            asked.tell(tooFar);
            asking.tell(tooFar);
            return;
        }
        turn(asked, asking);
        turn(asking, asked);
        Replication.emit(asked, GestureShown.of(asked, gesture));
        Replication.emit(asking, GestureShown.of(asking, gesture));
    }

    private static void turn(Player player, Player to) {
        player.setHeading(LocationUtil.calculateHeadingFrom(player, to));
        Replication.emit(player, Turned.of(player));
    }

    private static boolean isInReach(Player player, Player partner) {
        final int distance = (int) player.calculateDistance2D(partner);
        return (distance >= NEAREST) && (distance <= FARTHEST);
    }

    /** Tells the one who asks what keeps the player from it. */
    private static boolean isUnfit(Player player, Player asking) {
        final MessageKey reason = reasonAgainst(player);
        if (reason != null) {
            asking.tell(about(reason, player));
        }
        return reason != null;
    }

    private static MessageKey reasonAgainst(Player player) {
        if (PrivateStores.isOpen(player)) {
            return MessageKey.C1_IS_IN_PRIVATE_SHOP_MODE_OR_IN_A_BATTLE_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (player.isInCombat()
                || Duels.isInDuel(player)
                || AttackStanceTaskManager.getInstance().hasAttackStanceTask(player)) {
            return MessageKey.C1_IS_IN_A_BATTLE_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (Angling.isFishing(player)) {
            return MessageKey.C1_IS_FISHING_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (Karma.of(player) > 0) {
            return MessageKey.C1_IS_IN_A_CHAOTIC_STATE_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (OlympiadMatches.isInArena(player)) {
            return MessageKey.C1_IS_PARTICIPATING_IN_THE_OLYMPIAD_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (SiegeSides.shownSiege(player) instanceof ClanHallSiege) {
            return MessageKey.C1_IS_PARTICIPATING_IN_A_HIDEOUT_SIEGE_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (SiegeSides.takesPartHere(player)) {
            return MessageKey.C1_IS_IN_A_CASTLE_SIEGE_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (player.isMounted() || player.isFlyingMounted() || Vehicle.isAboard(player)) {
            return MessageKey.C1_IS_RIDING_A_SHIP_STEED_OR_STRIDER_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (player.isTeleporting()) {
            return MessageKey.C1_IS_CURRENTLY_TELEPORTING_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        if (Shapes.isTransformed(player)) {
            return MessageKey.C1_IS_CURRENTLY_TRANSFORMING_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION;
        }
        return player.isAlikeDead()
                ? MessageKey.C1_IS_CURRENTLY_DEAD_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION
                : null;
    }

    private static MessageShown about(MessageKey key, Player player) {
        return MessageShown.builder(key)
                .player(player.getAppearance().getVisibleName())
                .build();
    }
}
