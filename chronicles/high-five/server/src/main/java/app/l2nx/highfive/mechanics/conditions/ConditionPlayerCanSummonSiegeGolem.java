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

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;

/**
 * Player Can Summon Siege Golem implementation.
 * @author Adry_85
 */
public class ConditionPlayerCanSummonSiegeGolem extends Condition {
    private final boolean value;

    public ConditionPlayerCanSummonSiegeGolem(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if (!(effector instanceof Player player)) {
            return !value;
        }
        boolean canSummonSiegeGolem = true;
        if (player.isAlikeDead() || CursedHolders.isHolder(player) || (player.getClan() == null)) {
            canSummonSiegeGolem = false;
        }

        final Castle castle = CastleManager.getInstance().getCastle(player);
        final Fort fort = FortManager.getInstance().getFort(player);
        if ((castle == null) && (fort == null)) {
            canSummonSiegeGolem = false;
        }

        if (((fort != null) && (fort.getResidenceId() == 0)) || ((castle != null) && (castle.getResidenceId() == 0))) {
            player.tell(MessageKey.INVALID_TARGET);
            canSummonSiegeGolem = false;
        } else if (((castle != null) && !castle.getSiege().isInProgress())
                || ((fort != null) && !fort.getSiege().isInProgress())) {
            player.tell(MessageKey.INVALID_TARGET);
            canSummonSiegeGolem = false;
        } else if ((player.getClanId() != 0)
                && (((castle != null) && (castle.getSiege().getAttackerClan(player.getClanId()) == null))
                        || ((fort != null) && (fort.getSiege().getAttackerClan(player.getClanId()) == null)))) {
            player.tell(MessageKey.INVALID_TARGET);
            canSummonSiegeGolem = false;
        } else if ((SevenSigns.getInstance().checkSummonConditions(player))) {
            canSummonSiegeGolem = false;
        }

        return value == canSummonSiegeGolem;
    }
}
