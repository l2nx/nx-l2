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
package app.l2nx.highfive.scripts.ai.areas.Hellbound;

import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.custom.HellboundStatusConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.handler.VoicedCommandHandler;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.hellbound.HellboundLevelChanged;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.script.OldScriptEvents;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.handlers.chat.commands.admin.AdminHellbound;
import app.l2nx.highfive.scripts.handlers.chat.commands.voiced.HellboundStatus;

/**
 * Hellbound Engine.
 * @author Zoey76
 */
public class HellboundEngine extends Script {
    private static final Hellbound HELLBOUND = new Hellbound();
    private static final int DEREK = 18465;

    public HellboundEngine() {
        addKillId(HellboundPointData.getInstance().getPointsInfo().keySet());
        addHandler(AdminCommandHandler.getInstance(), new AdminHellbound());
        if (HellboundStatusConfig.HELLBOUND_STATUS) {
            addHandler(VoicedCommandHandler.getInstance(), new HellboundStatus());
        }
        OldScriptEvents.happened(this, HellboundLevelChanged.class, this::onLevel);
    }

    private void onLevel(HellboundLevelChanged level) {
        // The one who opens the island hears of it from his quest.
        if (level.before() > 0) {
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ScriptText.HELLBOUND_LEVEL_REACHED)
                    .number(level.now())
                    .build());
        }
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        final int npcId = npc.getId();
        final int level = HELLBOUND.level();
        final HellboundPointData points = HellboundPointData.getInstance();
        if ((level >= points.getMinHbLvl(npcId))
                && (level <= points.getMaxHbLvl(npcId))
                && ((points.getLowestTrustLimit(npcId) == 0)
                        || (HELLBOUND.trust() > points.getLowestTrustLimit(npcId)))) {
            HELLBOUND.addTrust(points.getPointsAmount(npcId));
        }

        if ((npcId == DEREK) && (HELLBOUND.level() == 4)) {
            HELLBOUND.setLevel(5);
        }
    }
}
