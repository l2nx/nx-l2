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
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.util.StatSet;

/**
 * Escape effect implementation.
 * @author Adry_85
 */
public class Escape extends AbstractEffect {
    private final TeleportWhereType escapeType;

    public Escape(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        escapeType = params.getEnum("escapeType", TeleportWhereType.class, null);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.TELEPORT;
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if (escapeType == null) {
            return;
        }

        if (effected.isPlayer()) {
            final Player player = effected.asPlayer();
            final KrateiArena arena = KrateiCube.arenaOf(player);
            if (arena != null) {
                arena.removePlayer(player);
            } else if (UndergroundColiseum.isFighting(player)) {
                return;
            }
        }

        if (effected instanceof Guard) {
            effected.teleToLocation(effected.asNpc().getSpawn());
            effected.setHeading(effected.asNpc().getSpawn().getHeading());
        } else {
            effected.teleToLocation(MapRegionData.getInstance().getTeleToLocation(effected, escapeType), true);
            effected.asPlayer().setIn7sDungeon(false);
            effected.setInstanceId(0);
        }
    }
}
