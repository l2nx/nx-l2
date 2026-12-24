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
package app.l2nx.highfive.scripts.quests.Q00156_MillenniumLove;

import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Millennium Love (156)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00156_MillenniumLove implements Script {
    // NPCs
    private static final int LILITH = 30368;
    private static final int BAENEDES = 30369;

    // Items
    private static final int LILITHS_LETTER = 1022;
    private static final int THEONS_DIARY = 1023;
    private static final int GREATER_COMP_SOULSHOUT_PACKAGE_NO_GRADE = 5250;

    // Misc
    private static final int MIN_LEVEL = 15;
    private static final int EXPERIENCE = 3000;

    private static final int FIND_THE_LOST_LOVER = 1;
    private static final int BRING_THE_DIARY = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 156).items(LILITHS_LETTER, THEONS_DIARY);

        quest.start(LILITH)
                .offer("30368-01.htm")
                .requires(click -> click.player().getLevel() >= MIN_LEVEL, "30368-04.htm")
                .pages("30368-02.html", "30368-03.html")
                .accept("30368-05.htm", click -> {
                    items.give(click.player(), LILITHS_LETTER, 1);
                    click.open("30368-05.htm");
                });
        quest.talk(LILITH).atStep(FIND_THE_LOST_LOVER).open("30368-06.html");
        quest.talk(LILITH).atStep(BRING_THE_DIARY).run(this::reward);

        quest.talk(BAENEDES).atStep(FIND_THE_LOST_LOVER).run(talk -> {
            if (items.has(talk.player(), LILITHS_LETTER)) {
                talk.open("30369-01.html");
            } else {
                talk.openNothingHere();
            }
        });
        quest.link(BAENEDES, "30369-02.html").atStep(FIND_THE_LOST_LOVER).run(this::takeTheDiary);
        quest.link(BAENEDES, "30369-03.html").atStep(FIND_THE_LOST_LOVER).run(this::decline);
        quest.talk(BAENEDES).atStep(BRING_THE_DIARY).open("30369-04.html");
    }

    private void takeTheDiary(QuestClick click) {
        if (items.has(click.player(), LILITHS_LETTER)) {
            items.take(click.player(), LILITHS_LETTER, 1);
            items.give(click.player(), THEONS_DIARY, 1);
            click.progress().advanceTo(BRING_THE_DIARY);
            click.open("30369-02.html");
        }
    }

    private void decline(QuestClick click) {
        if (items.has(click.player(), LILITHS_LETTER)) {
            quests.rewardExperience(click.player(), EXPERIENCE, 0);
            click.progress().finish();
            click.open("30369-03.html");
        }
    }

    private void reward(QuestTalk talk) {
        if (!items.has(talk.player(), THEONS_DIARY)) {
            talk.openNothingHere();
            return;
        }

        items.give(talk.player(), GREATER_COMP_SOULSHOUT_PACKAGE_NO_GRADE, 1);
        quests.rewardExperience(talk.player(), EXPERIENCE, 0);
        talk.progress().finish();
        talk.open("30368-07.html");
    }
}
