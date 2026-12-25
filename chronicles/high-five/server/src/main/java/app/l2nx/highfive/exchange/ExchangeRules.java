/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.BotReportTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.world.combat.Relations;

/** Who may exchange with whom: the same for a request, its answer and an exchange that is open. */
final class ExchangeRules {
    private static final int MAX_DISTANCE = 150;
    /** The instance id of a game master who sees the objects of every instance. */
    private static final int EVERY_INSTANCE = -1;

    private ExchangeRules() {}

    /** @return {@code null} when nothing keeps the player from an exchange */
    static Obstacle obstacleOf(Player player) {
        if (!player.getAccessLevel().allowTransaction()) {
            return Obstacle.NOT_AUTHORIZED;
        }
        if (isReported(player)) {
            return Obstacle.REPORTED;
        }
        if (player.isInOfflineMode()) {
            return Obstacle.OFFLINE;
        }
        if (player.isAlikeDead()) {
            return Obstacle.DEAD;
        }
        if (player.isTeleporting()) {
            return Obstacle.TELEPORTING;
        }
        if (OlympiadMatches.isInArena(player)) {
            return Obstacle.IN_OLYMPIAD;
        }
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE && (Relations.karmaOf(player) > 0)) {
            return Obstacle.CHAOTIC;
        }
        if (GeneralConfig.JAIL_DISABLE_TRANSACTION && player.isJailed()) {
            return Obstacle.JAILED;
        }
        return PrivateStores.isOpen(player) ? Obstacle.STORE_OPEN : null;
    }

    static boolean areTogether(Player player, Player partner) {
        final int instance = player.getInstanceId();
        final int partnerInstance = partner.getInstanceId();
        return ((instance == partnerInstance) || (instance == EVERY_INSTANCE) || (partnerInstance == EVERY_INSTANCE))
                && (player.calculateDistance3D(partner) <= MAX_DISTANCE);
    }

    private static boolean isReported(Player player) {
        final BuffInfo penalty = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        // A failed condition means that the penalty blocks the action.
        return (penalty != null)
                && penalty.getEffects().stream()
                        .anyMatch(effect -> !effect.checkCondition(BotReportTable.TRADE_ACTION_BLOCK_ID));
    }
}
