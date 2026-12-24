/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.scripts.quests.travelerpass;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The course of the quests that earn a young character the Mark of the Traveler with one delivery. */
@Component
@RequiredArgsConstructor
public class TravelerPassCourse {
    private static final int SCROLL_OF_ESCAPE_GIRAN = 7559;
    private static final int MARK_OF_TRAVELER = 7570;

    private static final int MIN_LEVEL = 3;

    private static final int VISIT_THE_SPONSOR = 1;
    private static final int VISIT_THE_ADDRESSEE = 2;
    private static final int RETURN_TO_THE_GUIDE = 3;

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, TravelerPass pass) {
        final QuestRegistration quest = quests.define(on, pass.questId()).items(pass.delivered());

        final int guide = pass.guide();
        quest.start(guide)
                .requires(
                        player -> (player.getRace() == pass.race()) && (player.getLevel() >= MIN_LEVEL),
                        pass.refusalPage())
                .offer(pass.offerPage())
                .accept(guide + "-03.htm");
        quest.talk(guide).atStep(VISIT_THE_SPONSOR).open(guide + "-04.html");
        quest.talk(guide).atStep(RETURN_TO_THE_GUIDE).open(guide + "-05.html");
        quest.link(guide, guide + "-06.html").atStep(RETURN_TO_THE_GUIDE).run(click -> reward(click, pass));

        final int sponsor = pass.sponsor();
        quest.talk(sponsor).atStep(VISIT_THE_SPONSOR).open(sponsor + "-01.html");
        quest.talk(sponsor).atStep(VISIT_THE_ADDRESSEE).open(sponsor + "-03.html");
        quest.giveAgain(items, sponsor, pass.delivered(), VISIT_THE_ADDRESSEE);
        quest.link(sponsor, sponsor + "-02.html").atStep(VISIT_THE_SPONSOR).run(click -> handOver(click, pass));

        final int addressee = pass.addressee();
        quest.talk(addressee).atStep(VISIT_THE_ADDRESSEE).open(addressee + "-01.html");
        quest.talk(addressee).atStep(RETURN_TO_THE_GUIDE).open(addressee + "-04.html");
        quest.link(addressee, addressee + "-02.html")
                .atStep(VISIT_THE_ADDRESSEE)
                .run(click -> deliver(click, pass));
    }

    private void handOver(QuestClick click, TravelerPass pass) {
        click.progress().advanceTo(VISIT_THE_ADDRESSEE);
        items.give(click.player(), pass.delivered(), 1);
        click.open(pass.sponsor() + "-02.html");
    }

    private void deliver(QuestClick click, TravelerPass pass) {
        if (!items.has(click.player(), pass.delivered())) {
            click.open(pass.addressee() + "-03.html");
            return;
        }

        items.takeAll(click.player(), pass.delivered());
        click.progress().advanceTo(RETURN_TO_THE_GUIDE);
        click.open(pass.addressee() + "-02.html");
    }

    private void reward(QuestClick click, TravelerPass pass) {
        items.give(click.player(), SCROLL_OF_ESCAPE_GIRAN, 1);
        items.give(click.player(), MARK_OF_TRAVELER, 1);
        click.progress().finish();
        click.open(pass.guide() + "-06.html");
    }
}
