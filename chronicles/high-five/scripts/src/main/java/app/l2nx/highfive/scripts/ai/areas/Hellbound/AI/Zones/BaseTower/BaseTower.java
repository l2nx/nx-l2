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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.BaseTower;

import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import java.util.HashMap;
import java.util.Map;

/**
 * Base Tower.
 * @author GKR
 */
public class BaseTower extends Script {
    // NPCs
    private static final int GUZEN = 22362;
    private static final int KENDAL = 32301;
    private static final int BODY_DESTROYER = 22363;

    // Skills
    private static final SkillHolder DEATH_WORD = new SkillHolder(5256, 1);

    // Misc
    private static final Map<Integer, Player> BODY_DESTROYER_TARGET_LIST = new HashMap<>();

    public BaseTower() {
        addKillId(GUZEN);
        addKillId(BODY_DESTROYER);
        addFirstTalkId(KENDAL);
        addAggroRangeEnterId(BODY_DESTROYER);
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        final PlayerClass playerClass = player.getPlayerClass();
        if (playerClass.equalsOrChildOf(PlayerClass.HELL_KNIGHT)
                || playerClass.equalsOrChildOf(PlayerClass.SOULTAKER)) {
            return "32301-02.htm";
        }

        return "32301-01.htm";
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equalsIgnoreCase("CLOSE")) {
            Doors.close(DoorData.getInstance().getDoor(20260004));
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public void onAggroRangeEnter(Npc npc, Player player, boolean isSummon) {
        if (!BODY_DESTROYER_TARGET_LIST.containsKey(npc.getObjectId())) {
            BODY_DESTROYER_TARGET_LIST.put(npc.getObjectId(), player);
            npc.setTarget(player);
            npc.doSimultaneousCast(DEATH_WORD.getSkill());
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        switch (npc.getId()) {
            case GUZEN: {
                // Should Kendal be despawned before Guzen's spawn? Or it will be crowd of Kendal's
                addSpawn(
                        KENDAL,
                        npc.getSpawn().getLocation(),
                        false,
                        npc.getSpawn().getRespawnDelay(),
                        false);
                Doors.open(DoorData.getInstance().getDoor(20260003));
                Doors.open(DoorData.getInstance().getDoor(20260004));
                startQuestTimer("CLOSE", 60000, npc, null, false);
                break;
            }
            case BODY_DESTROYER: {
                if (BODY_DESTROYER_TARGET_LIST.containsKey(npc.getObjectId())) {
                    final Player pl = BODY_DESTROYER_TARGET_LIST.get(npc.getObjectId());
                    if ((pl != null) && pl.isOnline() && !pl.isDead()) {
                        pl.stopSkillEffects(SkillFinishType.REMOVED, DEATH_WORD.getSkillId());
                    }

                    BODY_DESTROYER_TARGET_LIST.remove(npc.getObjectId());
                }
                break;
            }
        }
    }
}
