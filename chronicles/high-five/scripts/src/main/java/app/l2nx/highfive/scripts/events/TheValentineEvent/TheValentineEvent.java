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
package app.l2nx.highfive.scripts.events.TheValentineEvent;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.script.CharacterValue;

/**
 * The Valentine Event event AI.
 * @author Gnacik
 */
public class TheValentineEvent extends LongTimeEvent {
    // NPC
    private static final int NPC = 4301;

    // Item
    private static final int RECIPE = 20191;

    // Misc
    /** The start of the run the player took the recipe in: the event comes back every year. */
    private static final CharacterValue RECEIVED_IN = CharacterValue.named("TheValentineEvent", "receivedIn");

    private TheValentineEvent() {
        addStartNpc(NPC);
        addFirstTalkId(NPC);
        addTalkId(NPC);
    }

    @Override
    public String onEvent(String event, Npc npc, Player player) {
        String htmltext = event;
        if (event.equalsIgnoreCase("4301-3.htm")) {
            final long run = startDate.getTime();
            if (RECEIVED_IN.of(player) == run) {
                htmltext = "4301-4.htm";
            } else {
                RECEIVED_IN.set(player, run);
                giveItems(player, RECIPE, 1);
                playSound(player, QuestSound.ITEMSOUND_QUEST_ITEMGET);
            }
        }

        return htmltext;
    }

    @Override
    public String onFirstTalk(Npc npc, Player player) {
        return npc.getId() + ".htm";
    }

    public static void main(String[] args) {
        new TheValentineEvent();
    }
}
