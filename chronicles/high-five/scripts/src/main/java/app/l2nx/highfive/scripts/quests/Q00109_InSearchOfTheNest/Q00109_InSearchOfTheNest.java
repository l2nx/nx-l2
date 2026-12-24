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
package app.l2nx.highfive.scripts.quests.Q00109_InSearchOfTheNest;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * In Search of the Nest (109)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00109_InSearchOfTheNest implements Script {
    // NPCs
    private static final int PIERCE = 31553;
    private static final int SCOUTS_CORPSE = 32015;
    private static final int KAHMAN = 31554;

    // Items
    private static final int SCOUTS_NOTE = 14858;

    // Misc
    private static final int MIN_LEVEL = 81;

    private static final int FIND_THE_SCOUT = 1;
    private static final int RETURN_TO_PIERCE = 2;
    private static final int GO_TO_KAHMAN = 3;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 109).items(SCOUTS_NOTE);

        quest.start(PIERCE)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31553-0a.htm")
                .offer("31553-0b.htm")
                .accept("31553-0.htm");
        quest.talk(PIERCE).atStep(FIND_THE_SCOUT).open("31553-1.html");
        quest.talk(PIERCE).atStep(RETURN_TO_PIERCE).open("31553-2.html");
        quest.talk(PIERCE).atStep(GO_TO_KAHMAN).open("31553-3a.html");
        quest.link(PIERCE, "31553-3.html").atStep(RETURN_TO_PIERCE).run(this::handOverTheNote);

        quest.talk(SCOUTS_CORPSE).atStep(FIND_THE_SCOUT).open("32015-1.html");
        quest.talk(SCOUTS_CORPSE).atStep(RETURN_TO_PIERCE).open("32015-3.html");
        quest.link(SCOUTS_CORPSE, "32015-2.html").atStep(FIND_THE_SCOUT).run(this::takeTheNote);

        quest.talk(KAHMAN).atStep(GO_TO_KAHMAN).open("31554-1.html");
        quest.link(KAHMAN, "31554-2.html").atStep(GO_TO_KAHMAN).run(this::reward);
    }

    private void takeTheNote(QuestClick click) {
        items.give(click.player(), SCOUTS_NOTE, 1);
        click.progress().advanceTo(RETURN_TO_PIERCE);
        click.open("32015-2.html");
    }

    private void handOverTheNote(QuestClick click) {
        items.takeAll(click.player(), SCOUTS_NOTE);
        click.progress().advanceTo(GO_TO_KAHMAN);
        click.open("31553-3.html");
    }

    private void reward(QuestClick click) {
        items.rewardAdena(click.player(), 161500);
        quests.rewardExperience(click.player(), 701500, 50000);
        click.progress().finish();
        click.open("31554-2.html");
    }
}
