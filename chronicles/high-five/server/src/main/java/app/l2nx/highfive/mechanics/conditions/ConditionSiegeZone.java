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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.skill.Skill;

/**
 * The Class ConditionSiegeZone.
 * @author Gigiikun
 */
public class ConditionSiegeZone extends Condition {
    // conditional values
    public static final int COND_NOT_ZONE = 0x0001;
    public static final int COND_CAST_ATTACK = 0x0002;
    public static final int COND_CAST_DEFEND = 0x0004;
    public static final int COND_CAST_NEUTRAL = 0x0008;
    public static final int COND_FORT_ATTACK = 0x0010;
    public static final int COND_FORT_DEFEND = 0x0020;
    public static final int COND_FORT_NEUTRAL = 0x0040;
    public static final int COND_TW_CHANNEL = 0x0080;
    public static final int COND_TW_PROGRESS = 0x0100;

    private final int value;
    private final boolean self;

    /**
     * Instantiates a new condition siege zone.
     * @param value the value
     * @param self the self
     */
    public ConditionSiegeZone(int value, boolean self) {
        this.value = value;
        this.self = self;
    }

    @Override
    public boolean testImpl(Creature effector, Creature effected, Skill skill, ItemTemplate item) {
        if (((value & COND_TW_PROGRESS) != 0)
                && !TerritoryWarManager.getInstance().isTWInProgress()) {
            return false;
        }

        if (((value & COND_TW_CHANNEL) != 0)
                && !TerritoryWarManager.getInstance().isTWChannelOpen()) {
            return false;
        }

        final Creature target = self ? effector : effected;
        final Castle castle = CastleManager.getInstance().getCastle(target);
        final Fort fort = FortManager.getInstance().getFort(target);
        if ((castle == null) && (fort == null)) {
            return (value & COND_NOT_ZONE) != 0;
        }

        if (castle != null) {
            return checkIfOk(target, castle, value);
        }

        return checkIfOk(target, fort, value);
    }

    /**
     * Check if ok.
     * @param creature the creature
     * @param castle the castle
     * @param value the value
     * @return true, if successful
     */
    public static boolean checkIfOk(Creature creature, Castle castle, int value) {
        if ((creature == null) || !creature.isPlayer()) {
            return false;
        }

        final Player player = creature.controller();
        if ((castle == null) || (castle.getResidenceId() <= 0)) {
            if ((value & COND_NOT_ZONE) != 0) {
                return true;
            }
        } else if (!castle.getZone().isActive()) {
            if ((value & COND_NOT_ZONE) != 0) {
                return true;
            }
        } else if (((value & COND_CAST_ATTACK) != 0)
                && player.isRegisteredOnThisSiegeField(castle.getResidenceId())
                && (player.getSiegeState() == 1)) {
            return true;
        } else if (((value & COND_CAST_DEFEND) != 0)
                && player.isRegisteredOnThisSiegeField(castle.getResidenceId())
                && (player.getSiegeState() == 2)) {
            return true;
        } else if (((value & COND_CAST_NEUTRAL) != 0) && (player.getSiegeState() == 0)) {
            return true;
        }

        return false;
    }

    /**
     * Check if ok.
     * @param creature the creature
     * @param fort the fort
     * @param value the value
     * @return true, if successful
     */
    public static boolean checkIfOk(Creature creature, Fort fort, int value) {
        if ((creature == null) || !creature.isPlayer()) {
            return false;
        }

        final Player player = creature.controller();
        if ((fort == null) || (fort.getResidenceId() <= 0)) {
            if ((value & COND_NOT_ZONE) != 0) {
                return true;
            }
        } else if (!fort.getZone().isActive()) {
            if ((value & COND_NOT_ZONE) != 0) {
                return true;
            }
        } else if (((value & COND_FORT_ATTACK) != 0)
                && player.isRegisteredOnThisSiegeField(fort.getResidenceId())
                && (player.getSiegeState() == 1)) {
            return true;
        } else if (((value & COND_FORT_DEFEND) != 0)
                && player.isRegisteredOnThisSiegeField(fort.getResidenceId())
                && (player.getSiegeState() == 2)) {
            return true;
        } else if (((value & COND_FORT_NEUTRAL) != 0) && (player.getSiegeState() == 0)) {
            return true;
        }

        return false;
    }
}
