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
package app.l2nx.highfive.scripts.quests.Q00168_DeliverSupplies;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;

/**
 * Deliver Supplies (168)
 * @author xban1x
 */
@RequiredArgsConstructor
public final class Q00168_DeliverSupplies implements Script {
    // NPCs
    private static final int JENNA = 30349;
    private static final int ROSELYN = 30355;
    private static final int KRISTIN = 30357;
    private static final int HARANT = 30360;

    // Items
    private static final int JENNAS_LETTER = 1153;
    private static final int SENTRY_BLADE1 = 1154;
    private static final int SENTRY_BLADE2 = 1155;
    private static final int SENTRY_BLADE3 = 1156;
    private static final int OLD_BRONZE_SWORD = 1157;

    // Misc
    private static final int MIN_LEVEL = 3;

    private static final int MEET_HARANT = 1;
    private static final int BRING_THE_BLADES = 2;
    private static final int DELIVER = 3;
    private static final int RETURN = 4;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 168)
                .items(JENNAS_LETTER, SENTRY_BLADE1, SENTRY_BLADE2, SENTRY_BLADE3, OLD_BRONZE_SWORD);

        quest.start(JENNA)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30349-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30349-01.htm")
                .offer("30349-02.htm")
                .accept("30349-03.htm", this::begin);
        quest.talk(JENNA).atStep(MEET_HARANT).open("30349-04.html");
        quest.talk(JENNA).atStep(BRING_THE_BLADES).run(this::takeHerBlade);
        quest.talk(JENNA).atStep(DELIVER).open("30349-07.html");
        quest.talk(JENNA).atStep(RETURN).run(this::reward);

        quest.talk(HARANT).atStep(MEET_HARANT).run(this::handOverTheBlades);
        quest.talk(HARANT).atStep(BRING_THE_BLADES).open("30360-02.html");

        registerASentry(quest, ROSELYN, SENTRY_BLADE2);
        registerASentry(quest, KRISTIN, SENTRY_BLADE3);
    }

    private void registerASentry(QuestRegistration quest, int sentry, int blade) {
        quest.talk(sentry).atStep(DELIVER).run(talk -> swapTheSwords(talk, sentry, blade));
        quest.talk(sentry).atStep(RETURN).open(sentry + "-02.html");
    }

    private void begin(QuestClick click) {
        items.give(click.player(), JENNAS_LETTER, 1);
        click.open("30349-03.htm");
    }

    private void handOverTheBlades(QuestTalk talk) {
        items.takeAll(talk.player(), JENNAS_LETTER);
        items.give(talk.player(), SENTRY_BLADE1, 1);
        items.give(talk.player(), SENTRY_BLADE2, 1);
        items.give(talk.player(), SENTRY_BLADE3, 1);
        talk.progress().advanceTo(BRING_THE_BLADES);
        talk.open("30360-01.html");
    }

    private void takeHerBlade(QuestTalk talk) {
        items.takeAll(talk.player(), SENTRY_BLADE1);
        talk.progress().advanceTo(DELIVER);
        talk.open("30349-05.html");
    }

    private void swapTheSwords(QuestTalk talk, int sentry, int blade) {
        if (!items.take(talk.player(), blade, 1)) {
            talk.open(sentry + "-02.html");
            return;
        }

        items.give(talk.player(), OLD_BRONZE_SWORD, 1);
        if (items.count(talk.player(), OLD_BRONZE_SWORD) >= 2) {
            talk.progress().advanceTo(RETURN);
        }
        talk.open(sentry + "-01.html");
    }

    private void reward(QuestTalk talk) {
        items.rewardAdena(talk.player(), 820);
        talk.progress().finish();
        talk.open("30349-06.html");
    }
}
