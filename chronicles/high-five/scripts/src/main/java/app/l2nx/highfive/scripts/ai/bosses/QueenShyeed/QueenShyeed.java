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
package app.l2nx.highfive.scripts.ai.bosses.QueenShyeed;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.network.NpcStringId;

/**
 * Queen Shyeed AI
 * @author malyelfik
 */
public class QueenShyeed extends Script {
    // NPC
    private static final int SHYEED = 25671;
    private static final Location SHYEED_LOC = new Location(79634, -55428, -6104, 0);

    // Respawn
    private static final int RESPAWN = 86400000; // 24 h
    private static final int RANDOM_RESPAWN = 43200000; // 12 h

    // private static final EffectZone MOB_BUFF_ZONE = ZoneManager.getInstance().getZoneById(200103, EffectZone.class);

    private static EffectZone pcBuffZone() {
        return ZoneManager.getInstance().getZoneById(200105, EffectZone.class);
    }

    private static EffectZone mobBuffDisplayZone() {
        return ZoneManager.getInstance().getZoneById(200104, EffectZone.class);
    }

    private QueenShyeed() {
        addKillId(SHYEED);
    }

    @Override
    public void onActivate() {
        spawnShyeed();
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        switch (event) {
            case "respawn": {
                spawnShyeed();
                break;
            }
            case "despawn": {
                if (!npc.isDead()) {
                    startRespawn();
                    npc.deleteMe();
                }
                break;
            }
        }

        return null;
    }

    @Override
    public void onKill(Npc npc, Player killer, boolean isSummon) {
        npc.broadcastSay(ChatType.NPC_GENERAL, NpcStringId.SHYEED_S_CRY_IS_STEADILY_DYING_DOWN);
        startRespawn();
        pcBuffZone().setEnabled(true);
    }

    private void spawnShyeed() {
        final long respawn = GlobalVariablesManager.getInstance().getLong("QueenShyeedRespawn", 0);
        final long remain = respawn != 0 ? respawn - ClockBridge.wallMillis() : 0;
        if (remain > 0) {
            startQuestTimer("respawn", remain, null, null);
            return;
        }

        final Npc npc = despawnOnUnload(addSpawn(SHYEED, SHYEED_LOC, false, 0));
        startQuestTimer("despawn", 10800000, npc, null);
        pcBuffZone().setEnabled(false);

        // MOB_BUFF_ZONE.setEnabled(true);
        mobBuffDisplayZone().setEnabled(true);
    }

    private void startRespawn() {
        final int respawnTime = RESPAWN - getRandom(RANDOM_RESPAWN);
        GlobalVariablesManager.getInstance()
                .set("QueenShyeedRespawn", Long.toString(ClockBridge.wallMillis() + respawnTime));
        startQuestTimer("respawn", respawnTime, null, null);

        // MOB_BUFF_ZONE.setEnabled(false);
        mobBuffDisplayZone().setEnabled(false);
    }

    public static void main(String[] args) {
        new QueenShyeed();
    }
}
