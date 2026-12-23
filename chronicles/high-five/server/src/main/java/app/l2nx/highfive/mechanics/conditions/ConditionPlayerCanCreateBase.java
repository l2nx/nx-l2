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

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;

/**
 * Player Can Create Base condition implementation.
 * @author Adry_85
 */
public class ConditionPlayerCanCreateBase extends Condition {
    private final boolean value;

    public ConditionPlayerCanCreateBase(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        if (!(effector instanceof Player player)) {
            return !value;
        }
        boolean canCreateBase = true;
        final Clan clan = player.getClan();
        if (player.isAlikeDead() || player.isCursedWeaponEquipped() || (clan == null)) {
            canCreateBase = false;
        }

        final Castle castle = CastleManager.getInstance().getCastle(player);
        final Fort fort = FortManager.getInstance().getFort(player);
        final MessageShownBuilder sm;
        if ((castle == null) && (fort == null)) {
            sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.skill(skill.getId(), skill.getLevel());
            player.tell(sm.build());
            canCreateBase = false;
        } else if (((castle != null) && !castle.getSiege().isInProgress())
                || ((fort != null) && !fort.getSiege().isInProgress())) {
            sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.skill(skill.getId(), skill.getLevel());
            player.tell(sm.build());
            canCreateBase = false;
        } else if (((castle != null) && (castle.getSiege().getAttackerClan(clan) == null))
                || ((fort != null) && (fort.getSiege().getAttackerClan(clan) == null))) {
            sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.skill(skill.getId(), skill.getLevel());
            player.tell(sm.build());
            canCreateBase = false;
        } else if (!player.isClanLeader()) {
            sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.skill(skill.getId(), skill.getLevel());
            player.tell(sm.build());
            canCreateBase = false;
        } else if (((castle != null)
                        && (castle.getSiege().getAttackerClan(clan).getNumFlags()
                                >= SiegeManager.getInstance().getFlagMaxCount()))
                || ((fort != null)
                        && (fort.getSiege().getAttackerClan(clan).getNumFlags()
                                >= FortSiegeManager.getInstance().getFlagMaxCount()))) {
            sm = MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
            sm.skill(skill.getId(), skill.getLevel());
            player.tell(sm.build());
            canCreateBase = false;
        } else if (!player.isInsideZone(ZoneId.HQ)) {
            player.tell(MessageKey.YOU_CANNOT_SET_UP_A_BASE_HERE);
            canCreateBase = false;
        }

        return value == canCreateBase;
    }
}
