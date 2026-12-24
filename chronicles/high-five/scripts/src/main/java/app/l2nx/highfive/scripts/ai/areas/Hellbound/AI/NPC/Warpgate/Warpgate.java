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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Warpgate;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundEngine;
import app.l2nx.highfive.scripts.quests.Q00130_PathToHellbound.Q00130_PathToHellbound;
import app.l2nx.highfive.scripts.quests.Q00133_ThatsBloodyHot.Q00133_ThatsBloodyHot;

/**
 * Warpgate teleport AI.
 * @author DS
 */
public class Warpgate extends Script {
    // NPCs
    private static final int[] WARPGATES = {
        32314, 32315, 32316, 32317, 32318, 32319,
    };

    // Locations
    private static final Location ENTER_LOC = new Location(-11272, 236464, -3248);
    private static final Location REMOVE_LOC = new Location(-16555, 209375, -3670);

    // Item
    private static final int MAP = 9994;

    // Misc
    private static final int ZONE = 40101;
    private static final String TELEPORT = "TELEPORT";
    private static final int TELEPORT_DELAY = 1000;

    public Warpgate() {
        addStartNpc(WARPGATES);
        addFirstTalkId(WARPGATES);
        addTalkId(WARPGATES);
        addEnterZoneId(ZONE);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.equals("enter")) {
            if (canEnter(player)) {
                player.teleToLocation(ENTER_LOC, true);
            } else {
                return "Warpgate-03.html";
            }
        } else if (event.equals(TELEPORT)) {
            takeAway(player);
        }

        return super.onEvent(event, npc, player);
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return HellboundEngine.getInstance().isLocked() ? "Warpgate-01.html" : "Warpgate-02.html";
    }

    @Override
    public void onEnterZone(Creature creature, ZoneType zone) {
        if (creature.isPlayer()) {
            final Player player = creature.asPlayer();
            if (!canEnter(player) && !player.isGM() && !player.isOnEvent()) {
                startQuestTimer(TELEPORT, TELEPORT_DELAY, null, player);
            } else if (!player.isMinimapAllowed() && hasAtLeastOneQuestItem(player, MAP)) {
                player.setMinimapAllowed(true);
            }
        }
    }

    /** The ferry from Giran sails through: its passengers are left alone, and asked again should one go overboard here. */
    private void takeAway(Player player) {
        if (!ZoneManager.getInstance().getZoneById(ZONE).isCharacterInZone(player)) {
            return;
        }

        if (Vehicle.isAboard(player) && Vehicle.of(player).isWith(player)) {
            startQuestTimer(TELEPORT, TELEPORT_DELAY, null, player);
        } else {
            player.teleToLocation(REMOVE_LOC, true);
        }
    }

    private static boolean canEnter(Player player) {
        if (player.isFlying()) {
            return false;
        }

        if (GeneralConfig.HELLBOUND_WITHOUT_QUEST) {
            return true;
        }

        final QuestState qs1 = player.getQuestState(Q00130_PathToHellbound.class.getSimpleName());
        final QuestState qs2 = player.getQuestState(Q00133_ThatsBloodyHot.class.getSimpleName());
        return (((qs1 != null) && qs1.isCompleted()) || ((qs2 != null) && qs2.isCompleted()));
    }
}
