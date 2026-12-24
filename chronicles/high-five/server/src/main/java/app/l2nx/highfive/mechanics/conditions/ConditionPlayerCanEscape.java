/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.mechanics.conditions;

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.siege.CombatFlags;

/**
 * Player Can Escape condition implementation.
 * @author Adry_85
 */
public class ConditionPlayerCanEscape extends Condition {
    private final boolean value;

    public ConditionPlayerCanEscape(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        boolean canTeleport = true;
        final Player player = effector.controller();
        if (player == null) {
            canTeleport = false;
        } else if (EventPlayers.isOn(player)) {
            canTeleport = false;
        } else if (Duels.isInDuel(player)) {
            canTeleport = false;
        } else if (player.isControlBlocked()) {
            canTeleport = false;
        } else if (CombatFlags.isHeldBy(player)) {
            canTeleport = false;
        } else if (player.isFlying() || player.isFlyingMounted()) {
            canTeleport = false;
        } else if (OlympiadMatches.isInArena(player)) {
            canTeleport = false;
        } else if ((GrandBossManager.getInstance().getZone(player) != null) && !player.isGM()) {
            canTeleport = false;
        }

        return value == canTeleport;
    }
}
