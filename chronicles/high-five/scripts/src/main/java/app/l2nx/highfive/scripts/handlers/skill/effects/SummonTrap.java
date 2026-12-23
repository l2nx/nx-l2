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

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.util.StatSet;
import lombok.extern.slf4j.Slf4j;

/**
 * Summon Trap effect implementation.
 * @author Zoey76
 */
@Slf4j
public class SummonTrap extends AbstractEffect {
    private final int despawnTime;
    private final int npcId;

    public SummonTrap(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);

        despawnTime = params.getInt("despawnTime", 0);
        npcId = params.getInt("npcId", 0);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if ((effected == null) || !effected.isPlayer() || effected.isAlikeDead()) {
            return;
        }

        if (npcId <= 0) {
            log.warn("Invalid NPC ID:{} in skill ID: {}", npcId, skill.getId());
            return;
        }

        final Player player = effected.asPlayer();
        if (player.inObserverMode() || player.isMounted()) {
            return;
        }

        // Unsummon previous trap
        if (player.getTrap() != null) {
            player.getTrap().unSummon();
        }

        final NpcTemplate npcTemplate = NpcData.getInstance().getTemplate(npcId);
        if (npcTemplate == null) {
            log.warn("Spawn of the non-existing Trap ID: {} in skill ID:{}", npcId, skill.getId());
            return;
        }

        final Trap trap = new Trap(npcTemplate, player, despawnTime);
        Health.fill(trap);
        trap.setInvul(true);
        trap.setHeading(player.getHeading());
        trap.spawnMe(player.getX(), player.getY(), player.getZ());
        player.setTrap(trap);
    }
}
