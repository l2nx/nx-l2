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
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;

/**
 * Player Call Pc condition implementation.
 * @author Adry_85
 */
public class ConditionPlayerCallPc extends Condition {
    private final boolean value;

    public ConditionPlayerCallPc(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        boolean canCallPlayer = true;
        final Player player = effector.controller();
        if (player == null) {
            canCallPlayer = false;
        } else if ((effected instanceof Player effectedPlayer) && effectedPlayer.isDead()) {
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.C1_IS_DEAD_AT_THE_MOMENT_AND_CANNOT_BE_SUMMONED);
            sm.player(effectedPlayer.getAppearance().getVisibleName());
            player.tell(sm.build());
            canCallPlayer = false;
        } else if (OlympiadMatches.isInArena(player)) {
            player.tell(MessageKey.YOU_MAY_NOT_SUMMON_FROM_YOUR_CURRENT_LOCATION);
            canCallPlayer = false;
        } else if (Observers.isObserver(player)) {
            canCallPlayer = false;
        } else if (EventPlayers.isOn(player)) {
            player.tell(MessageKey.YOUR_TARGET_IS_IN_AN_AREA_WHICH_BLOCKS_SUMMONING);
            canCallPlayer = false;
        } else if (player.isInsideZone(ZoneId.NO_SUMMON_FRIEND)
                || player.isInsideZone(ZoneId.JAIL)
                || player.isFlyingMounted()) {
            player.tell(MessageKey.YOUR_TARGET_IS_IN_AN_AREA_WHICH_BLOCKS_SUMMONING);
            canCallPlayer = false;
        }

        return value == canCallPlayer;
    }
}
