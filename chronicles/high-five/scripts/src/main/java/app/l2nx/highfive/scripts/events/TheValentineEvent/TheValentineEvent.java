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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class TheValentineEvent implements Script {
    private static final int MISS_QUEEN = 4301;
    private static final int RECIPE = 20191;

    /** The start of the run the player took the recipe in: the event comes back every year. */
    private static final CharacterValue RECEIVED_IN = CharacterValue.named("TheValentineEvent", "receivedIn");

    private final Events events;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final EventRegistration event = events.define(on);
        event.npc(MISS_QUEEN)
                .firstTalk("4301.htm")
                .pages("4301.htm", "4301-1.htm", "4301-2.htm")
                .link("4301-3.htm", click -> giveTheRecipe(click, event.begin().toEpochMilli()));
    }

    private void giveTheRecipe(Click click, long run) {
        final Player player = click.player();
        if (RECEIVED_IN.of(player) == run) {
            click.open("4301-4.htm");
            return;
        }

        RECEIVED_IN.set(player, run);
        items.give(player, RECIPE, 1);
        player.tell(QuestSound.ITEMSOUND_QUEST_ITEMGET.getEvent());
        click.open("4301-3.htm");
    }
}
