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
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.util.LocationUtil;

/**
 * Player Can Take Castle condition implementation.
 * @author Adry_85
 */
public class ConditionPlayerCanTakeCastle extends Condition {
    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if (!(effector instanceof Player player)) {
            return false;
        }
        if (player.isAlikeDead() || CursedHolders.isHolder(player) || !player.isClanLeader()) {
            return false;
        }

        final Castle castle = CastleManager.getInstance().getCastle(player);
        MessageShownBuilder sm;
        if ((castle == null)
                || (castle.getResidenceId() <= 0)
                || !castle.getSiege().isInProgress()
                || (castle.getSiege().getAttackerClan(player.getClan()) == null)) {
            sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.skill(skill.getId(), skill.getLevel());
            player.tell(sm.build());
            return false;
        } else if (!castle.isArtefact(effected)) {
            player.tell(MessageKey.INVALID_TARGET);
            return false;
        } else if (!LocationUtil.checkIfInRange(200, player, effected, true)
                || (player.getZ() < effected.getZ())
                || (Math.abs(player.getZ() - effected.getZ()) > 45)) {
            player.tell(MessageKey.THE_DISTANCE_IS_TOO_FAR_AND_SO_THE_CASTING_HAS_BEEN_STOPPED);
            return false;
        }

        castle.getSiege()
                .announceToPlayer(
                        MessageShown.of(MessageKey.THE_OPPOSING_CLAN_HAS_STARTED_TO_ENGRAVE_THE_HOLY_ARTIFACT), false);
        return true;
    }
}
