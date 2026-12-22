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
package app.l2nx.highfive.scripts.ai.others.CastleBlacksmith;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;

/**
 * Castle Blacksmith AI.
 * @author malyelfik
 */
public class CastleBlacksmith extends Script {
    // Blacksmith IDs
    private static final int[] NPCS = {
        35098, // Blacksmith (Gludio)
        35140, // Blacksmith (Dion)
        35182, // Blacksmith (Giran)
        35224, // Blacksmith (Oren)
        35272, // Blacksmith (Aden)
        35314, // Blacksmith (Innadril)
        35361, // Blacksmith (Goddard)
        35507, // Blacksmith (Rune)
        35553, // Blacksmith (Schuttgart)
    };

    private static final String MULTISELL = "multisell ";

    private CastleBlacksmith() {
        addStartNpc(NPCS);
        addTalkId(NPCS);
        addFirstTalkId(NPCS);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        if (event.startsWith(MULTISELL)) {
            final int list = Integer.parseInt(event.substring(MULTISELL.length()));
            return Multisells.getInstance().open(npc, player, list, false, ShopTerms.CASTLE_BLACKSMITH)
                    ? null
                    : "no.html";
        }
        return event.equalsIgnoreCase(npc.getId() + "-02.html") && ShopTerms.CASTLE_BLACKSMITH.admit(player, npc)
                ? event
                : null;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return ShopTerms.CASTLE_BLACKSMITH.admit(player, npc) ? npc.getId() + "-01.html" : "no.html";
    }

    public static void main(String[] args) {
        new CastleBlacksmith();
    }
}
