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
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;

/**
 * Player Can Create Outpost condition implementation.
 * @author Adry_85
 */
public class ConditionPlayerCanCreateOutpost extends Condition {
    private final boolean value;

    public ConditionPlayerCanCreateOutpost(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if (!(effector instanceof Player player)) {
            return !value;
        }
        final Clan clan = player.getClan();
        boolean canCreateOutpost = true;
        if (player.isAlikeDead() || CursedHolders.isHolder(player) || (clan == null)) {
            canCreateOutpost = false;
        }

        final Castle castle = CastleManager.getInstance().getCastle(player);
        final Fort fort = FortManager.getInstance().getFort(player);
        if ((castle == null) && (fort == null)) {
            canCreateOutpost = false;
        }

        if (((fort != null) && (fort.getResidenceId() == 0)) || ((castle != null) && (castle.getResidenceId() == 0))) {
            player.tell(ServerText.OUTPOST_NEEDS_RESIDENCE);
            canCreateOutpost = false;
        } else if (((fort != null) && !fort.getZone().isActive())
                || ((castle != null) && !castle.getZone().isActive())) {
            player.tell(ServerText.OUTPOST_ONLY_IN_SIEGE_FIELD);
            canCreateOutpost = false;
        } else if (!player.isClanLeader()) {
            player.tell(ServerText.OUTPOST_NEEDS_CLAN_LEADER);
            canCreateOutpost = false;
        } else if (TerritoryWarManager.getInstance().getHQForClan(clan) != null) {
            player.tell(MessageKey.AN_OUTPOST_OR_HEADQUARTERS_CANNOT_BE_BUILT_BECAUSE_ONE_ALREADY_EXISTS);
            canCreateOutpost = false;
        } else if (TerritoryWarManager.getInstance().getFlagForClan(clan) != null) {
            player.tell(MessageKey.A_FLAG_IS_ALREADY_BEING_DISPLAYED_ANOTHER_FLAG_CANNOT_BE_DISPLAYED);
            canCreateOutpost = false;
        } else if (!player.isInsideZone(ZoneId.HQ)) {
            player.tell(MessageKey.YOU_CANNOT_SET_UP_A_BASE_HERE);
            canCreateOutpost = false;
        }

        return value == canCreateOutpost;
    }
}
