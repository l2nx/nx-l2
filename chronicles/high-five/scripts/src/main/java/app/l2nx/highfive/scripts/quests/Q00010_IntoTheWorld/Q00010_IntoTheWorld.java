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
package app.l2nx.highfive.scripts.quests.Q00010_IntoTheWorld;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Into the World (10)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00010_IntoTheWorld implements Script {
    // NPCs
    private static final int REED = 30520;
    private static final int BALANKI = 30533;
    private static final int GERALD = 30650;

    // Items
    private static final int VERY_EXPENSIVE_NECKLACE = 7574;
    private static final int SCROLL_OF_ESCAPE_GIRAN = 7559;
    private static final int MARK_OF_TRAVELER = 7570;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int VISIT_REED = 1;
    private static final int VISIT_GERALD = 2;
    private static final int REPORT_TO_REED = 3;
    private static final int RETURN_TO_BALANKI = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 10).items(VERY_EXPENSIVE_NECKLACE);

        quest.start(BALANKI)
                .requires(
                        player -> (player.getLevel() >= MIN_LEVEL) && (player.getRace() == Race.DWARF), "30533-02.html")
                .offer("30533-01.htm")
                .accept("30533-03.htm");
        quest.talk(BALANKI).atStep(VISIT_REED).open("30533-04.html");
        quest.talk(BALANKI).atStep(RETURN_TO_BALANKI).open("30533-05.html");
        quest.link(BALANKI, "30533-06.html").atStep(RETURN_TO_BALANKI).run(this::reward);

        quest.talk(REED).atStep(VISIT_REED).open("30520-01.html");
        quest.talk(REED).atStep(VISIT_GERALD).open("30520-03.html");
        quest.giveAgain(items, REED, VERY_EXPENSIVE_NECKLACE, VISIT_GERALD);
        quest.talk(REED).atStep(REPORT_TO_REED).open("30520-04.html");
        quest.talk(REED).atStep(RETURN_TO_BALANKI).open("30520-06.html");
        quest.link(REED, "30520-02.html").atStep(VISIT_REED).run(this::handOverNecklace);
        quest.link(REED, "30520-05.html").atStep(REPORT_TO_REED).run(this::grantPermission);

        quest.talk(GERALD).atStep(VISIT_GERALD).open("30650-01.html");
        quest.talk(GERALD).atStep(REPORT_TO_REED).open("30650-04.html");
        quest.link(GERALD, "30650-02.html").atStep(VISIT_GERALD).run(this::deliverNecklace);
    }

    private void handOverNecklace(QuestClick click) {
        items.give(click.player(), VERY_EXPENSIVE_NECKLACE, 1);
        click.progress().advanceTo(VISIT_GERALD);
        click.open("30520-02.html");
    }

    private void deliverNecklace(QuestClick click) {
        if (!items.has(click.player(), VERY_EXPENSIVE_NECKLACE)) {
            click.open("30650-03.html");
            return;
        }

        items.takeAll(click.player(), VERY_EXPENSIVE_NECKLACE);
        click.progress().advanceTo(REPORT_TO_REED);
        click.open("30650-02.html");
    }

    private void grantPermission(QuestClick click) {
        click.progress().advanceTo(RETURN_TO_BALANKI);
        click.open("30520-05.html");
    }

    private void reward(QuestClick click) {
        items.give(click.player(), MARK_OF_TRAVELER, 1);
        items.give(click.player(), SCROLL_OF_ESCAPE_GIRAN, 1);
        click.progress().finish();
        click.open("30533-06.html");
    }
}
