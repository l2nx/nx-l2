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
package app.l2nx.highfive.scripts.quests.Q00009_IntoTheCityOfHumans;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Into the City of Humans (9)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00009_IntoTheCityOfHumans implements Script {
    // NPCs
    private static final int PETUKAI = 30583;
    private static final int TANAPI = 30571;
    private static final int TAMIL = 30576;

    // Items
    private static final int SCROLL_OF_ESCAPE_GIRAN = 7559;
    private static final int MARK_OF_TRAVELER = 7570;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int VISIT_TANAPI = 1;
    private static final int VISIT_TAMIL = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 9);

        quest.start(PETUKAI)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30583-03.html")
                .requires(player -> player.getRace() == Race.ORC, "30583-02.html")
                .offer("30583-01.htm")
                .accept("30583-04.htm");
        quest.talk(PETUKAI).atStep(VISIT_TANAPI).open("30583-05.html");

        quest.talk(TANAPI).atStep(VISIT_TANAPI).open("30571-01.html");
        quest.talk(TANAPI).atStep(VISIT_TAMIL).open("30571-03.html");
        quest.link(TANAPI, "30571-02.html").atStep(VISIT_TANAPI).run(this::sendToTamil);

        quest.talk(TAMIL).atStep(VISIT_TAMIL).open("30576-01.html");
        quest.link(TAMIL, "30576-02.html").atStep(VISIT_TAMIL).run(this::reward);
    }

    private void sendToTamil(QuestClick click) {
        click.progress().advanceTo(VISIT_TAMIL);
        click.open("30571-02.html");
    }

    private void reward(QuestClick click) {
        items.give(click.player(), MARK_OF_TRAVELER, 1);
        items.give(click.player(), SCROLL_OF_ESCAPE_GIRAN, 1);
        click.progress().finish();
        click.open("30576-02.html");
    }
}
