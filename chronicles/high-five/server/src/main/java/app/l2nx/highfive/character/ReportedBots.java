/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;

/** The penalty of a player who was reported as a bot. */
public final class ReportedBots {
    private ReportedBots() {}

    /** @param action its number, as the client sends it */
    public static boolean mayNot(Player player, int action) {
        final BuffInfo penalty = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        return (penalty != null) && penalty.getEffects().stream().anyMatch(effect -> !effect.checkCondition(action));
    }
}
