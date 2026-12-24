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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Buron;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.scripts.ai.areas.Hellbound.HellboundEngine;

/**
 * Buron AI.
 * @author DS
 */
public class Buron extends Script {
    private static final Items ITEMS = new Items();

    private static final int BURON = 32345;
    private static final int HELMET = 9669;
    private static final int TUNIC = 9670;
    private static final int PANTS = 9671;
    private static final int DARION_BADGE = 9674;

    public Buron() {
        addFirstTalkId(BURON);
        addStartNpc(BURON);
        addTalkId(BURON);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        final int level = HellboundEngine.getInstance().getLevel();
        return switch (event) {
            case "Rumor" -> "32345-" + level + "r.htm";
            case "Helmet" -> craft(player, HELMET, level);
            case "Tunic" -> craft(player, TUNIC, level);
            case "Pants" -> craft(player, PANTS, level);
            // The way back from a refusal.
            default -> onFirstTalk(npc, player);
        };
    }

    private static String craft(Player player, int itemId, int level) {
        if (level < 2) {
            return "32345-lowlvl.htm";
        }
        return ITEMS.exchange(player, Items.item(DARION_BADGE, 10), Items.item(itemId, 1)) == Exchanged.NOT_ENOUGH
                ? "32345-noitems.htm"
                : null;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        getQuestState(player, true);
        switch (HellboundEngine.getInstance().getLevel()) {
            case 1: {
                return "32345-01.htm";
            }
            case 2:
            case 3:
            case 4: {
                return "32345-02.htm";
            }
            default: {
                return "32345-01a.htm";
            }
        }
    }
}
