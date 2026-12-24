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
package app.l2nx.highfive.scripts.quests.appraisal;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptRegistration;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A hunt paid by the piece, with finds an antique dealer appraises.
 * @author Adry_85
 */
@Component
@RequiredArgsConstructor
public class AppraisalCourse {
    private static final int DEALER = 30929; // Patrin
    private static final String DEALER_PAGE = "30929-01.html";
    private static final String APPRAISAL_STORY_PAGE = "30929-02.html";
    private static final String APPRAISE_LINK = "30929-03.html";

    private static final int BIG_LOT = 100;
    private static final int NO_LIMIT = 0;
    // Out of 100, one bound for each grade, from the rarest on; above the last one the find breaks.
    private static final int[] GRADES_BELOW = {2, 32, 62, 77};

    private final Quests quests;
    private final Items items;

    public void register(ScriptRegistration on, Appraisal hunt) {
        final QuestRegistration quest = quests.define(on, hunt.questId()).items(hunt.trophy());

        quest.start(hunt.giver())
                .requires(player -> player.getLevel() >= hunt.minLevel(), hunt.tooLowPage())
                .offer(hunt.offerPage())
                .pages(hunt.storyPages().toArray(String[]::new))
                .accept(hunt.acceptPage());

        quest.talk(hunt.giver())
                .atAnyStep()
                .run(talk ->
                        talk.open(items.has(talk.player(), hunt.raw()) ? hunt.withRawPage() : hunt.withoutRawPage()));
        quest.talk(DEALER).atAnyStep().open(DEALER_PAGE);

        quest.link(hunt.giver(), hunt.goOnPage()).atAnyStep().open();
        quest.link(hunt.giver(), hunt.nothingToPayPage()).atAnyStep().run(click -> pay(click, hunt));
        quest.link(hunt.giver(), hunt.quitPage()).atAnyStep().run(click -> quit(click, hunt));
        quest.link(DEALER, DEALER_PAGE, APPRAISAL_STORY_PAGE).atAnyStep().open();
        quest.link(DEALER, APPRAISE_LINK).atAnyStep().run(click -> appraise(click, hunt));

        hunt.monsters()
                .forEach((npcId, monster) ->
                        quest.kill(npcId).atAnyStep().byKiller().run(kill -> collect(kill, hunt, monster)));
    }

    private void collect(QuestKill kill, Appraisal hunt, Appraisal.Monster monster) {
        final int roll = ClockBridge.random().nextInt(1000);
        if (roll < monster.trophyBelow()) {
            items.collect(kill.player(), kill.npc(), hunt.trophy(), 1, NO_LIMIT);
        } else if (roll < monster.rawBelow()) {
            items.collect(kill.player(), kill.npc(), hunt.raw(), 1, NO_LIMIT);
        }
    }

    private void pay(QuestClick click, Appraisal hunt) {
        final long count = items.count(click.player(), hunt.trophy());
        if (count == 0) {
            click.open(hunt.nothingToPayPage());
            return;
        }

        final boolean bigLot = count >= BIG_LOT;
        items.rewardAdena(click.player(), (count * hunt.price()) + (bigLot ? hunt.bigLotBonus() : hunt.bonus()));
        items.takeAll(click.player(), hunt.trophy());
        click.open(bigLot ? hunt.bigLotPaidPage() : hunt.paidPage());
    }

    private void quit(QuestClick click, Appraisal hunt) {
        final long count = items.count(click.player(), hunt.trophy());
        if (count > 0) {
            items.rewardAdena(click.player(), count * hunt.price());
        }
        click.progress().finishRepeatable();
        click.open(hunt.quitPage());
    }

    private void appraise(QuestClick click, Appraisal hunt) {
        if (!items.has(click.player(), hunt.raw())) {
            click.open(hunt.nothingToAppraisePage());
            return;
        }

        final int roll = ClockBridge.random().nextInt(100);
        String page = hunt.brokenPage();
        for (int i = 0; i < GRADES_BELOW.length; i++) {
            if (roll < GRADES_BELOW[i]) {
                final Appraisal.Grade grade = hunt.grades().get(i);
                items.give(click.player(), grade.item(), 1);
                page = grade.page();
                break;
            }
        }
        items.take(click.player(), hunt.raw(), 1);
        click.open(page);
    }
}
