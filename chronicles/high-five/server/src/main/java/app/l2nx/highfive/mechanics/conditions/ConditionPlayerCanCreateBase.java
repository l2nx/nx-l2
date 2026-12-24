/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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

import app.l2nx.highfive.config.ConquerableHallSiegeConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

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
        if (player.isAlikeDead() || CursedHolders.isHolder(player) || (clan == null)) {
            canCreateBase = false;
        }

        final Site site = siteOf(player);
        final SiegeClan attacker =
                (site == null) || (clan == null) ? null : site.siege().getAttackerClan(clan);
        if ((attacker == null) || !player.isClanLeader() || (attacker.getNumFlags() >= site.mostHeadquarters())) {
            player.tell(MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS)
                    .skill(skill.getId(), skill.getLevel())
                    .build());
            canCreateBase = false;
        } else if (!player.isInsideZone(ZoneId.HQ)) {
            player.tell(MessageKey.YOU_CANNOT_SET_UP_A_BASE_HERE);
            canCreateBase = false;
        }

        return value == canCreateBase;
    }

    /** @param mostHeadquarters of one clan */
    private record Site(Siegable siege, int mostHeadquarters) {}

    /** @return {@code null} where no siege is under way */
    private static Site siteOf(Player player) {
        final Castle castle = CastleManager.getInstance().getCastle(player);
        if (castle != null) {
            return castle.getSiege().isInProgress()
                    ? new Site(castle.getSiege(), SiegeManager.getInstance().getFlagMaxCount())
                    : null;
        }
        final Fort fort = FortManager.getInstance().getFort(player);
        if (fort != null) {
            return fort.getSiege().isInProgress()
                    ? new Site(fort.getSiege(), FortSiegeManager.getInstance().getFlagMaxCount())
                    : null;
        }
        final SiegableHall hall = CHSiegeManager.getInstance().getNearbyClanHall(player);
        return (hall != null) && hall.isInSiege()
                ? new Site(hall.getSiege(), ConquerableHallSiegeConfig.CHS_MAX_FLAGS_PER_CLAN)
                : null;
    }
}
